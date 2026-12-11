import fs from 'node:fs/promises';
import path from 'node:path';

const FORBIDDEN_KEYS = new Set(['__proto__', 'constructor', 'prototype']);

function assertSafeKey(key, label) {
  if (typeof key !== 'string' || key.length === 0 || FORBIDDEN_KEYS.has(key)) {
    throw new Error(`Invalid ${label}`);
  }
}

function emptyState() {
  return {
    balances: Object.create(null),
    processedTransactions: Object.create(null)
  };
}

function normalizeLoadedState(parsed) {
  const state = emptyState();
  if (parsed && typeof parsed === 'object') {
    if (parsed.balances && typeof parsed.balances === 'object') {
      for (const [k, v] of Object.entries(parsed.balances)) {
        if (!FORBIDDEN_KEYS.has(k) && typeof v === 'number' && Number.isFinite(v) && v >= 0) {
          state.balances[k] = v;
        }
      }
    }
    if (parsed.processedTransactions && typeof parsed.processedTransactions === 'object') {
      for (const [k, v] of Object.entries(parsed.processedTransactions)) {
        if (!FORBIDDEN_KEYS.has(k) && v && typeof v === 'object') {
          state.processedTransactions[k] = v;
        }
      }
    }
  }
  return state;
}

/**
 * Atomic, mutex-serialized JSON file ledger for idempotent Diamond crediting.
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
      processedTransactions: { ...state.processedTransactions }
    };
    const tmpPath = `${this.filePath}.tmp-${process.pid}-${Date.now()}`;
    await fs.writeFile(tmpPath, JSON.stringify(serializable, null, 2), 'utf8');
    await fs.rename(tmpPath, this.filePath);
  }

  async creditTransactionOnce({
    transactionId,
    accountId,
    cendolUnits,
    diamondsAdded,
    supporterName = '',
    price = null,
    createdAt = null
  }) {
    assertSafeKey(transactionId, 'transactionId');
    assertSafeKey(accountId, 'accountId');
    if (!Number.isInteger(diamondsAdded) || diamondsAdded <= 0) {
      throw new Error('diamondsAdded must be a positive integer');
    }

    return this._runExclusive(async () => {
      const state = await this._readState();

      if (Object.prototype.hasOwnProperty.call(state.processedTransactions, transactionId)) {
        const existingRecord = state.processedTransactions[transactionId];
        const currentBalance = Object.prototype.hasOwnProperty.call(state.balances, existingRecord.accountId)
          ? state.balances[existingRecord.accountId]
          : 0;
        return {
          duplicate: true,
          record: existingRecord,
          newBalance: currentBalance
        };
      }

      const previousBalance = Object.prototype.hasOwnProperty.call(state.balances, accountId)
        ? state.balances[accountId]
        : 0;
      const newBalance = previousBalance + diamondsAdded;
      state.balances[accountId] = newBalance;

      const record = {
        transactionId,
        accountId,
        cendolUnits,
        diamondsAdded,
        supporterName,
        price,
        createdAt,
        processedAt: new Date().toISOString()
      };
      state.processedTransactions[transactionId] = record;

      await this._writeState(state);

      return {
        duplicate: false,
        record,
        newBalance
      };
    });
  }

  async getAccountBalance(accountId) {
    assertSafeKey(accountId, 'accountId');
    return this._runExclusive(async () => {
      const state = await this._readState();
      return Object.prototype.hasOwnProperty.call(state.balances, accountId)
        ? state.balances[accountId]
        : 0;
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
