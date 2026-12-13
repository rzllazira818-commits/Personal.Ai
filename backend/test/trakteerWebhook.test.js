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
const TEST_SESSION_SECRET = 'test-session-signing-secret-value';

async function withTestServer({
  webhookToken = TEST_WEBHOOK_TOKEN,
  adminSecret = TEST_ADMIN_SECRET,
  sessionSecret = TEST_SESSION_SECRET,
  verifyGoogleIdToken
} = {}) {
  const tempDir = await fs.mkdtemp(path.join(os.tmpdir(), 'velvetchat-trakteer-'));
  const store = new FileDiamondStore({ baseDir: tempDir });
  const server = http.createServer(
    createAppHandler({
      webhookToken,
      adminSecret,
      sessionSecret,
      verifyGoogleIdToken,
      store
    })
  );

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

async function getJson(baseUrl, pathName, headers = {}) {
  const response = await fetch(`${baseUrl}${pathName}`, {
    method: 'GET',
    headers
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

test('password register/login and server state preserve Diamond balance, history, and owned items across re-login', async () => {
  const ctx = await withTestServer();
  try {
    // 1. Register new account
    const reg = await postJson(ctx.baseUrl, '/api/auth/register', {
      email: 'player1@example.com',
      username: 'player_one',
      password: 'Password123!',
      displayName: 'Player One'
    });
    assert.equal(reg.status, 201);
    assert.equal(reg.json.ok, true);
    assert.ok(reg.json.token);
    assert.equal(reg.json.account.passwordHash, undefined);
    const accountId = reg.json.account.accountId;
    const token = reg.json.token;

    // 2. Redeem code on server
    const redeemRes = await postJson(
      ctx.baseUrl,
      '/api/account/redeem',
      { code: 'DIAMOND240' },
      { Authorization: `Bearer ${token}` }
    );
    assert.equal(redeemRes.status, 200);
    assert.equal(redeemRes.json.reward, 240);
    assert.equal(redeemRes.json.account.balance, 240);

    // 3. Receive Trakteer top-up by accountId
    const webhookRes = await postWebhook(ctx.baseUrl, {
      transaction_id: 'trx-player1-001',
      supporter_message: `Topup ${accountId}`,
      unit: 'Cendol',
      quantity: 3
    });
    assert.equal(webhookRes.status, 200);
    assert.equal(webhookRes.json.balance, 540);

    // 4. Spend 120 Diamonds to unlock adult_mode_30d item
    const spendRes = await postJson(
      ctx.baseUrl,
      '/api/account/spend',
      { amount: 120, itemKey: 'adult_mode_30d', actionLabel: 'Buka Mode Dewasa (18+) 30 Hari' },
      { Authorization: `Bearer ${token}` }
    );
    assert.equal(spendRes.status, 200);
    assert.equal(spendRes.json.balance, 420);
    assert.ok(spendRes.json.account.ownedItems.includes('adult_mode_30d'));
    assert.equal(spendRes.json.account.adultModePurchased, true);

    // 5. Simulate fresh device re-login with password
    const loginRes = await postJson(ctx.baseUrl, '/api/auth/login', {
      identifier: 'player1@example.com',
      password: 'Password123!'
    });
    assert.equal(loginRes.status, 200);
    assert.equal(loginRes.json.account.accountId, accountId);
    assert.equal(loginRes.json.account.balance, 420);
    assert.ok(loginRes.json.account.ownedItems.includes('adult_mode_30d'));
    assert.equal(loginRes.json.account.history.length, 3);

    // Unauthenticated access to /api/account/state is rejected
    const unauth = await getJson(ctx.baseUrl, '/api/account/state');
    assert.equal(unauth.status, 401);
  } finally {
    await ctx.close();
  }
});

test('Google Sign-In without Firebase verifies ID token and grants Owner VIP automatically for developer email', async () => {
  const ctx = await withTestServer({
    verifyGoogleIdToken: async (idToken) => {
      assert.equal(idToken, 'mock-google-id-token-payload');
      return {
        sub: 'google-sub-owner-001',
        email: 'rzl.lazira818@gmail.com',
        displayName: 'Lazira Dev',
        photoUrl: 'https://example.com/avatar.png'
      };
    }
  });
  try {
    const authRes = await postJson(ctx.baseUrl, '/api/auth/google', {
      idToken: 'mock-google-id-token-payload'
    });
    assert.equal(authRes.status, 200);
    assert.equal(authRes.json.ok, true);
    assert.ok(authRes.json.token);
    assert.equal(authRes.json.account.accountId, 'VC-275918');
    assert.equal(authRes.json.account.vipOwner, true);
    assert.equal(authRes.json.account.unlimitedDiamonds, true);
    assert.equal(authRes.json.account.balance, OWNER_VIP_DIAMONDS);

    // Spending 80 Diamonds for VIP costs 0
    const spendRes = await postJson(
      ctx.baseUrl,
      '/api/account/spend',
      { amount: 80, itemKey: 'phone_unlock:aira', actionLabel: 'Buka HP Karakter' },
      { Authorization: `Bearer ${authRes.json.token}` }
    );
    assert.equal(spendRes.status, 200);
    assert.equal(spendRes.json.freeForVip, true);
    assert.equal(spendRes.json.costPaid, 0);
    assert.equal(spendRes.json.balance, OWNER_VIP_DIAMONDS);
  } finally {
    await ctx.close();
  }
});

test('credits exact Diamond amounts for 1, 3, 9, and 15 Cendol packages', async () => {
  const ctx = await withTestServer();
  try {
    const cases = [
      { tx: 'trx-cendol-1', quantity: 1, expectedDiamonds: 80, account: 'VC-104829', expectedBalance: 80 },
      { tx: 'trx-cendol-3', quantity: 3, expectedDiamonds: 300, account: 'VC-104829', expectedBalance: 380 },
      { tx: 'trx-cendol-9', quantity: 9, expectedDiamonds: 900, account: 'VC-104829', expectedBalance: 1280 },
      { tx: 'trx-cendol-15', quantity: 15, expectedDiamonds: 1600, account: 'VC-998877', expectedBalance: 1600 }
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
    assert.equal(await reloadedStore.getAccountBalance('VC-104829'), 1280);
    assert.equal(await reloadedStore.getAccountBalance('VC-998877'), 1600);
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
    assert.equal(creditedResponses[0].json.diamondsAdded, 900);
    assert.equal(duplicateResponses[0].json.diamondsAdded, 0);
    assert.equal(duplicateResponses[0].json.alreadyProcessed, true);
    assert.equal(await ctx.store.getAccountBalance('VC-554433'), 900);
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
    assert.equal(grantById.json.diamondsAdded, 80);
    assert.equal(grantById.json.balance, 80);
  } finally {
    await ctx.close();
  }
});

test('create custom gift code and redeem it on another account', async () => {
  const ctx = await withTestServer();
  try {
    // 1. Register Alice and give diamonds
    const regAlice = await postJson(ctx.baseUrl, '/api/auth/register', {
      username: 'alice_gifter',
      password: 'password123'
    });
    assert.equal(regAlice.status, 201);
    const aliceToken = regAlice.json.token;

    // Grant diamonds to Alice
    await postJson(
      ctx.baseUrl,
      '/api/internal/admin/diamonds/grant',
      { username: 'alice_gifter', amount: 100 },
      { 'X-Admin-Secret': TEST_ADMIN_SECRET }
    );

    // 2. Alice creates custom gift code 'HADIAH-KEDUA' for 50 diamonds
    const createRes = await postJson(
      ctx.baseUrl,
      '/api/account/gift',
      { amount: 50, code: 'HADIAH-KEDUA' },
      { Authorization: `Bearer ${aliceToken}` }
    );
    assert.equal(createRes.status, 200);
    assert.equal(createRes.json.gift.code, 'HADIAH-KEDUA');
    assert.equal(createRes.json.gift.amount, 50);

    // 3. Register Bob
    const regBob = await postJson(ctx.baseUrl, '/api/auth/register', {
      username: 'bob_receiver',
      password: 'password123'
    });
    assert.equal(regBob.status, 201);
    const bobToken = regBob.json.token;

    // 4. Bob redeems 'HADIAH-KEDUA'
    const redeemRes = await postJson(
      ctx.baseUrl,
      '/api/account/redeem',
      { code: 'HADIAH-KEDUA' },
      { Authorization: `Bearer ${bobToken}` }
    );
    assert.equal(redeemRes.status, 200);
    assert.equal(redeemRes.json.reward, 50);
    assert.equal(redeemRes.json.account.balance, 50);

    // 5. Duplicate redeem fails
    const dupRedeem = await postJson(
      ctx.baseUrl,
      '/api/account/redeem',
      { code: 'HADIAH-KEDUA' },
      { Authorization: `Bearer ${bobToken}` }
    );
    assert.equal(dupRedeem.status, 409);
  } finally {
    await ctx.close();
  }
});

test('multi-recipient gift code with custom amount and quota', async () => {
  const ctx = await withTestServer();
  try {
    const regAlice = await postJson(ctx.baseUrl, '/api/auth/register', {
      username: 'alice_multi',
      password: 'password123'
    });
    const aliceToken = regAlice.json.token;

    await postJson(
      ctx.baseUrl,
      '/api/internal/admin/diamonds/grant',
      { username: 'alice_multi', amount: 200 },
      { 'X-Admin-Secret': TEST_ADMIN_SECRET }
    );

    // Alice creates code 'RAME-RAME' with 20 diamonds per person and quota of 2 people (total cost = 40)
    const createRes = await postJson(
      ctx.baseUrl,
      '/api/account/gift',
      { amount: 20, quota: 2, code: 'RAME-RAME' },
      { Authorization: `Bearer ${aliceToken}` }
    );
    assert.equal(createRes.status, 200);
    assert.equal(createRes.json.gift.amount, 20);
    assert.equal(createRes.json.gift.quota, 2);

    // Register Bob & Charlie
    const regBob = await postJson(ctx.baseUrl, '/api/auth/register', { username: 'bob_user', password: 'password123' });
    const bobToken = regBob.json.token;
    const regCharlie = await postJson(ctx.baseUrl, '/api/auth/register', { username: 'charlie_user', password: 'password123' });
    const charlieToken = regCharlie.json.token;

    // Bob redeems successfully
    const bobRedeem = await postJson(
      ctx.baseUrl,
      '/api/account/redeem',
      { code: 'RAME-RAME' },
      { Authorization: `Bearer ${bobToken}` }
    );
    assert.equal(bobRedeem.status, 200);
    assert.equal(bobRedeem.json.reward, 20);

    // Charlie redeems successfully
    const charlieRedeem = await postJson(
      ctx.baseUrl,
      '/api/account/redeem',
      { code: 'RAME-RAME' },
      { Authorization: `Bearer ${charlieToken}` }
    );
    assert.equal(charlieRedeem.status, 200);
    assert.equal(charlieRedeem.json.reward, 20);

    // Bob trying to redeem again fails with ALREADY_CLAIMED_BY_USER
    const bobRepeatRedeem = await postJson(
      ctx.baseUrl,
      '/api/account/redeem',
      { code: 'RAME-RAME' },
      { Authorization: `Bearer ${bobToken}` }
    );
    assert.equal(bobRepeatRedeem.status, 409);

    // Third user (David) fails with quota exhausted
    const regDavid = await postJson(ctx.baseUrl, '/api/auth/register', { username: 'david_user', password: 'password123' });
    const davidToken = regDavid.json.token;
    const davidRedeem = await postJson(
      ctx.baseUrl,
      '/api/account/redeem',
      { code: 'RAME-RAME' },
      { Authorization: `Bearer ${davidToken}` }
    );
    assert.equal(davidRedeem.status, 409);
  } finally {
    await ctx.close();
  }
});


test('creator profile search, subscribe, and direct diamond gift transfer with recipient validation', async () => {
  const ctx = await withTestServer();
  try {
    // 1. Search for owner / creator
    const searchRes = await fetch(`${ctx.baseUrl}/api/creator/search?query=dev`);
    const searchJson = await searchRes.json();
    assert.equal(searchRes.status, 200);
    assert.ok(searchJson.creators.length > 0);
    const ownerCreator = searchJson.creators.find((c) => c.accountId === 'VC-275918');
    assert.ok(ownerCreator);
    assert.equal(ownerCreator.displayName, 'Rizal Lazira');

    // 2. Register user Charlie and grant 100 diamonds
    const regCharlie = await postJson(ctx.baseUrl, '/api/auth/register', {
      username: 'charlie_fan',
      password: 'password123'
    });
    assert.equal(regCharlie.status, 201);
    const charlieToken = regCharlie.json.token;
    const charlieId = regCharlie.json.account.accountId;

    await postJson(
      ctx.baseUrl,
      '/api/internal/admin/diamonds/grant',
      { accountId: charlieId, amount: 100 },
      { 'X-Admin-Secret': TEST_ADMIN_SECRET }
    );

    // 3. Charlie subscribes to VC-275918
    const subRes = await postJson(
      ctx.baseUrl,
      '/api/creator/subscribe',
      { targetAccountId: 'VC-275918' },
      { Authorization: `Bearer ${charlieToken}` }
    );
    assert.equal(subRes.status, 200);
    assert.equal(subRes.json.isSubscribed, true);

    // 4. Charlie transfers 25 Diamonds to VC-275918
    const transferRes = await postJson(
      ctx.baseUrl,
      '/api/account/transfer',
      { targetAccountId: 'VC-275918', amount: 25 },
      { Authorization: `Bearer ${charlieToken}` }
    );
    assert.equal(transferRes.status, 200);
    assert.equal(transferRes.json.amount, 25);
    assert.equal(transferRes.json.senderBalance, 75);
    assert.equal(transferRes.json.recipient.accountId, 'VC-275918');

    // 5. Transfer to non-existent ID fails with 404
    const failTransfer = await postJson(
      ctx.baseUrl,
      '/api/account/transfer',
      { targetAccountId: 'VC-999999', amount: 25 },
      { Authorization: `Bearer ${charlieToken}` }
    );
    assert.equal(failTransfer.status, 404);
  } finally {
    await ctx.close();
  }
});

