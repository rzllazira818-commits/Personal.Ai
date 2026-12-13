// Supabase Edge Function: trakteer-webhook
// URL: https://xnsohvlefwysrmvjfruf.supabase.co/functions/v1/trakteer-webhook
// Description: Menerima Webhook Trakteer, mengekstrak user_id dari pesan dukungan/payload,
// mencocokkan jumlah Cendol ke Diamond, dan mengupdate saldo di public.saldo_pengguna.

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type, x-webhook-token",
  "Content-Type": "application/json; charset=utf-8",
};

// Pemetaan resmi paket Cendol Trakteer -> Berlian / Diamond VelvetChat
const CENDOL_TO_DIAMONDS_MAP: Record<number, number> = {
  1: 80,
  3: 300,   // 3 Cendol (Rp 15.000) -> 300 Berlian/Diamond
  9: 900,   // 9 Cendol (Rp 45.000) -> 900 Berlian/Diamond
  15: 1600, // 15 Cendol (Rp 75.000) -> 1.600 Berlian/Diamond
};

// Regex untuk mendeteksi ID akun VelvetChat (misal VC-104829, VC-XXXXXX)
const VC_ACCOUNT_ID_REGEX = /\b(VC-[A-Za-z0-9]{4,16})\b/i;
const USER_ID_LABEL_REGEX = /(?:user[_\s]*id|id[_\s]*akun|akun|uid)\s*[:=]?\s*([A-Za-z0-9_-]+)/i;

interface TrakteerPayload {
  transaction_id?: string;
  order_id?: string;
  user_id?: string;
  userId?: string;
  accountId?: string;
  account_id?: string;
  quantity?: number | string;
  cendol?: number | string;
  cendol_count?: number | string;
  price?: number | string;
  supporter_message?: string;
  message?: string;
  note?: string;
  pesan?: string;
  supporter_name?: string;
  type?: string;
}

function extractUserId(body: TrakteerPayload): string | null {
  // 1. Periksa field eksplisit jika dikirimkan oleh pemanggil
  const directId = (body.user_id || body.userId || body.account_id || body.accountId || "")
    .toString()
    .trim();
  if (directId.length > 0) {
    return directId;
  }

  // 2. Ekstrak dari teks pesan dukungan Trakteer
  const rawMessage = (
    body.supporter_message ||
    body.message ||
    body.note ||
    body.pesan ||
    ""
  ).toString();

  if (!rawMessage.trim()) {
    return null;
  }

  // Cari format resmi VC-XXXXXX
  const vcMatch = VC_ACCOUNT_ID_REGEX.exec(rawMessage);
  if (vcMatch && vcMatch[1]) {
    return vcMatch[1].toUpperCase();
  }

  // Cari format alternatif seperti "ID: 12345" atau "akun=xyz"
  const labelMatch = USER_ID_LABEL_REGEX.exec(rawMessage);
  if (labelMatch && labelMatch[1]) {
    return labelMatch[1].trim();
  }

  // Jika pesan hanya berisi satu kata/token tanpa spasi (misal pengguna cuma ngetik ID-nya saja)
  const trimmed = rawMessage.trim();
  if (/^[A-Za-z0-9_-]{4,32}$/.test(trimmed)) {
    return trimmed;
  }

  return null;
}

function resolveCendolQuantity(body: TrakteerPayload): number {
  const rawQty = body.quantity ?? body.cendol ?? body.cendol_count;
  if (rawQty !== undefined && rawQty !== null) {
    const parsed = Number(rawQty);
    if (!isNaN(parsed) && parsed > 0) {
      return Math.floor(parsed);
    }
  }

  // Fallback: hitung dari nominal harga jika dikirim
  const rawPrice = Number(body.price);
  if (!isNaN(rawPrice)) {
    if (rawPrice >= 75000) return 15;
    if (rawPrice >= 45000) return 9;
    if (rawPrice >= 15000) return 3;
    if (rawPrice >= 5000) return 1;
  }

  return 3; // Default minimum paket
}

function calculateDiamonds(cendolCount: number): number {
  if (CENDOL_TO_DIAMONDS_MAP[cendolCount] !== undefined) {
    return CENDOL_TO_DIAMONDS_MAP[cendolCount];
  }
  if (cendolCount >= 15) return 1600;
  if (cendolCount >= 9) return 900;
  if (cendolCount >= 3) return 300;
  return Math.round(cendolCount * 100);
}


Deno.serve(async (req: Request) => {
  // Tangani Pre-flight CORS request
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method !== "POST") {
    return new Response(
      JSON.stringify({
        success: false,
        error: "Method not allowed. Hanya menerima request POST.",
      }),
      { status: 405, headers: corsHeaders }
    );
  }

  try {
    const contentType = req.headers.get("content-type") || "";
    let body: TrakteerPayload = {};

    if (contentType.includes("application/json")) {
      body = await req.json();
    } else if (contentType.includes("application/x-www-form-urlencoded")) {
      const formData = await req.formData();
      const obj: Record<string, any> = {};
      for (const [key, value] of formData.entries()) {
        obj[key] = value;
      }
      body = obj as TrakteerPayload;
    } else {
      // Coba parse json terlebih dahulu
      const text = await req.text();
      try {
        body = JSON.parse(text);
      } catch {
        return new Response(
          JSON.stringify({
            success: false,
            error: "Format body tidak valid. Gunakan application/json atau x-www-form-urlencoded.",
          }),
          { status: 400, headers: corsHeaders }
        );
      }
    }

    // 1. Ekstrak User ID VelvetChat
    const userId = extractUserId(body);
    if (!userId) {
      return new Response(
        JSON.stringify({
          success: false,
          error: "Missing user_id: ID Akun VelvetChat (misal VC-104829) tidak ditemukan di supporter_message atau field user_id.",
          receivedPayload: body,
        }),
        { status: 400, headers: corsHeaders }
      );
    }

    // 2. Hitung jumlah Cendol dan konversi ke Diamond
    const cendolUnits = resolveCendolQuantity(body);
    const diamondsToAdd = calculateDiamonds(cendolUnits);

    // 3. Inisialisasi Supabase Client (menggunakan env service role key atau anon key)
    const supabaseUrl =
      Deno.env.get("SUPABASE_URL") || "https://xnsohvlefwysrmvjfruf.supabase.co";
    const supabaseKey =
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ||
      Deno.env.get("SUPABASE_ANON_KEY") ||
      "sb_publishable_YXjIpOWEF0BoZ4eD2ogh_Q_SVOxIY5M";

    const supabase = createClient(supabaseUrl, supabaseKey);

    // 4. Cari data saldo pengguna saat ini di public.saldo_pengguna
    const { data: existingRows, error: selectError } = await supabase
      .from("saldo_pengguna")
      .select("*")
      .eq("user_id", userId);

    if (selectError) {
      console.error("Gagal membaca public.saldo_pengguna:", selectError);
      return new Response(
        JSON.stringify({
          success: false,
          error: `Database error saat mengambil data: ${selectError.message}`,
        }),
        { status: 500, headers: corsHeaders }
      );
    }

    const nowIso = new Date().toISOString();
    let newBalance = diamondsToAdd;

    if (existingRows && existingRows.length > 0) {
      // Baris sudah ada, tambahkan saldo lama dengan Diamond baru
      const existing = existingRows[0];
      const currentDiamonds = Number(existing.diamonds ?? existing.berlian ?? 0);
      newBalance = currentDiamonds + diamondsToAdd;

      const { error: updateError } = await supabase
        .from("saldo_pengguna")
        .update({
          diamonds: newBalance,
          berlian: newBalance,
          updated_at: nowIso,
        })
        .eq("user_id", userId);

      if (updateError) {
        console.error("Gagal update public.saldo_pengguna:", updateError);
        return new Response(
          JSON.stringify({
            success: false,
            error: `Database error saat memperbarui saldo: ${updateError.message}`,
          }),
          { status: 500, headers: corsHeaders }
        );
      }
    } else {
      // Baris belum ada, buat baris baru untuk user_id ini
      const { error: insertError } = await supabase
        .from("saldo_pengguna")
        .insert({
          user_id: userId,
          diamonds: newBalance,
          berlian: newBalance,
          updated_at: nowIso,
        });

      if (insertError) {
        console.error("Gagal insert ke public.saldo_pengguna:", insertError);
        return new Response(
          JSON.stringify({
            success: false,
            error: `Database error saat membuat record baru: ${insertError.message}`,
          }),
          { status: 500, headers: corsHeaders }
        );
      }
    }

    console.log(
      `[Trakteer Webhook Success] user_id=${userId}, cendol=${cendolUnits}, added=${diamondsToAdd}, newBalance=${newBalance}`
    );

    return new Response(
      JSON.stringify({
        success: true,
        user_id: userId,
        cendol: cendolUnits,
        diamonds_added: diamondsToAdd,
        new_balance: newBalance,
        message: `Berhasil menambahkan ${diamondsToAdd} Diamond ke akun ${userId}. Saldo sekarang: ${newBalance} 💎.`,
      }),
      { status: 200, headers: corsHeaders }
    );
  } catch (err: any) {
    console.error("Internal server error di webhook:", err);
    return new Response(
      JSON.stringify({
        success: false,
        error: err?.message || "Terjadi kesalahan internal pada webhook.",
      }),
      { status: 500, headers: corsHeaders }
    );
  }
});
