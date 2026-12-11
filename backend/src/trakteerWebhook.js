import crypto from 'node:crypto';
import {
  normalizeAccountId,
  normalizeEmail,
  normalizeUsername
} from './store.js';

export const CENDOL_PACKAGE_MAP = Object.freeze({
  1: 80,
  3: 240,
  9: 820,
  15: 1500
});

export const CENDOL_PRICE_IDR_MAP = Object.freeze({
  1: 5000,
  3: 15000,
  9: 45000,
  15: 75000
});

const MAX_BODY_BYTES = 64 * 1024;
const MAX_ADMIN_GRANT_AMOUNT = 10_000_000;
const TRANSACTION_ID_PATTERN = /^[A-Za-z0-9._:-]{1,128}$/;
const REQUEST_ID_PATTERN = /^[A-Za-z0-9._:-]{1,128}$/;
const ACCOUNT_ID_PATTERN = /\b(VC-[A-Z0-9]{4,16})\b/i;
const EMAIL_PATTERN = /\b([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,})\b/;
const USERNAME_PATTERN = /(?:^|\s|@)(?:username\s*[:=]\s*@?|@)([A-Za-z0-9_.-]{3,32})\b/i;
const BLOCKED_EVENT_TYPES = new Set(['refund', 'void', 'cancel', 'cancelled', 'chargeback']);

function verifyConstantTimeSecret(
  providedSecret,
  expectedSecret,
  { notConfiguredCode, notConfiguredMessage, missingCode, missingMessage, invalidCode, invalidMessage }
) {
  if (typeof expectedSecret !== 'string' || expectedSecret.trim().length === 0) {
    return { valid: false, status: 503, code: notConfiguredCode, error: notConfiguredMessage };
  }
  if (typeof providedSecret !== 'string' || providedSecret.length === 0) {
    return { valid: false, status: 401, code: missingCode, error: missingMessage };
  }
  const providedBuf = Buffer.from(providedSecret, 'utf8');
  const expectedBuf = Buffer.from(expectedSecret, 'utf8');
  if (providedBuf.length !== expectedBuf.length || !crypto.timingSafeEqual(providedBuf, expectedBuf)) {
    return { valid: false, status: 401, code: invalidCode, error: invalidMessage };
  }
  return { valid: true };
}

export function verifyWebhookToken(providedToken, expectedToken) {
  return verifyConstantTimeSecret(providedToken, expectedToken, {
    notConfiguredCode: 'WEBHOOK_NOT_CONFIGURED',
    notConfiguredMessage: 'Webhook token is not configured.',
    missingCode: 'MISSING_WEBHOOK_TOKEN',
    missingMessage: 'Missing X-Webhook-Token header.',
    invalidCode: 'INVALID_WEBHOOK_TOKEN',
    invalidMessage: 'Invalid webhook token.'
  });
}

export function verifyAdminSecret(req, expectedSecret) {
  const rawAdminHeader = req.headers['x-admin-secret'];
  const headerToken = Array.isArray(rawAdminHeader) ? rawAdminHeader[0] : rawAdminHeader;

  let provided = typeof headerToken === 'string' ? headerToken : '';
  if (!provided) {
    const rawAuth = req.headers.authorization;
    const authHeader = Array.isArray(rawAuth) ? rawAuth[0] : rawAuth;
    if (typeof authHeader === 'string' && /^Bearer\s+/i.test(authHeader)) {
      provided = authHeader.replace(/^Bearer\s+/i, '').trim();
    }
  }

  return verifyConstantTimeSecret(provided, expectedSecret, {
    notConfiguredCode: 'ADMIN_SECRET_NOT_CONFIGURED',
    notConfiguredMessage: 'Admin secret is not configured on server.',
    missingCode: 'MISSING_ADMIN_SECRET',
    missingMessage: 'Missing X-Admin-Secret or Bearer token.',
    invalidCode: 'INVALID_ADMIN_SECRET',
    invalidMessage: 'Invalid admin secret.'
  });
}

export function extractVelvetChatAccountId(note) {
  if (typeof note !== 'string') return null;
  const bounded = note.slice(0, 1000);
  const match = ACCOUNT_ID_PATTERN.exec(bounded);
  return match ? match[1].toUpperCase() : null;
}

export function extractTargetFromSupportMessage(note) {
  if (typeof note !== 'string') {
    return { accountId: null, email: null, username: null };
  }
  const bounded = note.slice(0, 1000);
  const accountId = extractVelvetChatAccountId(bounded);
  const emailMatch = EMAIL_PATTERN.exec(bounded);
  const email = emailMatch ? normalizeEmail(emailMatch[1]) : null;
  const userMatch = USERNAME_PATTERN.exec(bounded);
  const username = userMatch ? normalizeUsername(userMatch[1]) : null;

  return { accountId, email, username };
}

export function parseTrakteerPayload(body) {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    return { ok: false, status: 400, code: 'INVALID_PAYLOAD', error: 'Payload must be a JSON object.' };
  }

  const rawTxId = typeof body.transaction_id === 'string' ? body.transaction_id.trim() : '';
  if (!TRANSACTION_ID_PATTERN.test(rawTxId)) {
    return {
      ok: false,
      status: 400,
      code: 'INVALID_TRANSACTION_ID',
      error: 'Valid transaction_id is required.'
    };
  }

  if (typeof body.type === 'string' && BLOCKED_EVENT_TYPES.has(body.type.trim().toLowerCase())) {
    return {
      ok: false,
      status: 422,
      code: 'UNSUPPORTED_EVENT_TYPE',
      error: 'Non-credit webhook event type cannot add Diamonds.'
    };
  }

  if (typeof body.unit === 'string' && body.unit.trim().length > 0) {
    const normalizedUnit = body.unit.trim().toLowerCase();
    if (!normalizedUnit.includes('cendol')) {
      return {
        ok: false,
        status: 422,
        code: 'UNSUPPORTED_UNIT',
        error: 'Only Cendol support units are accepted for Diamond top-ups.'
      };
    }
  }

  const rawQuantity = Number(body.quantity);
  if (!Number.isInteger(rawQuantity) || !Object.prototype.hasOwnProperty.call(CENDOL_PACKAGE_MAP, rawQuantity)) {
    return {
      ok: false,
      status: 422,
      code: 'UNSUPPORTED_CENDOL_PACKAGE',
      error: 'Cendol quantity must match a valid Diamond package (1, 3, 9, or 15 Cendol).'
    };
  }

  const rawNote =
    typeof body.supporter_message === 'string'
      ? body.supporter_message
      : typeof body.message === 'string'
        ? body.message
        : typeof body.note === 'string'
          ? body.note
          : '';

  const target = extractTargetFromSupportMessage(rawNote);
  if (!target.accountId && !target.email && !target.username) {
    return {
      ok: false,
      status: 422,
      code: 'ACCOUNT_ID_NOT_FOUND',
      error: 'VelvetChat account ID (e.g. VC-104829), email, or @username was not found in supporter_message.'
    };
  }

  const supporterName = typeof body.supporter_name === 'string' ? body.supporter_name.trim().slice(0, 120) : '';
  const numericPrice = typeof body.price === 'string' ? Number(body.price) : body.price;
  const price = typeof numericPrice === 'number' && Number.isFinite(numericPrice) ? numericPrice : null;
  const createdAt = typeof body.created_at === 'string' ? body.created_at.trim().slice(0, 64) : null;

  return {
    ok: true,
    data: {
      transactionId: rawTxId,
      accountId: target.accountId,
      email: target.email,
      username: target.username,
      cendolUnits: rawQuantity,
      expectedPriceIdr: CENDOL_PRICE_IDR_MAP[rawQuantity],
      diamondsAdded: CENDOL_PACKAGE_MAP[rawQuantity],
      supporterName,
      price,
      createdAt
    }
  };
}

function parseTargetIdentifiers(body) {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    return { ok: false, status: 400, code: 'INVALID_PAYLOAD', error: 'Payload must be a JSON object.' };
  }
  const accountId = normalizeAccountId(body.accountId ?? body.userId ?? body.id);
  const username = normalizeUsername(body.username);
  const email = normalizeEmail(body.email);

  if (!accountId && !username && !email) {
    return {
      ok: false,
      status: 400,
      code: 'MISSING_TARGET_ACCOUNT',
      error: 'At least one target identifier (accountId, username, or email) is required.'
    };
  }

  return { ok: true, accountId, username, email };
}

function sendJson(res, statusCode, payload) {
  const serialized = JSON.stringify(payload);
  res.writeHead(statusCode, {
    'Content-Type': 'application/json; charset=utf-8',
    'X-Content-Type-Options': 'nosniff',
    'Cache-Control': 'no-store'
  });
  res.end(serialized);
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let totalBytes = 0;
    let settled = false;

    req.on('data', (chunk) => {
      if (settled) return;
      totalBytes += chunk.length;
      if (totalBytes > MAX_BODY_BYTES) {
        settled = true;
        reject(Object.assign(new Error('Payload too large'), { status: 413, code: 'PAYLOAD_TOO_LARGE' }));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });

    req.on('end', () => {
      if (settled) return;
      settled = true;
      const rawText = Buffer.concat(chunks).toString('utf8').trim();
      if (!rawText) {
        reject(Object.assign(new Error('Empty request body'), { status: 400, code: 'EMPTY_BODY' }));
        return;
      }
      try {
        resolve(JSON.parse(rawText));
      } catch {
        reject(Object.assign(new Error('Malformed JSON body'), { status: 400, code: 'INVALID_JSON' }));
      }
    });

    req.on('error', (err) => {
      if (settled) return;
      settled = true;
      reject(err);
    });
  });
}

export function createAppHandler({ webhookToken, adminSecret = '', store }) {
  if (!store || typeof store.creditTransactionOnce !== 'function') {
    throw new Error('A valid store with creditTransactionOnce is required');
  }

  return async function handleRequest(req, res) {
    const parsedUrl = new URL(req.url || '/', 'http://localhost');
    const urlPath = parsedUrl.pathname;

    if (req.method === 'GET' && urlPath === '/health') {
      return sendJson(res, 200, { ok: true, service: 'velvetchat-backend' });
    }

    // 1. Trakteer Incoming Webhook
    const isWebhookRoute =
      req.method === 'POST' &&
      (urlPath === '/api/webhooks/trakteer' || urlPath === '/webhooks/trakteer' || urlPath === '/webhook/trakteer');

    if (isWebhookRoute) {
      const providedTokenHeader = req.headers['x-webhook-token'];
      const providedToken = Array.isArray(providedTokenHeader) ? providedTokenHeader[0] : providedTokenHeader;
      const authResult = verifyWebhookToken(providedToken, webhookToken);
      if (!authResult.valid) {
        return sendJson(res, authResult.status, {
          ok: false,
          code: authResult.code,
          error: authResult.error
        });
      }

      let rawBody;
      try {
        rawBody = await readJsonBody(req);
      } catch (err) {
        const status = err && typeof err.status === 'number' ? err.status : 400;
        const code = err && typeof err.code === 'string' ? err.code : 'INVALID_BODY';
        return sendJson(res, status, {
          ok: false,
          code,
          error: err?.message || 'Unable to parse request body.'
        });
      }

      const parsed = parseTrakteerPayload(rawBody);
      if (!parsed.ok) {
        return sendJson(res, parsed.status, {
          ok: false,
          code: parsed.code,
          error: parsed.error
        });
      }

      try {
        const result = await store.creditTransactionOnce(parsed.data);
        if (result.duplicate) {
          return sendJson(res, 200, {
            ok: true,
            status: 'duplicate',
            alreadyProcessed: true,
            transactionId: parsed.data.transactionId,
            accountId: result.record.accountId,
            cendolUnits: result.record.cendolUnits,
            diamondsAdded: 0,
            balance: result.newBalance
          });
        }

        return sendJson(res, 200, {
          ok: true,
          status: 'credited',
          alreadyProcessed: false,
          transactionId: parsed.data.transactionId,
          accountId: result.record.accountId,
          cendolUnits: parsed.data.cendolUnits,
          expectedPriceIdr: parsed.data.expectedPriceIdr,
          diamondsAdded: parsed.data.diamondsAdded,
          balance: result.newBalance
        });
      } catch {
        return sendJson(res, 500, {
          ok: false,
          code: 'LEDGER_ERROR',
          error: 'Failed to process transaction.'
        });
      }
    }

    // 2. Hidden Admin / Owner VIP & Direct Diamond Grant Routes (Protected by ADMIN_SECRET)
    const isAdminGrantRoute =
      req.method === 'POST' &&
      (urlPath === '/api/internal/admin/diamonds/grant' || urlPath === '/api/admin/diamonds/grant');
    const isAdminVipRoute =
      req.method === 'POST' &&
      (urlPath === '/api/internal/admin/vip' || urlPath === '/api/admin/vip');
    const isAdminVipVerifyRoute =
      req.method === 'POST' &&
      (urlPath === '/api/internal/admin/vip/verify' || urlPath === '/api/admin/vip/verify');
    const isAdminSpendRoute =
      req.method === 'POST' &&
      (urlPath === '/api/internal/admin/diamonds/spend' || urlPath === '/api/admin/diamonds/spend');
    const isAdminAccountLookupRoute =
      req.method === 'GET' &&
      (urlPath === '/api/internal/admin/accounts' || urlPath === '/api/admin/accounts');

    if (
      isAdminGrantRoute ||
      isAdminVipRoute ||
      isAdminVipVerifyRoute ||
      isAdminSpendRoute ||
      isAdminAccountLookupRoute
    ) {
      const adminAuth = verifyAdminSecret(req, adminSecret);
      if (!adminAuth.valid) {
        return sendJson(res, adminAuth.status, {
          ok: false,
          code: adminAuth.code,
          error: adminAuth.error
        });
      }

      if (isAdminAccountLookupRoute) {
        const accountId = normalizeAccountId(parsedUrl.searchParams.get('accountId'));
        const username = normalizeUsername(parsedUrl.searchParams.get('username'));
        const email = normalizeEmail(parsedUrl.searchParams.get('email'));
        if (!accountId && !username && !email) {
          return sendJson(res, 400, {
            ok: false,
            code: 'MISSING_TARGET_ACCOUNT',
            error: 'Provide accountId, username, or email query parameter.'
          });
        }
        const status = await store.getAccountStatus({ accountId, username, email });
        if (!status) {
          return sendJson(res, 404, {
            ok: false,
            code: 'ACCOUNT_NOT_FOUND',
            error: 'Account record not found.'
          });
        }
        return sendJson(res, 200, { ok: true, account: status });
      }

      let rawBody;
      try {
        rawBody = await readJsonBody(req);
      } catch (err) {
        const status = err && typeof err.status === 'number' ? err.status : 400;
        const code = err && typeof err.code === 'string' ? err.code : 'INVALID_BODY';
        return sendJson(res, status, {
          ok: false,
          code,
          error: err?.message || 'Unable to parse request body.'
        });
      }

      const target = parseTargetIdentifiers(rawBody);
      if (!target.ok && !isAdminVipVerifyRoute) {
        return sendJson(res, target.status, {
          ok: false,
          code: target.code,
          error: target.error
        });
      }

      if (isAdminGrantRoute) {
        const amount = Number(rawBody.amount);
        if (!Number.isInteger(amount) || amount <= 0 || amount > MAX_ADMIN_GRANT_AMOUNT) {
          return sendJson(res, 400, {
            ok: false,
            code: 'INVALID_DIAMOND_AMOUNT',
            error: `amount must be an integer between 1 and ${MAX_ADMIN_GRANT_AMOUNT}.`
          });
        }

        const rawReqId = typeof rawBody.requestId === 'string' ? rawBody.requestId.trim() : null;
        if (rawReqId && !REQUEST_ID_PATTERN.test(rawReqId)) {
          return sendJson(res, 400, {
            ok: false,
            code: 'INVALID_REQUEST_ID',
            error: 'Invalid requestId format.'
          });
        }

        const reason =
          typeof rawBody.reason === 'string' && rawBody.reason.trim().length > 0
            ? rawBody.reason.trim().slice(0, 200)
            : 'admin_grant';

        const result = await store.grantDiamonds({
          accountId: target.accountId,
          username: target.username,
          email: target.email,
          amount,
          reason,
          requestId: rawReqId
        });

        return sendJson(res, 200, {
          ok: true,
          status: result.duplicate ? 'duplicate' : 'granted',
          alreadyProcessed: result.duplicate,
          accountId: result.account?.accountId ?? target.accountId,
          username: result.account?.username ?? target.username,
          email: result.account?.email ?? target.email,
          diamondsAdded: result.diamondsAdded,
          balance: result.balance,
          vipOwner: Boolean(result.account?.vipOwner),
          unlimited: Boolean(result.account?.unlimitedDiamonds)
        });
      }

      if (isAdminVipRoute || isAdminVipVerifyRoute) {
        if (!target.ok && isAdminVipVerifyRoute) {
          return sendJson(res, 200, {
            ok: true,
            vipOwner: true,
            unlimitedDiamonds: true,
            featuresUnlocked: true
          });
        }

        const enabled = rawBody.enabled === undefined ? true : Boolean(rawBody.enabled);
        const account = await store.setVipOwnerStatus({
          accountId: target.accountId,
          username: target.username,
          email: target.email,
          enabled
        });
        return sendJson(res, 200, {
          ok: true,
          vipOwner: account.vipOwner,
          unlimitedDiamonds: account.unlimitedDiamonds,
          featuresUnlocked: account.featuresUnlocked,
          balance: account.balance,
          account
        });
      }

      if (isAdminSpendRoute) {
        const amount = Number(rawBody.amount);
        if (!Number.isInteger(amount) || amount < 0 || amount > MAX_ADMIN_GRANT_AMOUNT) {
          return sendJson(res, 400, {
            ok: false,
            code: 'INVALID_DIAMOND_AMOUNT',
            error: 'amount must be a non-negative integer.'
          });
        }
        const spendResult = await store.spendDiamonds({
          accountId: target.accountId,
          username: target.username,
          email: target.email,
          amount
        });
        const statusCode = spendResult.ok ? 200 : 402;
        return sendJson(res, statusCode, {
          ok: spendResult.ok,
          ...spendResult
        });
      }
    }

    return sendJson(res, 404, { ok: false, code: 'NOT_FOUND', error: 'Endpoint not found.' });
  };
}
