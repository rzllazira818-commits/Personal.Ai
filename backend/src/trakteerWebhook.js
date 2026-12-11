import crypto from 'node:crypto';

export const CENDOL_PACKAGE_MAP = Object.freeze({
  3: 240,
  9: 820,
  15: 1500
});

const MAX_BODY_BYTES = 64 * 1024;
const TRANSACTION_ID_PATTERN = /^[A-Za-z0-9._:-]{1,128}$/;
const ACCOUNT_ID_PATTERN = /\b(VC-[A-Z0-9]{4,16})\b/i;
const BLOCKED_EVENT_TYPES = new Set(['refund', 'void', 'cancel', 'cancelled', 'chargeback']);

export function verifyWebhookToken(providedToken, expectedToken) {
  if (typeof expectedToken !== 'string' || expectedToken.trim().length === 0) {
    return { valid: false, status: 503, code: 'WEBHOOK_NOT_CONFIGURED', error: 'Webhook token is not configured.' };
  }
  if (typeof providedToken !== 'string' || providedToken.length === 0) {
    return { valid: false, status: 401, code: 'MISSING_WEBHOOK_TOKEN', error: 'Missing X-Webhook-Token header.' };
  }
  const providedBuf = Buffer.from(providedToken, 'utf8');
  const expectedBuf = Buffer.from(expectedToken, 'utf8');
  if (providedBuf.length !== expectedBuf.length || !crypto.timingSafeEqual(providedBuf, expectedBuf)) {
    return { valid: false, status: 401, code: 'INVALID_WEBHOOK_TOKEN', error: 'Invalid webhook token.' };
  }
  return { valid: true };
}

export function extractVelvetChatAccountId(note) {
  if (typeof note !== 'string') return null;
  const bounded = note.slice(0, 1000);
  const match = ACCOUNT_ID_PATTERN.exec(bounded);
  return match ? match[1].toUpperCase() : null;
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
      error: 'Cendol quantity must match a valid Diamond package (3, 9, or 15 Cendol).'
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

  const accountId = extractVelvetChatAccountId(rawNote);
  if (!accountId) {
    return {
      ok: false,
      status: 422,
      code: 'ACCOUNT_ID_NOT_FOUND',
      error: 'VelvetChat account ID (e.g. VC-104829) was not found in supporter_message.'
    };
  }

  const supporterName = typeof body.supporter_name === 'string' ? body.supporter_name.trim().slice(0, 120) : '';
  const price = typeof body.price === 'number' && Number.isFinite(body.price) ? body.price : null;
  const createdAt = typeof body.created_at === 'string' ? body.created_at.trim().slice(0, 64) : null;

  return {
    ok: true,
    data: {
      transactionId: rawTxId,
      accountId,
      cendolUnits: rawQuantity,
      diamondsAdded: CENDOL_PACKAGE_MAP[rawQuantity],
      supporterName,
      price,
      createdAt
    }
  };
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

export function createAppHandler({ webhookToken, store }) {
  if (!store || typeof store.creditTransactionOnce !== 'function') {
    throw new Error('A valid store with creditTransactionOnce is required');
  }

  return async function handleRequest(req, res) {
    const urlPath = (req.url || '/').split('?')[0];

    if (req.method === 'GET' && urlPath === '/health') {
      return sendJson(res, 200, { ok: true, service: 'velvetchat-trakteer-webhook' });
    }

    const isWebhookRoute =
      req.method === 'POST' &&
      (urlPath === '/api/webhooks/trakteer' || urlPath === '/webhooks/trakteer' || urlPath === '/webhook/trakteer');

    if (!isWebhookRoute) {
      return sendJson(res, 404, { ok: false, code: 'NOT_FOUND', error: 'Endpoint not found.' });
    }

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
        accountId: parsed.data.accountId,
        cendolUnits: parsed.data.cendolUnits,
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
  };
}
