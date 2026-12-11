import fs from 'node:fs/promises';
import path from 'node:path';

export const OWNER_VIP_DIAMONDS = 999999;

const FORBIDDEN_KEYS = new Set(['__proto__', 'constructor', 'prototype']);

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

function emptyState() {
  return {
    balances: Object.create(null),
    accounts: Object.create(null),
    processedTransactions: Object.create(null),
    processedGrants: Object.create(null)
  };
}

function normalizeAccountRecord(key, raw) {
  const rec = raw && typeof raw === 'object' ? raw : {};
  const vipOwner = Boolean(rec.vipOwner);
  const storedBalance =
    typeof rec.balance === 'number' && Number.isFinite(rec.balance) && rec.balance >= 0
      ? Math.floor(rec.balance)
      : 0;
  return {
    accountId: normalizeAccountId(rec.accountId) || key,
    username: normalizeUsername(rec.username),
    email: normalizeEmail(rec.email),
    balance: vipOwner ? Math.max(storedBalance, OWNER_VIP_DIAMONDS) : storedBalance,
    vipOwner,
    unlimitedDiamonds: vipOwner || Boolean(rec.unlimitedDiamonds),
    featuresUnlocked: vipOwner || Boolean(rec.featuresUnlocked),
    createdAt: typeof rec.createdAt === 'string' ? rec.createdAt : new Date().toISOString(),
    updatedAt: typeof rec.updatedAt === 'string' ? rec.updatedAt : new Date().toISOString()
  };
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
    // Backfill accounts from legacy balances map if needed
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
  }
  return state;
}

function findAccountKey(state, { accountId, username, email }) {
  const normId = normalizeAccountId(accountId);
  const normUser = normalizeUsername(username);
  const normEmail = normalizeEmail(email);

  if (normId && Object.prototype.hasOwnProperty.call(state.accounts, normId)) {
    return normId;
  }

  for (const [key, acc] of Object.entries(state.accounts)) {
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

function getOrCreateAccount(state, { accountId, username, email }) {
  const existingKey = findAccountKey(state, { accountId, username, email });
  const normId = normalizeAccountId(accountId);
  const normUser = normalizeUsername(username);
  const normEmail = normalizeEmail(email);

  if (existingKey) {
    const existing = state.accounts[existingKey];
    if (normUser && !existing.username) existing.username = normUser;
    if (normEmail && !existing.email) existing.email = normEmail;
    existing.updatedAt = new Date().toISOString();
    return { key: existingKey, account: existing };
  }

  const canonicalKey = normId || (normEmail ? `email:${normEmail}` : `user:${normUser}`);
  assertSafeKey(canonicalKey, 'accountKey');

  const now = new Date().toISOString();
  const created = {
    accountId: normId || canonicalKey,
    username: normUser,
    email: normEmail,
    balance: 0,
    vipOwner: false,
    unlimitedDiamonds: false,
    featuresUnlocked: false,
    createdAt: now,
    updatedAt: now
  };
  state.accounts[canonicalKey] = created;
  state.balances[canonicalKey] = 0;
  return { key: canonicalKey, account: created };
}

/**
 * Atomic, mutex-serialized JSON file ledger for idempotent Trakteer crediting,
 * hidden admin Diamond grants, and VIP Owner/Developer unlimited state.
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
      processedGrants: { ...state.processedGrants }
    };
    const tmpPath = `${this.filePath}.tmp-${process.pid}-${Date.now()}`;
    await fs.writeFile(tmpPath, JSON.stringify(serializable, null, 2), 'utf8');
    await fs.rename(tmpPath, this.filePath);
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
          account: acc ? { ...acc } : null,
          diamondsAdded: 0,
          balance: acc ? acc.balance : prev.balanceAfter
        };
      }

      const { key, account } = getOrCreateAccount(state, { accountId, username, email });
      const rawNext = account.balance + amount;
      account.balance = account.vipOwner ? Math.max(rawNext, OWNER_VIP_DIAMONDS) : rawNext;
      account.updatedAt = new Date().toISOString();
      state.balances[key] = account.balance;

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
        account: { ...account },
        diamondsAdded: amount,
        balance: account.balance
      };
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
        account.balance = Math.max(account.balance, OWNER_VIP_DIAMONDS);
      }
      account.updatedAt = new Date().toISOString();
      state.balances[key] = account.balance;

      await this._writeState(state);
      return { ...account };
    });
  }

  async spendDiamonds({ accountId = null, username = null, email = null, amount }) {
    if (!accountId && !username && !email) {
      throw new Error('Target identifier is required');
    }
    if (!Number.isInteger(amount) || amount < 0) {
      throw new Error('amount must be a non-negative integer');
    }

    return this._runExclusive(async () => {
      const state = await this._readState();
      const { key, account } = getOrCreateAccount(state, { accountId, username, email });

      if (account.vipOwner || account.unlimitedDiamonds) {
        account.balance = Math.max(account.balance, OWNER_VIP_DIAMONDS);
        state.balances[key] = account.balance;
        await this._writeState(state);
        return {
          ok: true,
          freeForVip: true,
          costPaid: 0,
          balance: account.balance,
          unlimited: true,
          featuresUnlocked: true
        };
      }

      if (account.balance < amount) {
        return {
          ok: false,
          freeForVip: false,
          costPaid: 0,
          balance: account.balance,
          unlimited: false,
          featuresUnlocked: account.featuresUnlocked
        };
      }

      account.balance -= amount;
      account.updatedAt = new Date().toISOString();
      state.balances[key] = account.balance;
      await this._writeState(state);

      return {
        ok: true,
        freeForVip: false,
        costPaid: amount,
        balance: account.balance,
        unlimited: false,
        featuresUnlocked: account.featuresUnlocked
      };
    });
  }

  async getAccountStatus({ accountId = null, username = null, email = null }) {
    return this._runExclusive(async () => {
      const state = await this._readState();
      const key = findAccountKey(state, { accountId, username, email });
      if (!key) return null;
      return { ...state.accounts[key] };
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
}
