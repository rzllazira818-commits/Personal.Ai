import test from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { FileDiamondStore, OWNER_VIP_DIAMONDS } from '../src/store.js';
import {
  createAppHandler,
  extractTargetFromSupportMessage,
  extractVelvetChatAccountId
} from '../src/trakteerWebhook.js';

const TEST_WEBHOOK_TOKEN = 'test-trakteer-secret-token-value';
const TEST_ADMIN_SECRET = 'test-admin-secret-value';

async function withTestServer({
  webhookToken = TEST_WEBHOOK_TOKEN,
  adminSecret = TEST_ADMIN_SECRET
} = {}) {
  const tempDir = await fs.mkdtemp(path.join(os.tmpdir(), 'velvetchat-trakteer-'));
  const store = new FileDiamondStore({ baseDir: tempDir });
  const server = http.createServer(createAppHandler({ webhookToken, adminSecret, store }));

  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address();
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  return {
    baseUrl,
    tempDir,
    store,
    async close() {
      await new Promise((resolve) => server.close(resolve));
      await fs.rm(tempDir, { recursive: true, force: true });
    }
  };
}

async function postJson(baseUrl, pathName, body, headers = {}) {
  const response = await fetch(`${baseUrl}${pathName}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...headers },
    body: typeof body === 'string' ? body : JSON.stringify(body)
  });
  const json = await response.json();
  return { status: response.status, json };
}

async function postWebhook(baseUrl, body, token = TEST_WEBHOOK_TOKEN) {
  const headers = {};
  if (token !== null) {
    headers['X-Webhook-Token'] = token;
  }
  return postJson(baseUrl, '/api/webhooks/trakteer', body, headers);
}

test('extractVelvetChatAccountId and extractTargetFromSupportMessage parse ID, email, and @username', () => {
  assert.equal(extractVelvetChatAccountId('Topup VelvetChat ID: vc-104829 makasih'), 'VC-104829');
  assert.equal(extractVelvetChatAccountId('VC-275918'), 'VC-275918');
  assert.equal(extractVelvetChatAccountId('tidak ada id akun'), null);

  const byEmail = extractTargetFromSupportMessage('Kirim diamond ke user@example.com dong');
  assert.equal(byEmail.email, 'user@example.com');

  const byUser = extractTargetFromSupportMessage('Topup untuk @LaziraDev');
  assert.equal(byUser.username, 'laziradev');
});

test('credits exact Diamond amounts for 1, 3, 9, and 15 Cendol packages', async () => {
  const ctx = await withTestServer();
  try {
    const cases = [
      { tx: 'trx-cendol-1', quantity: 1, expectedDiamonds: 80, account: 'VC-104829', expectedBalance: 80 },
      { tx: 'trx-cendol-3', quantity: 3, expectedDiamonds: 240, account: 'VC-104829', expectedBalance: 320 },
      { tx: 'trx-cendol-9', quantity: 9, expectedDiamonds: 820, account: 'VC-104829', expectedBalance: 1140 },
      { tx: 'trx-cendol-15', quantity: 15, expectedDiamonds: 1500, account: 'VC-998877', expectedBalance: 1500 }
    ];

    for (const item of cases) {
      const { status, json } = await postWebhook(ctx.baseUrl, {
        transaction_id: item.tx,
        supporter_name: 'Lazira Supporter',
        supporter_message: `Top up VelvetChat akun ${item.account}`,
        unit: 'Cendol',
        quantity: item.quantity,
        price: 15000,
        type: 'tip',
        created_at: '2026-12-11T10:00:00+07:00'
      });

      assert.equal(status, 200);
      assert.equal(json.ok, true);
      assert.equal(json.status, 'credited');
      assert.equal(json.alreadyProcessed, false);
      assert.equal(json.accountId, item.account);
      assert.equal(json.cendolUnits, item.quantity);
      assert.equal(json.diamondsAdded, item.expectedDiamonds);
      assert.equal(json.balance, item.expectedBalance);
    }

    const reloadedStore = new FileDiamondStore({ baseDir: ctx.tempDir });
    assert.equal(await reloadedStore.getAccountBalance('VC-104829'), 1140);
    assert.equal(await reloadedStore.getAccountBalance('VC-998877'), 1500);
  } finally {
    await ctx.close();
  }
});

test('handles duplicate and concurrent identical transaction_id idempotently without double crediting', async () => {
  const ctx = await withTestServer();
  try {
    const payload = {
      transaction_id: 'trx-idempotent-001',
      supporter_name: 'Tester',
      supporter_message: 'Akun VC-554433',
      unit: 'Cendol',
      quantity: 9
    };

    const [first, second, third] = await Promise.all([
      postWebhook(ctx.baseUrl, payload),
      postWebhook(ctx.baseUrl, payload),
      postWebhook(ctx.baseUrl, payload)
    ]);

    const results = [first, second, third];
    for (const res of results) {
      assert.equal(res.status, 200);
      assert.equal(res.json.ok, true);
    }

    const creditedResponses = results.filter((r) => r.json.status === 'credited');
    const duplicateResponses = results.filter((r) => r.json.status === 'duplicate');

    assert.equal(creditedResponses.length, 1);
    assert.equal(duplicateResponses.length, 2);
    assert.equal(creditedResponses[0].json.diamondsAdded, 820);
    assert.equal(duplicateResponses[0].json.diamondsAdded, 0);
    assert.equal(duplicateResponses[0].json.alreadyProcessed, true);
    assert.equal(await ctx.store.getAccountBalance('VC-554433'), 820);
  } finally {
    await ctx.close();
  }
});

test('hidden admin diamond grant adds 80 diamonds by accountId, username, or email and rejects unauthorized callers', async () => {
  const ctx = await withTestServer();
  try {
    const unauth = await postJson(ctx.baseUrl, '/api/internal/admin/diamonds/grant', {
      accountId: 'VC-104829',
      amount: 80
    });
    assert.equal(unauth.status, 401);

    const wrongSecret = await postJson(
      ctx.baseUrl,
      '/api/internal/admin/diamonds/grant',
      { accountId: 'VC-104829', amount: 80 },
      { 'X-Admin-Secret': 'wrong-secret' }
    );
    assert.equal(wrongSecret.status, 401);

    // Grant 80 diamonds by accountId + link username/email
    const grantById = await postJson(
      ctx.baseUrl,
      '/api/internal/admin/diamonds/grant',
      {
        accountId: 'VC-104829',
        username: 'lazira_user',
        email: 'tester@example.com',
        amount: 80,
        reason: 'testing_80_diamonds',
        requestId: 'req-test-80-1'
      },
      { 'X-Admin-Secret': TEST_ADMIN_SECRET }
    );
    assert.equal(grantById.status, 200);
    assert.equal(grantById.json.ok, true);
    assert.equal(grantById.json.diamondsAdded, 80);
    assert.equal(grantById.json.balance, 80);

    // Grant again using email via Bearer header -> resolves same canonical account
    const grantByEmail = await postJson(
      ctx.baseUrl,
      '/api/internal/admin/diamonds/grant',
      {
        email: 'tester@example.com',
        amount: 40
      },
      { Authorization: `Bearer ${TEST_ADMIN_SECRET}` }
    );
    assert.equal(grantByEmail.status, 200);
    assert.equal(grantByEmail.json.accountId, 'VC-104829');
    assert.equal(grantByEmail.json.balance, 120);

    // Webhook referencing @lazira_user resolves to the same account
    const webhookRes = await postWebhook(ctx.baseUrl, {
      transaction_id: 'trx-by-username-1',
      supporter_message: 'Untuk @lazira_user',
      unit: 'Cendol',
      quantity: 1
    });
    assert.equal(webhookRes.status, 200);
    assert.equal(webhookRes.json.accountId, 'VC-104829');
    assert.equal(webhookRes.json.diamondsAdded, 80);
    assert.equal(webhookRes.json.balance, 200);
  } finally {
    await ctx.close();
  }
});

test('VIP Owner/Developer activation makes Diamonds unlimited and feature spending free', async () => {
  const ctx = await withTestServer();
  try {
    const vipActivate = await postJson(
      ctx.baseUrl,
      '/api/internal/admin/vip',
      {
        accountId: 'VC-275918',
        email: 'rzl.lazira818@gmail.com',
        enabled: true
      },
      { 'X-Admin-Secret': TEST_ADMIN_SECRET }
    );
    assert.equal(vipActivate.status, 200);
    assert.equal(vipActivate.json.vipOwner, true);
    assert.equal(vipActivate.json.unlimitedDiamonds, true);
    assert.equal(vipActivate.json.featuresUnlocked, true);
    assert.equal(vipActivate.json.balance, OWNER_VIP_DIAMONDS);

    // Spending 120 Diamonds costs 0 and keeps unlimited balance intact
    const spendRes = await postJson(
      ctx.baseUrl,
      '/api/internal/admin/diamonds/spend',
      { accountId: 'VC-275918', amount: 120 },
      { 'X-Admin-Secret': TEST_ADMIN_SECRET }
    );
    assert.equal(spendRes.status, 200);
    assert.equal(spendRes.json.freeForVip, true);
    assert.equal(spendRes.json.costPaid, 0);
    assert.equal(spendRes.json.unlimited, true);
    assert.equal(spendRes.json.balance, OWNER_VIP_DIAMONDS);
  } finally {
    await ctx.close();
  }
});

test('rejects invalid or missing X-Webhook-Token and unconfigured secrets', async () => {
  const ctx = await withTestServer();
  try {
    const missingToken = await postWebhook(
      ctx.baseUrl,
      { transaction_id: 'trx-unauth-1', supporter_message: 'VC-104829', quantity: 3 },
      null
    );
    assert.equal(missingToken.status, 401);

    const wrongToken = await postWebhook(
      ctx.baseUrl,
      { transaction_id: 'trx-unauth-2', supporter_message: 'VC-104829', quantity: 3 },
      'wrong-token-value'
    );
    assert.equal(wrongToken.status, 401);
  } finally {
    await ctx.close();
  }

  const unconfiguredCtx = await withTestServer({ webhookToken: '', adminSecret: '' });
  try {
    const webhookRes = await postWebhook(
      unconfiguredCtx.baseUrl,
      { transaction_id: 'trx-unconf-1', supporter_message: 'VC-104829', quantity: 3 },
      'anything'
    );
    assert.equal(webhookRes.status, 503);
    assert.equal(webhookRes.json.code, 'WEBHOOK_NOT_CONFIGURED');

    const adminRes = await postJson(
      unconfiguredCtx.baseUrl,
      '/api/internal/admin/diamonds/grant',
      { accountId: 'VC-104829', amount: 80 },
      { 'X-Admin-Secret': 'anything' }
    );
    assert.equal(adminRes.status, 503);
    assert.equal(adminRes.json.code, 'ADMIN_SECRET_NOT_CONFIGURED');
  } finally {
    await unconfiguredCtx.close();
  }
});

test('rejects unsupported Cendol quantity, unsupported unit, or missing account identifier', async () => {
  const ctx = await withTestServer();
  try {
    const badQty = await postWebhook(ctx.baseUrl, {
      transaction_id: 'trx-bad-qty',
      supporter_message: 'VC-104829',
      unit: 'Cendol',
      quantity: 5
    });
    assert.equal(badQty.status, 422);
    assert.equal(badQty.json.code, 'UNSUPPORTED_CENDOL_PACKAGE');

    const missingId = await postWebhook(ctx.baseUrl, {
      transaction_id: 'trx-no-id',
      supporter_message: 'Semangat terus ya!',
      unit: 'Cendol',
      quantity: 3
    });
    assert.equal(missingId.status, 422);
    assert.equal(missingId.json.code, 'ACCOUNT_ID_NOT_FOUND');

    const badUnit = await postWebhook(ctx.baseUrl, {
      transaction_id: 'trx-bad-unit',
      supporter_message: 'VC-104829',
      unit: 'Kopi',
      quantity: 3
    });
    assert.equal(badUnit.status, 422);
    assert.equal(badUnit.json.code, 'UNSUPPORTED_UNIT');
  } finally {
    await ctx.close();
  }
});

test('health endpoint returns ok', async () => {
  const ctx = await withTestServer();
  try {
    const res = await fetch(`${ctx.baseUrl}/health`);
    assert.equal(res.status, 200);
    const json = await res.json();
    assert.equal(json.ok, true);
  } finally {
    await ctx.close();
  }
});
