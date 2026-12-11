import test from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { FileDiamondStore } from '../src/store.js';
import { createAppHandler, extractVelvetChatAccountId } from '../src/trakteerWebhook.js';

const TEST_TOKEN = 'test-trakteer-secret-token-value';

async function withTestServer(webhookToken = TEST_TOKEN) {
  const tempDir = await fs.mkdtemp(path.join(os.tmpdir(), 'velvetchat-trakteer-'));
  const store = new FileDiamondStore({ baseDir: tempDir });
  const server = http.createServer(createAppHandler({ webhookToken, store }));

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

async function postWebhook(baseUrl, body, token = TEST_TOKEN) {
  const headers = { 'Content-Type': 'application/json' };
  if (token !== null) {
    headers['X-Webhook-Token'] = token;
  }
  const response = await fetch(`${baseUrl}/api/webhooks/trakteer`, {
    method: 'POST',
    headers,
    body: typeof body === 'string' ? body : JSON.stringify(body)
  });
  const json = await response.json();
  return { status: response.status, json };
}

test('extractVelvetChatAccountId normalizes VelvetChat ID from support message', () => {
  assert.equal(extractVelvetChatAccountId('Topup VelvetChat ID: vc-104829 makasih'), 'VC-104829');
  assert.equal(extractVelvetChatAccountId('VC-275918'), 'VC-275918');
  assert.equal(extractVelvetChatAccountId('tidak ada id akun'), null);
});

test('credits exact Diamond amounts for 3, 9, and 15 Cendol packages', async () => {
  const ctx = await withTestServer();
  try {
    const cases = [
      { tx: 'trx-cendol-3', quantity: 3, expectedDiamonds: 240, account: 'VC-104829', expectedBalance: 240 },
      { tx: 'trx-cendol-9', quantity: 9, expectedDiamonds: 820, account: 'VC-104829', expectedBalance: 1060 },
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

    // Verify persistence across new FileDiamondStore instance
    const reloadedStore = new FileDiamondStore({ baseDir: ctx.tempDir });
    assert.equal(await reloadedStore.getAccountBalance('VC-104829'), 1060);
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

test('rejects invalid or missing X-Webhook-Token and unconfigured server token', async () => {
  const ctx = await withTestServer();
  try {
    const missingToken = await postWebhook(
      ctx.baseUrl,
      { transaction_id: 'trx-unauth-1', supporter_message: 'VC-104829', quantity: 3 },
      null
    );
    assert.equal(missingToken.status, 401);
    assert.equal(missingToken.json.ok, false);

    const wrongToken = await postWebhook(
      ctx.baseUrl,
      { transaction_id: 'trx-unauth-2', supporter_message: 'VC-104829', quantity: 3 },
      'wrong-token-value'
    );
    assert.equal(wrongToken.status, 401);
    assert.equal(wrongToken.json.ok, false);
  } finally {
    await ctx.close();
  }

  const unconfiguredCtx = await withTestServer('');
  try {
    const res = await postWebhook(
      unconfiguredCtx.baseUrl,
      { transaction_id: 'trx-unconf-1', supporter_message: 'VC-104829', quantity: 3 },
      'anything'
    );
    assert.equal(res.status, 503);
    assert.equal(res.json.code, 'WEBHOOK_NOT_CONFIGURED');
  } finally {
    await unconfiguredCtx.close();
  }
});

test('rejects unsupported Cendol quantity, unsupported unit, or missing VelvetChat account ID', async () => {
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
