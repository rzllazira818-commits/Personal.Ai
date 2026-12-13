package com.example.data.preferences

data class SaldoReconciliationPlan(
    val targetRemoteSaldo: Int,
    val needsRemoteUpsert: Boolean
)

/**
 * Pure conflict-free diamond balance reconciliation helper for `public.saldo_pengguna`.
 *
 * Ensures:
 * 1. Local mission claims, gift codes, and spends (`pendingDelta`) are never wiped out by
 *    a stale/0 cloud balance when syncing.
 * 2. External cloud additions (e.g., Trakteer webhook top-ups) merge cleanly with local
 *    unpushed changes (`remoteVal + pendingDelta`).
 * 3. Missing or 0 remote rows on initial sync never overwrite a non-zero local balance to 0.
 */
object SaldoSyncCalculator {

    fun computeReconciliationPlan(
        accountId: String,
        localBalance: Int,
        pendingDelta: Int,
        lastSyncedSupabaseSaldo: Int,
        lastSyncedAccountId: String?,
        remoteSaldo: Int?,
        isOwnerOrVip: Boolean
    ): SaldoReconciliationPlan {
        val safeLocal = localBalance.coerceAtLeast(0)
        val merged = if (remoteSaldo == null) {
            safeLocal
        } else {
            val safeRemote = remoteSaldo.coerceAtLeast(0)
            val hasBaselineForSameAccount = lastSyncedSupabaseSaldo >= 0 &&
                !lastSyncedAccountId.isNullOrBlank() &&
                lastSyncedAccountId.equals(accountId, ignoreCase = true)

            if (hasBaselineForSameAccount) {
                (safeRemote + pendingDelta).coerceAtLeast(0)
            } else {
                when {
                    safeRemote == 0 && safeLocal > 0 -> safeLocal
                    pendingDelta != 0 -> (safeRemote + pendingDelta).coerceAtLeast(0)
                    else -> maxOf(safeRemote, safeLocal)
                }
            }
        }

        val finalTarget = if (isOwnerOrVip) {
            maxOf(merged, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
        } else {
            merged.coerceAtLeast(0)
        }

        val needsUpsert = remoteSaldo == null || finalTarget != remoteSaldo.coerceAtLeast(0)
        return SaldoReconciliationPlan(
            targetRemoteSaldo = finalTarget,
            needsRemoteUpsert = needsUpsert
        )
    }

    fun computeCommittedLocalSaldo(
        remoteAuthoritativeBalance: Int,
        remainingPendingDelta: Int,
        isOwnerOrVip: Boolean
    ): Int {
        val base = (remoteAuthoritativeBalance.coerceAtLeast(0) + remainingPendingDelta).coerceAtLeast(0)
        return if (isOwnerOrVip) {
            maxOf(base, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
        } else {
            base
        }
    }
}
