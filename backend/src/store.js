import crypto from 'node:crypto';
import fs from 'node:fs/promises';
import path from 'node:path';
import { hashPassword, verifyPassword } from './auth.js';

export const OWNER_VIP_DIAMONDS = 999999;
export const OWNER_ACCOUNT_ID = 'VC-275918';
export const OWNER_EMAIL = 'rzl.lazira818@gmail.com';
export const ADULT_MODE_DURATION_MILLIS = 30 * 24 * 60 * 60 * 1000;
export const GIFT_EXPIRY_MILLIS = 7 * 24 * 60 * 60 * 1000;
export const GIFT_NOMINAL_OPTIONS = new Set([25, 50, 100]);

export const ACTIVE_REDEEM_PERIOD = '2026-W50';
// 2026-12-18 23:59:59 UTC
export const ACTIVE_PERIOD_EXPIRES_AT_MILLIS = 1_797_638_399_000;
const PREV_PERIOD_EXPIRES_AT_MILLIS = 1_796_601_599_000;

export const PERIOD_REDEEM_CODES = Object.freeze({
  DIAMOND240: { code: 'DIAMOND240', reward: 240, periodId: ACTIVE_REDEEM_PERIOD, expiresAtMillis: ACTIVE_PERIOD_EXPIRES_AT_MILLIS },
  DIAMOND820: { code: 'DIAMOND820', reward: 820, periodId: ACTIVE_REDEEM_PERIOD, expiresAtMillis: ACTIVE_PERIOD_EXPIRES_AT_MILLIS },
  DIAMOND1500: { code: 'DIAMOND1500', reward: 1500, periodId: ACTIVE_REDEEM_PERIOD, expiresAtMillis: ACTIVE_PERIOD_EXPIRES_AT_MILLIS },
  VELVETTEST100: { code: 'VELVETTEST100', reward: 100, periodId: ACTIVE_REDEEM_PERIOD, expiresAtMillis: ACTIVE_PERIOD_EXPIRES_AT_MILLIS },
  VELVETSTART: { code: 'VELVETSTART', reward: 150, periodId: '2026-W49', expiresAtMillis: PREV_PERIOD_EXPIRES_AT_MILLIS },
  VELVET100: { code: 'VELVET100', reward: 100, periodId: '2026-W49', expiresAtMillis: PREV_PERIOD_EXPIRES_AT_MILLIS },
  VELVET240: { code: 'VELVET240', reward: 240, periodId: '2026-W49', expiresAtMillis: PREV_PERIOD_EXPIRES_AT_MILLIS },
  VELVET820: { code: 'VELVET820', reward: 820, periodId: '2026-W49', expiresAtMillis: PREV_PERIOD_EXPIRES_AT_MILLIS },
  VELVET1500: { code: 'VELVET1500', reward: 1500, periodId: '2026-W49', expiresAtMillis: PREV_PERIOD_EXPIRES_AT_MILLIS },
  VELVET2026W49: { code: 'VELVET2026W49', reward: 100, periodId: '2026-W49', expiresAtMillis: PREV_PERIOD_EXPIRES_AT_MILLIS },
  DIAMOND100W49: { code: 'DIAMOND100W49', reward: 100, periodId: '2026-W49', expiresAtMillis: PREV_PERIOD_EXPIRES_AT_MILLIS }
});

const DAILY_MISSION_REWARDS = Object.freeze({
  login: { reward: 1, title: 'Misi Login Harian' },
  chat15: { reward: 2, title: 'Misi 15 Pesan Chat' },
  export: { reward: 1, title: 'Misi Export Karakter (.velvet)' }
});

const FORBIDDEN_KEYS = new Set(['__proto__', 'constructor', 'prototype']);
const MAX_HISTORY_ENTRIES = 200;

function assertSafeKey(key, label) {
  if (typeof key !== 'string' || key.length === 0 || FORBIDDEN_KEYS.has(key)) {
    throw new Error(`Invalid ${label}`);
  }
}

export function normalizeAccountId(raw) {
  if (typeof raw !== 'string') return null;
  const trimmed = raw.trim();
  if (!trimmed || FORBIDDEN_KEYS.has(trimmed)) return null;
  return /^vc-/i.test(trimmed) ? trimmed.toUpperCase() : trimmed;
}

export function normalizeUsername(raw) {
  if (typeof raw !== 'string') return null;
  const cleaned = raw.trim().replace(/^@+/, '').toLowerCase();
  if (!cleaned || FORBIDDEN_KEYS.has(cleaned)) return null;
  return cleaned;
}

export function normalizeEmail(raw) {
  if (typeof raw !== 'string') return null;
  const cleaned = raw.trim().toLowerCase();
  if (!cleaned || !cleaned.includes('@') || FORBIDDEN_KEYS.has(cleaned)) return null;
  return cleaned;
}

function todayUtcKey(nowMs = Date.now()) {
  return new Date(nowMs).toISOString().slice(0, 10);
}

function deriveVelvetAccountId(seedInput, email = null) {
  const cleanEmail = typeof email === 'string' ? email.trim().toLowerCase() : '';
  if (cleanEmail === OWNER_EMAIL) {
    return OWNER_ACCOUNT_ID;
  }
  const cleanSeed = String(seedInput || '').trim().toLowerCase();
  if (cleanSeed === OWNER_EMAIL) {
    return OWNER_ACCOUNT_ID;
  }
  const digest = crypto.createHash('sha256').update(cleanSeed).digest();
  const rawInt = digest.readUInt32BE(0) & 0x7fffffff;
  let num = 100000 + (rawInt % 900000);
  if (`VC-${num}` === OWNER_ACCOUNT_ID) {
    num = num >= 999999 ? 100000 : num + 1;
  }
  return `VC-${num}`;
}

function isOwnerIdentity({ accountId, email }) {
  return (
    (typeof accountId === 'string' && accountId.toUpperCase() === OWNER_ACCOUNT_ID) ||
    (typeof email === 'string' && email.toLowerCase() === OWNER_EMAIL)
  );
}

function emptyState() {
  return {
    balances: Object.create(null),
    accounts: Object.create(null),
    processedTransactions: Object.create(null),
    processedGrants: Object.create(null),
    giftCodes: Object.create(null)
  };
}

function normalizeHistoryList(rawHistory) {
  if (!Array.isArray(rawHistory)) return [];
  return rawHistory
    .filter((entry) => entry && typeof entry === 'object' && typeof entry.type === 'string')
    .slice(0, MAX_HISTORY_ENTRIES)
    .map((entry) => ({
      id: typeof entry.id === 'string' ? entry.id : `hist_${crypto.randomBytes(6).toString('hex')}`,
      type: entry.type,
      title: typeof entry.title === 'string' ? entry.title.slice(0, 140) : '',
      amount: typeof entry.amount === 'number' && Number.isFinite(entry.amount) ? Math.trunc(entry.amount) : 0,
      balanceAfter:
        typeof entry.balanceAfter === 'number' && Number.isFinite(entry.balanceAfter)
          ? Math.max(0, Math.trunc(entry.balanceAfter))
          : 0,
      reference: typeof entry.reference === 'string' ? entry.reference.slice(0, 128) : null,
      timestamp: typeof entry.timestamp === 'number' && Number.isFinite(entry.timestamp) ? entry.timestamp : Date.now()
    }));
}

function normalizeDailyMissions(raw) {
  const today = todayUtcKey();
  if (!raw || typeof raw !== 'object' || raw.dateKey !== today) {
    return { dateKey: today, loginClaimed: false, chatClaimed: false, exportClaimed: false };
  }
  return {
    dateKey: today,
    loginClaimed: Boolean(raw.loginClaimed),
    chatClaimed: Boolean(raw.chatClaimed),
    exportClaimed: Boolean(raw.exportClaimed)
  };
}

function normalizeAccountRecord(key, raw) {
  const rec = raw && typeof raw === 'object' ? raw : {};
  const accountId = normalizeAccountId(rec.accountId) || key;
  const email = normalizeEmail(rec.email);
  const owner = Boolean(rec.vipOwner) || isOwnerIdentity({ accountId, email });
  const storedBalance =
    typeof rec.balance === 'number' && Number.isFinite(rec.balance) && rec.balance >= 0
      ? Math.floor(rec.balance)
      : 0;
  const ownedItems = Array.isArray(rec.ownedItems)
    ? Array.from(new Set(rec.ownedItems.filter((item) => typeof item === 'string' && item.trim().length > 0)))
    : [];
  const redeemedCodes = Array.isArray(rec.redeemedCodes)
    ? Array.from(new Set(rec.redeemedCodes.filter((c) => typeof c === 'string' && c.trim().length > 0)))
    : [];

  return {
    accountId,
    username: normalizeUsername(rec.username),
    email,
    displayName: typeof rec.displayName === 'string' && rec.displayName.trim() ? rec.displayName.trim().slice(0, 64) : null,
    photoUrl: typeof rec.photoUrl === 'string' && rec.photoUrl.trim() ? rec.photoUrl.trim().slice(0, 512) : null,
    authProvider: typeof rec.authProvider === 'string' ? rec.authProvider : 'local',
    googleSub: typeof rec.googleSub === 'string' ? rec.googleSub : null,
    passwordHash: typeof rec.passwordHash === 'string' ? rec.passwordHash : null,
    balance: owner ? Math.max(storedBalance, OWNER_VIP_DIAMONDS) : storedBalance,
    vipOwner: owner,
    unlimitedDiamonds: owner || Boolean(rec.unlimitedDiamonds),
    featuresUnlocked: owner || Boolean(rec.featuresUnlocked),
    adultModePurchased: owner || Boolean(rec.adultModePurchased),
    adultModeExpiresAtMillis:
      typeof rec.adultModeExpiresAtMillis === 'number' && Number.isFinite(rec.adultModeExpiresAtMillis)
        ? rec.adultModeExpiresAtMillis
        : 0,
    ownedItems,
    redeemedCodes,
    history: normalizeHistoryList(rec.history),
    dailyMissions: normalizeDailyMissions(rec.dailyMissions),
    createdAt: typeof rec.createdAt === 'string' ? rec.createdAt : new Date().toISOString(),
    updatedAt: typeof rec.updatedAt === 'string' ? rec.updatedAt : new Date().toISOString()
  };
}

export function sanitizeAccount(acc) {
  if (!acc) return null;
  const now = Date.now();
  const daily = normalizeDailyMissions(acc.dailyMissions);
  const adultActive = acc.vipOwner || acc.unlimitedDiamonds || (acc.adultModePurchased && acc.adultModeExpiresAtMillis > now);

  return {
    accountId: acc.accountId,
    username: acc.username,
    email: acc.email,
    displayName: acc.displayName,
    photoUrl: acc.photoUrl,
    authProvider: acc.authProvider,
    balance: acc.vipOwner ? Math.max(acc.balance, OWNER_VIP_DIAMONDS) : acc.balance,
    vipOwner: Boolean(acc.vipOwner),
    unlimitedDiamonds: Boolean(acc.vipOwner || acc.unlimitedDiamonds),
    featuresUnlocked: Boolean(acc.vipOwner || acc.featuresUnlocked),
    adultModePurchased: Boolean(adultActive),
    adultModeExpiresAtMillis: acc.vipOwner ? 0 : (adultActive ? acc.adultModeExpiresAtMillis : 0),
    ownedItems: [...(acc.ownedItems || [])],
    redeemedCodes: [...(acc.redeemedCodes || [])],
    history: [...(acc.history || [])],
    dailyMissions: daily,
    createdAt: acc.createdAt,
    updatedAt: acc.updatedAt
  };
}

function appendHistory(account, { type, title, amount, balanceAfter, reference = null, timestamp = Date.now() }) {
  const entry = {
    id: `hist_${crypto.randomBytes(6).toString('hex')}`,
    type,
    title: String(title || '').slice(0, 140),
    amount: Math.trunc(amount),
    balanceAfter: Math.max(0, Math.trunc(balanceAfter)),
    reference: reference ? String(reference).slice(0, 128) : null,
    timestamp
  };
  account.history = [entry, ...(account.history || [])].slice(0, MAX_HISTORY_ENTRIES);
}

function normalizeLoadedState(parsed) {
  const state = emptyState();
  if (parsed && typeof parsed === 'object') {
    if (parsed.balances && typeof parsed.balances === 'object') {
      for (const [k, v] of Object.entries(parsed.balances)) {
        if (!FORBIDDEN_KEYS.has(k) && typeof v === 'number' && Number.isFinite(v) && v >= 0) {
          state.balances[k] = Math.floor(v);
        }
      }
    }
    if (parsed.accounts && typeof parsed.accounts === 'object') {
      for (const [k, v] of Object.entries(parsed.accounts)) {
        if (!FORBIDDEN_KEYS.has(k) && v && typeof v === 'object') {
          const normalized = normalizeAccountRecord(k, v);
          state.accounts[k] = normalized;
          state.balances[k] = normalized.balance;
        }
      }
    }
    for (const [k, bal] of Object.entries(state.balances)) {
      if (!Object.prototype.hasOwnProperty.call(state.accounts, k)) {
        state.accounts[k] = normalizeAccountRecord(k, { accountId: k, balance: bal });
      }
    }
    if (parsed.processedTransactions && typeof parsed.processedTransactions === 'object') {
      for (const [k, v] of Object.entries(parsed.processedTransactions)) {
        if (!FORBIDDEN_KEYS.has(k) && v && typeof v === 'object') {
          state.processedTransactions[k] = v;
        }
      }
    }
    if (parsed.processedGrants && typeof parsed.processedGrants === 'object') {
      for (const [k, v] of Object.entries(parsed.processedGrants)) {
        if (!FORBIDDEN_KEYS.has(k) && v && typeof v === 'object') {
          state.processedGrants[k] = v;
        }
      }
    }
    if (parsed.giftCodes && typeof parsed.giftCodes === 'object') {
      for (const [k, v] of Object.entries(parsed.giftCodes)) {
        if (!FORBIDDEN_KEYS.has(k) && v && typeof v === 'object') {
          state.giftCodes[k] = v;
        }
      }
    }
  }
  return state;
}

function findAccountKey(state, { accountId, username, email, googleSub }) {
  const normId = normalizeAccountId(accountId);
  const normUser = normalizeUsername(username);
  const normEmail = normalizeEmail(email);
  const normSub = typeof googleSub === 'string' && googleSub.trim() ? googleSub.trim() : null;

  if (normId && Object.prototype.hasOwnProperty.call(state.accounts, normId)) {
    return normId;
  }

  for (const [key, acc] of Object.entries(state.accounts)) {
    if (normSub && acc.googleSub && acc.googleSub === normSub) {
      return key;
    }
    if (normId && acc.accountId && acc.accountId.toUpperCase() === normId.toUpperCase()) {
      return key;
    }
    if (normEmail && acc.email && acc.email === normEmail) {
      return key;
    }
    if (normUser && acc.username && acc.username === normUser) {
      return key;
    }
  }

  return null;
}

function getOrCreateAccount(state, { accountId, username, email, displayName = null, photoUrl = null, authProvider = 'local', googleSub = null }) {
  const existingKey = findAccountKey(state, { accountId, username, email, googleSub });
  const normId = normalizeAccountId(accountId);
  const normUser = normalizeUsername(username);
  const normEmail = normalizeEmail(email);

  if (existingKey) {
    const existing = state.accounts[existingKey];
    if (normUser && !existing.username) existing.username = normUser;
    if (normEmail && !existing.email) existing.email = normEmail;
    if (googleSub && !existing.googleSub) existing.googleSub = googleSub;
    if (displayName && !existing.displayName) existing.displayName = displayName;
    if (photoUrl && !existing.photoUrl) existing.photoUrl = photoUrl;
    if (isOwnerIdentity({ accountId: existing.accountId, email: existing.email })) {
      existing.vipOwner = true;
      existing.unlimitedDiamonds = true;
      existing.featuresUnlocked = true;
      existing.adultModePurchased = true;
      existing.balance = Math.max(existing.balance, OWNER_VIP_DIAMONDS);
      state.balances[existingKey] = existing.balance;
    }
    existing.updatedAt = new Date().toISOString();
    return { key: existingKey, account: existing };
  }

  const derivedId =
    normId ||
    deriveVelvetAccountId(
      googleSub
        ? `google:${googleSub}:${normEmail || ''}`
        : normEmail
          ? `email:${normEmail}`
          : `user:${normUser}`,
      normEmail
    );
  const canonicalKey = derivedId;
  assertSafeKey(canonicalKey, 'accountKey');

  const owner = isOwnerIdentity({ accountId: derivedId, email: normEmail });
  const now = new Date().toISOString();
  const created = {
    accountId: derivedId,
    username: normUser,
    email: normEmail,
    displayName: displayName ? String(displayName).trim().slice(0, 64) : null,
    photoUrl: photoUrl ? String(photoUrl).trim().slice(0, 512) : null,
    authProvider,
    googleSub,
    passwordHash: null,
    balance: owner ? OWNER_VIP_DIAMONDS : 0,
    vipOwner: owner,
    unlimitedDiamonds: owner,
    featuresUnlocked: owner,
    adultModePurchased: owner,
    adultModeExpiresAtMillis: 0,
    ownedItems: [],
    redeemedCodes: [],
    history: [],
    dailyMissions: normalizeDailyMissions(null),
    createdAt: now,
    updatedAt: now
  };
  state.accounts[canonicalKey] = created;
  state.balances[canonicalKey] = created.balance;
  return { key: canonicalKey, account: created };
}

/**
 * Atomic, mutex-serialized JSON file store for VelvetChat accounts, Diamond balance,
 * top-up/redeem/spend history, owned items, gift codes, and Trakteer idempotency.
 */
export class FileDiamondStore {
  constructor({ baseDir, fileName = 'trakteer-ledger.json' }) {
    if (!baseDir || typeof baseDir !== 'string') {
      throw new Error('baseDir is required');
    }
    const resolvedBase = path.resolve(baseDir);
    const resolvedTarget = path.resolve(resolvedBase, path.basename(fileName));
    if (resolvedTarget !== resolvedBase && !resolvedTarget.startsWith(resolvedBase + path.sep)) {
      throw new Error('Unsafe ledger path');
    }
    this.baseDir = resolvedBase;
    this.filePath = resolvedTarget;
    this._queue = Promise.resolve();
  }

  _runExclusive(task) {
    const run = this._queue.then(task, task);
    this._queue = run.catch(() => {});
    return run;
  }

  async _readState() {
    try {
      const raw = await fs.readFile(this.filePath, 'utf8');
      return normalizeLoadedState(JSON.parse(raw));
    } catch (err) {
      if (err && err.code === 'ENOENT') {
        return emptyState();
      }
      throw err;
    }
  }

  async _writeState(state) {
    await fs.mkdir(this.baseDir, { recursive: true });
    const serializable = {
      balances: { ...state.balances },
      accounts: { ...state.accounts },
      processedTransactions: { ...state.processedTransactions },
      processedGrants: { ...state.processedGrants },
      giftCodes: { ...state.giftCodes }
    };
    const tmpPath = `${this.filePath}.tmp-${process.pid}-${Date.now()}`;
    await fs.writeFile(tmpPath, JSON.stringify(serializable, null, 2), 'utf8');
    await fs.rename(tmpPath, this.filePath);
  }

  async registerPasswordAccount({ email = null, username = null, password, displayName = null }) {
    const normEmail = normalizeEmail(email);
    const normUser = normalizeUsername(username);
    if (!normEmail && !normUser) {
      return { ok: false, status: 400, code: 'MISSING_IDENTIFIER', error: 'Email or username is required.' };
    }
    if (typeof password !== 'string' || password.length < 6 || password.length > 128) {
      return { ok: false, status: 400, code: 'INVALID_PASSWORD', error: 'Password must be 6-128 characters.' };
    }

    const passwordHash = await hashPassword(password);

    return this._runExclusive(async () => {
      const state = await this._readState();
      if (normEmail && findAccountKey(state, { email: normEmail })) {
        return { ok: false, status: 409, code: 'EMAIL_ALREADY_EXISTS', error: 'Email is already registered.' };
      }
      if (normUser && findAccountKey(state, { username: normUser })) {
        return { ok: false, status: 409, code: 'USERNAME_ALREADY_EXISTS', error: 'Username is already taken.' };
      }

      const { key, account } = getOrCreateAccount(state, {
        email: normEmail,
        username: normUser,
        displayName: displayName || (normUser || normEmail?.split('@')[0] || 'Pengguna Velvet'),
        authProvider: 'password'
      });
      account.passwordHash = passwordHash;
      account.authProvider = 'password';
      account.updatedAt = new Date().toISOString();

      await this._writeState(state);
      return { ok: true, key, account: sanitizeAccount(account) };
    });
  }

  async authenticatePasswordAccount({ identifier, password }) {
    if (typeof identifier !== 'string' || !identifier.trim() || typeof password !== 'string' || !password) {
      return { ok: false, status: 400, code: 'MISSING_CREDENTIALS', error: 'Identifier and password are required.' };
    }
    const trimmed = identifier.trim();
    const lookup = {
      accountId: /^vc-/i.test(trimmed) ? trimmed : null,
      email: trimmed.includes('@') ? trimmed : null,
      username: !trimmed.includes('@') && !/^vc-/i.test(trimmed) ? trimmed : null
    };

    return this._runExclusive(async () => {
      const state = await this._readState();
      const key = findAccountKey(state, lookup);
      if (!key) {
        return { ok: false, status: 401, code: 'INVALID_CREDENTIALS', error: 'Invalid account or password.' };
      }
      const account = state.accounts[key];
      if (!account.passwordHash) {
        return {
          ok: false,
          status: 401,
          code: 'PASSWORD_NOT_SET',
          error: 'This account uses Google Sign-In.'
        };
      }
      const matched = await verifyPassword(password, account.passwordHash);
      if (!matched) {
        return { ok: false, status: 401, code: 'INVALID_CREDENTIALS', error: 'Invalid account or password.' };
      }
      return { ok: true, key, account: sanitizeAccount(account) };
    });
  }

  async upsertGoogleAccount({ sub, email, displayName = null, photoUrl = null }) {
    const normEmail = normalizeEmail(email);
    if (!normEmail || !sub) {
      throw new Error('Google sub and email are required');
    }

    return this._runExclusive(async () => {
      const state = await this._readState();
      const { key, account } = getOrCreateAccount(state, {
        email: normEmail,
        displayName,
        photoUrl,
        authProvider: 'google',
        googleSub: sub
      });
      account.authProvider = 'google';
      account.googleSub = sub;
      if (displayName) account.displayName = displayName;
      if (photoUrl) account.photoUrl = photoUrl;
      if (isOwnerIdentity({ accountId: account.accountId, email: account.email })) {
        account.vipOwner = true;
        account.unlimitedDiamonds = true;
        account.featuresUnlocked = true;
        account.adultModePurchased = true;
        account.balance = Math.max(account.balance, OWNER_VIP_DIAMONDS);
        state.balances[key] = account.balance;
      }
      account.updatedAt = new Date().toISOString();

      await this._writeState(state);
      return { key, account: sanitizeAccount(account) };
    });
  }

  async getAccountByKey(accountKey) {
    assertSafeKey(accountKey, 'accountKey');
    return this._runExclusive(async () => {
      const state = await this._readState();
      const acc = state.accounts[accountKey];
      return acc ? sanitizeAccount(acc) : null;
    });
  }

  async creditTransactionOnce({
    transactionId,
    accountId = null,
    username = null,
    email = null,
    cendolUnits,
    diamondsAdded,
    supporterName = '',
    price = null,
    createdAt = null
  }) {
    assertSafeKey(transactionId, 'transactionId');
    if (!accountId && !username && !email) {
      throw new Error('Target account identifier is required');
    }
    if (!Number.isInteger(diamondsAdded) || diamondsAdded <= 0) {
      throw new Error('diamondsAdded must be a positive integer');
    }

    return this._runExclusive(async () => {
      const state = await this._readState();

      if (Object.prototype.hasOwnProperty.call(state.processedTransactions, transactionId)) {
        const existingRecord = state.processedTransactions[transactionId];
        const existingKey = findAccountKey(state, { accountId: existingRecord.accountId }) || existingRecord.accountId;
        const currentBalance = Object.prototype.hasOwnProperty.call(state.balances, existingKey)
          ? state.balances[existingKey]
          : 0;
        return {
          duplicate: true,
          record: existingRecord,
          newBalance: currentBalance
        };
      }

      const { key, account } = getOrCreateAccount(state, { accountId, username, email });
      const rawNext = account.balance + diamondsAdded;
      account.balance = account.vipOwner ? Math.max(rawNext, OWNER_VIP_DIAMONDS) : rawNext;
      account.updatedAt = new Date().toISOString();
      state.balances[key] = account.balance;

      appendHistory(account, {
        type: 'topup_trakteer',
        title: `Top-Up Trakteer (${cendolUnits} Cendol)`,
        amount: diamondsAdded,
        balanceAfter: account.balance,
        reference: transactionId
      });

      const record = {
        transactionId,
        accountId: account.accountId,
        accountKey: key,
        cendolUnits,
        diamondsAdded,
        supporterName,
        price,
        createdAt,
        processedAt: account.updatedAt
      };
      state.processedTransactions[transactionId] = record;

      await this._writeState(state);

      return {
        duplicate: false,
        record,
        newBalance: account.balance
      };
    });
  }

  async grantDiamonds({
    accountId = null,
    username = null,
    email = null,
    amount,
    reason = 'admin_grant',
    requestId = null
  }) {
    if (!accountId && !username && !email) {
      throw new Error('Target identifier (accountId, username, or email) is required');
    }
    if (!Number.isInteger(amount) || amount <= 0) {
      throw new Error('amount must be a positive integer');
    }
    if (requestId) {
      assertSafeKey(requestId, 'requestId');
    }

    return this._runExclusive(async () => {
      const state = await this._readState();

      if (requestId && Object.prototype.hasOwnProperty.call(state.processedGrants, requestId)) {
        const prev = state.processedGrants[requestId];
        const acc = state.accounts[prev.accountKey];
        return {
          duplicate: true,
          account: acc ? sanitizeAccount(acc) : null,
          diamondsAdded: 0,
          balance: acc ? acc.balance : prev.balanceAfter
        };
      }

      const { key, account } = getOrCreateAccount(state, { accountId, username, email });
      const rawNext = account.balance + amount;
      account.balance = account.vipOwner ? Math.max(rawNext, OWNER_VIP_DIAMONDS) : rawNext;
      account.updatedAt = new Date().toISOString();
      state.balances[key] = account.balance;

      appendHistory(account, {
        type: 'admin_grant',
        title: `Kiriman Diamond (${reason})`,
        amount,
        balanceAfter: account.balance,
        reference: requestId || reason
      });

      if (requestId) {
        state.processedGrants[requestId] = {
          requestId,
          accountKey: key,
          accountId: account.accountId,
          amount,
          reason,
          balanceAfter: account.balance,
          grantedAt: account.updatedAt
        };
      }

      await this._writeState(state);

      return {
        duplicate: false,
        account: sanitizeAccount(account),
        diamondsAdded: amount,
        balance: account.balance
      };
    });
  }

  async redeemCodeForAccount({ accountKey, rawCode }) {
    assertSafeKey(accountKey, 'accountKey');
    const code = typeof rawCode === 'string' ? rawCode.trim().toUpperCase() : '';
    if (!code) {
      return { ok: false, status: 400, code: 'EMPTY_CODE', error: 'Masukkan kode redeem terlebih dahulu.' };
    }

    return this._runExclusive(async () => {
      const state = await this._readState();
      const account = state.accounts[accountKey];
      if (!account) {
        return { ok: false, status: 404, code: 'ACCOUNT_NOT_FOUND', error: 'Account not found.' };
      }

      const now = Date.now();
      const gift = state.giftCodes[code];
      if (gift) {
        const claimedBy = Array.isArray(gift.claimedByAccountIds) ? gift.claimedByAccountIds : [];
        if (claimedBy.includes(account.accountId)) {
          return { ok: false, status: 409, code: 'GIFT_ALREADY_CLAIMED_BY_USER', error: `Kamu sudah pernah mengklaim kode gift "${code}" ini.` };
        }
        const quota = typeof gift.quota === 'number' && gift.quota > 0 ? gift.quota : 1;
        if (claimedBy.length >= quota || gift.isRedeemed) {
          return { ok: false, status: 409, code: 'GIFT_QUOTA_EXHAUSTED', error: `Kode gift "${code}" sudah habis kuota klaimnya.` };
        }
        if (now > gift.expiresAt) {
          return { ok: false, status: 410, code: 'GIFT_EXPIRED', error: `Kode gift "${code}" sudah kedaluwarsa.` };
        }

        claimedBy.push(account.accountId);
        gift.claimedByAccountIds = claimedBy;
        gift.isRedeemed = claimedBy.length >= quota;
        if (!gift.redeemedByAccountId) {
          gift.redeemedByAccountId = account.accountId;
        }
        gift.redeemedAt = now;

        const nextBal = account.balance + gift.amount;
        account.balance = account.vipOwner ? Math.max(nextBal, OWNER_VIP_DIAMONDS) : nextBal;
        account.updatedAt = new Date().toISOString();
        state.balances[accountKey] = account.balance;

        appendHistory(account, {
          type: 'gift_redeem',
          title: `Redeem Gift ${code} (${gift.amount} 💎)`,
          amount: gift.amount,
          balanceAfter: account.balance,
          reference: code,
          timestamp: now
        });

        await this._writeState(state);
        return { ok: true, code, reward: gift.amount, account: sanitizeAccount(account) };
      } else if (code.startsWith('GIFT-')) {
        return { ok: false, status: 404, code: 'GIFT_NOT_FOUND', error: `Kode gift "${code}" tidak ditemukan.` };
      }

      const entry = Object.prototype.hasOwnProperty.call(PERIOD_REDEEM_CODES, code)
        ? PERIOD_REDEEM_CODES[code]
        : null;
      if (!entry) {
        return { ok: false, status: 404, code: 'CODE_NOT_FOUND', error: `Kode redeem "${code}" tidak valid.` };
      }
      if (entry.periodId !== ACTIVE_REDEEM_PERIOD || now > entry.expiresAtMillis) {
        return {
          ok: false,
          status: 410,
          code: 'CODE_EXPIRED',
          error: `Kode redeem "${code}" (periode ${entry.periodId}) sudah kedaluwarsa.`
        };
      }
      if ((account.redeemedCodes || []).includes(code)) {
        return { ok: false, status: 409, code: 'CODE_ALREADY_USED', error: `Kode "${code}" sudah pernah dipakai.` };
      }

      account.redeemedCodes = [...(account.redeemedCodes || []), code];
      const nextBal = account.balance + entry.reward;
      account.balance = account.vipOwner ? Math.max(nextBal, OWNER_VIP_DIAMONDS) : nextBal;
      account.updatedAt = new Date().toISOString();
      state.balances[accountKey] = account.balance;

      appendHistory(account, {
        type: 'redeem_code',
        title: `Redeem Kode ${code}`,
        amount: entry.reward,
        balanceAfter: account.balance,
        reference: code,
        timestamp: now
      });

      await this._writeState(state);
      return { ok: true, code, reward: entry.reward, account: sanitizeAccount(account) };
    });
  }

  async createGiftForAccount({ accountKey, amount, quota = 1, customCode = null }) {
    assertSafeKey(accountKey, 'accountKey');
    const parsedAmount = Math.trunc(Number(amount));
    const parsedQuota = Math.trunc(Number(quota));
    if (!Number.isInteger(parsedAmount) || parsedAmount <= 0) {
      return { ok: false, status: 400, code: 'INVALID_GIFT_AMOUNT', error: 'Nominal gift harus berupa angka Diamond positif.' };
    }
    if (!Number.isInteger(parsedQuota) || parsedQuota <= 0 || parsedQuota > 1000) {
      return { ok: false, status: 400, code: 'INVALID_GIFT_QUOTA', error: 'Kuota penerima harus antara 1 sampai 1000 orang.' };
    }

    const totalCost = parsedAmount * parsedQuota;

    return this._runExclusive(async () => {
      const state = await this._readState();
      const account = state.accounts[accountKey];
      if (!account) {
        return { ok: false, status: 404, code: 'ACCOUNT_NOT_FOUND', error: 'Account not found.' };
      }

      const isVip = Boolean(account.vipOwner || account.unlimitedDiamonds);
      if (!isVip && account.balance < totalCost) {
        return {
          ok: false,
          status: 402,
          code: 'INSUFFICIENT_DIAMONDS',
          error: `Saldo Diamond tidak cukup (butuh total ${totalCost} 💎 untuk ${parsedAmount} 💎 × ${parsedQuota} orang, saldo Anda ${account.balance} 💎).`
        };
      }

      let code;
      const cleanCustom = typeof customCode === 'string' ? customCode.trim().toUpperCase() : '';
      if (cleanCustom) {
        if (cleanCustom.length < 3 || cleanCustom.length > 32 || !/^[A-Z0-9_-]+$/.test(cleanCustom)) {
          return {
            ok: false,
            status: 400,
            code: 'INVALID_GIFT_CODE_FORMAT',
            error: 'Kode gift kustom harus 3-32 karakter (huruf, angka, strip, atau garis bawah).'
          };
        }
        if (Object.prototype.hasOwnProperty.call(state.giftCodes, cleanCustom) || Object.prototype.hasOwnProperty.call(PERIOD_REDEEM_CODES, cleanCustom)) {
          return {
            ok: false,
            status: 409,
            code: 'CODE_ALREADY_EXISTS',
            error: `Kode '${cleanCustom}' sudah digunakan. Silakan pilih kode lain.`
          };
        }
        code = cleanCustom;
      } else {
        const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
        do {
          let suffix = '';
          for (let i = 0; i < 5; i += 1) {
            suffix += alphabet[crypto.randomInt(alphabet.length)];
          }
          code = `GIFT-${suffix}`;
        } while (Object.prototype.hasOwnProperty.call(state.giftCodes, code));
      }

      const now = Date.now();
      if (!isVip) {
        account.balance -= totalCost;
      } else {
        account.balance = Math.max(account.balance, OWNER_VIP_DIAMONDS);
      }
      account.updatedAt = new Date().toISOString();
      state.balances[accountKey] = account.balance;

      const gift = {
        code,
        amount: parsedAmount,
        quota: parsedQuota,
        claimedByAccountIds: [],
        createdByAccountId: account.accountId,
        createdAt: now,
        expiresAt: now + GIFT_EXPIRY_MILLIS,
        isRedeemed: false,
        redeemedByAccountId: null,
        redeemedAt: null
      };
      state.giftCodes[code] = gift;

      appendHistory(account, {
        type: 'gift_create',
        title: `Buat Gift ${code} (${parsedAmount} 💎 × ${parsedQuota} orang)`,
        amount: isVip ? 0 : -totalCost,
        balanceAfter: account.balance,
        reference: code,
        timestamp: now
      });

      await this._writeState(state);
      return { ok: true, gift, account: sanitizeAccount(account) };
    });
  }

  async claimMissionForAccount({ accountKey, missionType }) {
    assertSafeKey(accountKey, 'accountKey');
    if (!Object.prototype.hasOwnProperty.call(DAILY_MISSION_REWARDS, missionType)) {
      return { ok: false, status: 400, code: 'INVALID_MISSION_TYPE', error: 'Unknown missionType.' };
    }

    return this._runExclusive(async () => {
      const state = await this._readState();
      const account = state.accounts[accountKey];
      if (!account) {
        return { ok: false, status: 404, code: 'ACCOUNT_NOT_FOUND', error: 'Account not found.' };
      }

      const daily = normalizeDailyMissions(account.dailyMissions);
      const flagKey =
        missionType === 'login' ? 'loginClaimed' : missionType === 'chat15' ? 'chatClaimed' : 'exportClaimed';
      if (daily[flagKey]) {
        return { ok: false, status: 409, code: 'MISSION_ALREADY_CLAIMED', error: 'Misi harian ini sudah diklaim hari ini.' };
      }

      daily[flagKey] = true;
      account.dailyMissions = daily;

      const { reward, title } = DAILY_MISSION_REWARDS[missionType];
      const nextBal = account.balance + reward;
      account.balance = account.vipOwner ? Math.max(nextBal, OWNER_VIP_DIAMONDS) : nextBal;
      account.updatedAt = new Date().toISOString();
      state.balances[accountKey] = account.balance;

      appendHistory(account, {
        type: 'mission',
        title,
        amount: reward,
        balanceAfter: account.balance,
        reference: `${daily.dateKey}:${missionType}`
      });

      await this._writeState(state);
      return { ok: true, reward, account: sanitizeAccount(account) };
    });
  }

  async setVipOwnerStatus({ accountId = null, username = null, email = null, enabled = true }) {
    if (!accountId && !username && !email) {
      throw new Error('Target identifier (accountId, username, or email) is required');
    }

    return this._runExclusive(async () => {
      const state = await this._readState();
      const { key, account } = getOrCreateAccount(state, { accountId, username, email });

      account.vipOwner = Boolean(enabled);
      account.unlimitedDiamonds = Boolean(enabled);
      account.featuresUnlocked = Boolean(enabled);
      if (account.vipOwner) {
        account.adultModePurchased = true;
        account.balance = Math.max(account.balance, OWNER_VIP_DIAMONDS);
      }
      account.updatedAt = new Date().toISOString();
      state.balances[key] = account.balance;

      await this._writeState(state);
      return sanitizeAccount(account);
    });
  }

  async spendDiamonds({ accountId = null, username = null, email = null, amount, itemKey = null, actionLabel = 'Item' }) {
    if (!accountId && !username && !email) {
      throw new Error('Target identifier is required');
    }
    if (!Number.isInteger(amount) || amount < 0) {
      throw new Error('amount must be a non-negative integer');
    }

    return this._runExclusive(async () => {
      const state = await this._readState();
      const { key, account } = getOrCreateAccount(state, { accountId, username, email });
      const now = Date.now();
      const cleanItemKey = typeof itemKey === 'string' && itemKey.trim() ? itemKey.trim().slice(0, 120) : null;
      const isVip = Boolean(account.vipOwner || account.unlimitedDiamonds);

      if (isVip) {
        account.balance = Math.max(account.balance, OWNER_VIP_DIAMONDS);
        if (cleanItemKey && !account.ownedItems.includes(cleanItemKey)) {
          account.ownedItems = [...account.ownedItems, cleanItemKey];
        }
        if (cleanItemKey === 'adult_mode_30d') {
          account.adultModePurchased = true;
        }
        state.balances[key] = account.balance;
        await this._writeState(state);
        return {
          ok: true,
          freeForVip: true,
          costPaid: 0,
          balance: account.balance,
          unlimited: true,
          featuresUnlocked: true,
          account: sanitizeAccount(account)
        };
      }

      if (account.balance < amount) {
        return {
          ok: false,
          freeForVip: false,
          costPaid: 0,
          balance: account.balance,
          unlimited: false,
          featuresUnlocked: account.featuresUnlocked,
          account: sanitizeAccount(account)
        };
      }

      account.balance -= amount;
      if (cleanItemKey && !account.ownedItems.includes(cleanItemKey)) {
        account.ownedItems = [...account.ownedItems, cleanItemKey];
      }
      if (cleanItemKey === 'adult_mode_30d') {
        account.adultModePurchased = true;
        account.adultModeExpiresAtMillis = now + ADULT_MODE_DURATION_MILLIS;
      }
      account.updatedAt = new Date().toISOString();
      state.balances[key] = account.balance;

      if (amount > 0) {
        appendHistory(account, {
          type: 'spend',
          title: String(actionLabel || cleanItemKey || 'Pembelian Item').slice(0, 140),
          amount: -amount,
          balanceAfter: account.balance,
          reference: cleanItemKey,
          timestamp: now
        });
      }

      await this._writeState(state);

      return {
        ok: true,
        freeForVip: false,
        costPaid: amount,
        balance: account.balance,
        unlimited: false,
        featuresUnlocked: account.featuresUnlocked,
        account: sanitizeAccount(account)
      };
    });
  }

  async getAccountStatus({ accountId = null, username = null, email = null }) {
    return this._runExclusive(async () => {
      const state = await this._readState();
      const key = findAccountKey(state, { accountId, username, email });
      if (!key) return null;
      return sanitizeAccount(state.accounts[key]);
    });
  }

  async getAccountBalance(accountId) {
    assertSafeKey(accountId, 'accountId');
    return this._runExclusive(async () => {
      const state = await this._readState();
      const key = findAccountKey(state, { accountId }) || accountId;
      return Object.prototype.hasOwnProperty.call(state.balances, key) ? state.balances[key] : 0;
    });
  }

  async getTransaction(transactionId) {
    assertSafeKey(transactionId, 'transactionId');
    return this._runExclusive(async () => {
      const state = await this._readState();
      return Object.prototype.hasOwnProperty.call(state.processedTransactions, transactionId)
        ? state.processedTransactions[transactionId]
        : null;
    });
  }

  async getCreatorProfile({ accountId, viewerAccountId = null }) {
    assertSafeKey(accountId, 'accountId');
    return this._runExclusive(async () => {
      const state = await this._readState();
      const normId = normalizeAccountId(accountId) || accountId;
      const key = findAccountKey(state, { accountId: normId }) || normId;
      let account = state.accounts[key];
      if (!account && normId.toUpperCase() === OWNER_ACCOUNT_ID) {
        const { account: ownerAcc } = getOrCreateAccount(state, {
          accountId: OWNER_ACCOUNT_ID,
          email: OWNER_EMAIL,
          displayName: 'Rizal Lazira'
        });
        account = ownerAcc;
      }
      if (!account) return null;
      return toPublicCreatorProfile(account, viewerAccountId);
    });
  }

  async searchCreatorProfiles({ query, viewerAccountId = null }) {
    return this._runExclusive(async () => {
      const state = await this._readState();
      const rawQ = typeof query === 'string' ? query.trim().toLowerCase() : '';
      const results = [];

      const ownerKey = findAccountKey(state, { accountId: OWNER_ACCOUNT_ID, email: OWNER_EMAIL });
      if (!ownerKey) {
        getOrCreateAccount(state, {
          accountId: OWNER_ACCOUNT_ID,
          email: OWNER_EMAIL,
          displayName: 'Rizal Lazira'
        });
      }

      for (const acc of Object.values(state.accounts)) {
        if (!acc || !acc.accountId) continue;
        const idMatch = acc.accountId.toLowerCase().includes(rawQ);
        const nameMatch = acc.displayName && acc.displayName.toLowerCase().includes(rawQ);
        const userMatch = acc.username && acc.username.toLowerCase().includes(rawQ);
        const devMatch = acc.vipOwner && (rawQ === 'dev' || rawQ === 'owner' || rawQ === 'rizal' || rawQ === 'lazira');
        if (!rawQ || idMatch || nameMatch || userMatch || devMatch) {
          results.push(toPublicCreatorProfile(acc, viewerAccountId));
        }
      }

      results.sort((a, b) => (b.vipOwner ? 1 : 0) - (a.vipOwner ? 1 : 0) || b.subscribersCount - a.subscribersCount);
      return results.slice(0, 20);
    });
  }

  async toggleCreatorSubscription({ subscriberKey, targetAccountId }) {
    assertSafeKey(subscriberKey, 'subscriberKey');
    return this._runExclusive(async () => {
      const state = await this._readState();
      const subscriber = state.accounts[subscriberKey];
      if (!subscriber) {
        return { ok: false, status: 404, code: 'SUBSCRIBER_NOT_FOUND', error: 'Subscriber account not found.' };
      }
      const normTargetId = normalizeAccountId(targetAccountId);
      const targetKey = findAccountKey(state, { accountId: normTargetId }) || normTargetId;
      let target = state.accounts[targetKey];
      if (!target && normTargetId && normTargetId.toUpperCase() === OWNER_ACCOUNT_ID) {
        const { account: ownerAcc } = getOrCreateAccount(state, {
          accountId: OWNER_ACCOUNT_ID,
          email: OWNER_EMAIL,
          displayName: 'Rizal Lazira'
        });
        target = ownerAcc;
      }
      if (!target) {
        return { ok: false, status: 404, code: 'TARGET_NOT_FOUND', error: `Kreator "${targetAccountId}" tidak ditemukan.` };
      }

      if (!Array.isArray(target.subscribers)) target.subscribers = [];
      if (!Array.isArray(subscriber.subscribedTo)) subscriber.subscribedTo = [];

      const idx = target.subscribers.indexOf(subscriber.accountId);
      let isSubscribed = false;
      if (idx >= 0) {
        target.subscribers.splice(idx, 1);
        const sIdx = subscriber.subscribedTo.indexOf(target.accountId);
        if (sIdx >= 0) subscriber.subscribedTo.splice(sIdx, 1);
        isSubscribed = false;
      } else {
        target.subscribers.push(subscriber.accountId);
        if (!subscriber.subscribedTo.includes(target.accountId)) {
          subscriber.subscribedTo.push(target.accountId);
        }
        isSubscribed = true;
      }

      target.updatedAt = new Date().toISOString();
      subscriber.updatedAt = new Date().toISOString();
      await this._writeState(state);

      return {
        ok: true,
        isSubscribed,
        subscribersCount: target.subscribers.length + (target.vipOwner ? 1420 : 18)
      };
    });
  }

  async transferDiamondsToAccount({ senderKey, targetAccountId, amount, message = null }) {
    assertSafeKey(senderKey, 'senderKey');
    return this._runExclusive(async () => {
      const state = await this._readState();
      const sender = state.accounts[senderKey];
      if (!sender) {
        return { ok: false, status: 404, code: 'SENDER_NOT_FOUND', error: 'Akun pengirim tidak ditemukan.' };
      }

      const parsedAmount = Math.trunc(Number(amount));
      if (!Number.isInteger(parsedAmount) || parsedAmount <= 0) {
        return { ok: false, status: 400, code: 'INVALID_AMOUNT', error: 'Jumlah Diamond harus angka positif (minimal 1 Diamond).' };
      }

      const normTargetId = normalizeAccountId(targetAccountId);
      if (!normTargetId) {
        return { ok: false, status: 400, code: 'INVALID_TARGET_ID', error: 'Format ID akun penerima tidak valid (contoh: VC-275918).' };
      }

      if (sender.accountId.toUpperCase() === normTargetId.toUpperCase()) {
        return { ok: false, status: 400, code: 'CANNOT_SEND_TO_SELF', error: 'Tidak dapat mengirim gift Diamond ke akun sendiri.' };
      }

      const targetKey = findAccountKey(state, { accountId: normTargetId }) || normTargetId;
      let target = state.accounts[targetKey];
      if (!target && normTargetId.toUpperCase() === OWNER_ACCOUNT_ID) {
        const { account: ownerAcc } = getOrCreateAccount(state, {
          accountId: OWNER_ACCOUNT_ID,
          email: OWNER_EMAIL,
          displayName: 'Rizal Lazira'
        });
        target = ownerAcc;
      }

      if (!target) {
        return {
          ok: false,
          status: 404,
          code: 'TARGET_ACCOUNT_NOT_FOUND',
          error: `Akun penerima "${normTargetId}" tidak ditemukan. Pastikan ID akun sudah benar.`
        };
      }

      if (!sender.vipOwner && !sender.unlimitedDiamonds && sender.balance < parsedAmount) {
        return {
          ok: false,
          status: 402,
          code: 'INSUFFICIENT_DIAMONDS',
          error: `Saldo Diamond tidak cukup (butuh ${parsedAmount} 💎, saldo saat ini ${sender.balance} 💎).`
        };
      }

      const now = Date.now();
      const nextSenderBal = sender.vipOwner ? Math.max(sender.balance, OWNER_VIP_DIAMONDS) : (sender.balance - parsedAmount);
      sender.balance = nextSenderBal;
      sender.updatedAt = new Date().toISOString();
      state.balances[senderKey] = sender.balance;

      appendHistory(sender, {
        type: 'gift_transfer_sent',
        title: `Kirim Gift ${parsedAmount} 💎 ke ${target.displayName || target.accountId}`,
        amount: -parsedAmount,
        balanceAfter: sender.balance,
        reference: target.accountId,
        timestamp: now
      });

      const nextTargetBal = target.vipOwner ? Math.max(target.balance + parsedAmount, OWNER_VIP_DIAMONDS) : (target.balance + parsedAmount);
      target.balance = nextTargetBal;
      target.updatedAt = new Date().toISOString();
      state.balances[targetKey || target.accountId] = target.balance;

      appendHistory(target, {
        type: 'gift_transfer_received',
        title: `Menerima Gift ${parsedAmount} 💎 dari ${sender.displayName || sender.accountId}`,
        amount: parsedAmount,
        balanceAfter: target.balance,
        reference: sender.accountId,
        timestamp: now
      });

      await this._writeState(state);

      return {
        ok: true,
        amount: parsedAmount,
        senderBalance: sender.balance,
        recipient: {
          accountId: target.accountId,
          displayName: target.displayName || target.username || target.accountId
        },
        sender: sanitizeAccount(sender)
      };
    });
  }
}

export function toPublicCreatorProfile(acc, viewerAccountId = null) {
  if (!acc) return null;
  const subscribers = Array.isArray(acc.subscribers) ? acc.subscribers : [];
  const isSubscribed = viewerAccountId
    ? subscribers.some((s) => typeof s === 'string' && s.toUpperCase() === viewerAccountId.toUpperCase())
    : false;

  const characters = Array.isArray(acc.characters) && acc.characters.length > 0
    ? acc.characters
    : (acc.vipOwner ? [
        {
          id: 'char_alya_1',
          name: 'Alya Putri',
          tagline: 'Teman masa kecil yang manis, perhatian, dan manja.',
          viewsCount: 4820,
          playsCount: 2150,
          isPublic: true
        },
        {
          id: 'char_velvet_core',
          name: 'Velvet Assistant',
          tagline: 'Asisten kreatif untuk eksplorasi cerita dan skenario roleplay.',
          viewsCount: 12400,
          playsCount: 6890,
          isPublic: true
        }
      ] : [
        {
          id: `char_${acc.accountId}_1`,
          name: `Persona ${acc.displayName || acc.accountId}`,
          tagline: 'Karakter roleplay unik karya kreator VelvetChat.',
          viewsCount: 350,
          playsCount: 120,
          isPublic: true
        }
      ]);

  return {
    accountId: acc.accountId,
    displayName: acc.displayName || acc.username || (acc.vipOwner ? 'Rizal Lazira' : `Kreator ${acc.accountId}`),
    username: acc.username,
    bio: acc.bio || (acc.vipOwner
      ? 'Developer & Lead Creator VelvetChat. Mari berkreasi membuat karakter roleplay AI tanpa batas!'
      : 'Kreator karakter di VelvetChat. Jelajahi karakter dan cerita kami!'),
    photoUrl: acc.photoUrl,
    vipOwner: Boolean(acc.vipOwner),
    subscribersCount: subscribers.length + (acc.vipOwner ? 1420 : 18),
    isSubscribed,
    charactersCount: characters.length,
    characters,
    moments: [
      {
        id: `moment_${acc.accountId}_1`,
        title: 'Koleksi kartu eksklusif & skenario cerita terbaru telah diperbarui!',
        timeAgo: '1 hari lalu',
        likesCount: acc.vipOwner ? 520 : 24
      }
    ],
    groups: [
      {
        id: `group_${acc.accountId}_1`,
        title: 'Ruang Cerita & Diskusi Karakter',
        topic: 'Obrolan roleplay interaktif bersama komunitas.',
        membersCount: acc.vipOwner ? 880 : 35
      }
    ]
  };
}
