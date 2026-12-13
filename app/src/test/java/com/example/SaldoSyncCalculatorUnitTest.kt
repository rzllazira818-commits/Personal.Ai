package com.example

import com.example.data.preferences.DiamondEconomy
import com.example.data.preferences.SaldoSyncCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaldoSyncCalculatorUnitTest {

    @Test
    fun `merges local mission earn with external trakteer topup`() {
        // Previously synced at 0; user earned +1 (login) and +2 (chat) locally -> local=3, pending=+3
        // Meanwhile Trakteer webhook added +300 in Supabase -> remote=300
        val plan = SaldoSyncCalculator.computeReconciliationPlan(
            accountId = "VC-104829",
            localBalance = 3,
            pendingDelta = 3,
            lastSyncedSupabaseSaldo = 0,
            lastSyncedAccountId = "VC-104829",
            remoteSaldo = 300,
            isOwnerOrVip = false
        )

        assertEquals(303, plan.targetRemoteSaldo)
        assertTrue(plan.needsRemoteUpsert)

        val committed = SaldoSyncCalculator.computeCommittedLocalSaldo(
            remoteAuthoritativeBalance = plan.targetRemoteSaldo,
            remainingPendingDelta = 0,
            isOwnerOrVip = false
        )
        assertEquals(303, committed)
    }

    @Test
    fun `pushes offline diamond spend so sinkronkan does not revert balance`() {
        // Previously synced at 300; user created gift (-50) offline -> local=250, pending=-50
        val plan = SaldoSyncCalculator.computeReconciliationPlan(
            accountId = "VC-104829",
            localBalance = 250,
            pendingDelta = -50,
            lastSyncedSupabaseSaldo = 300,
            lastSyncedAccountId = "VC-104829",
            remoteSaldo = 300,
            isOwnerOrVip = false
        )

        assertEquals(250, plan.targetRemoteSaldo)
        assertTrue(plan.needsRemoteUpsert)
    }

    @Test
    fun `does not overwrite non-zero local balance to zero on initial sync when remote is zero`() {
        val plan = SaldoSyncCalculator.computeReconciliationPlan(
            accountId = "VC-888111",
            localBalance = 25,
            pendingDelta = 0,
            lastSyncedSupabaseSaldo = -1,
            lastSyncedAccountId = null,
            remoteSaldo = 0,
            isOwnerOrVip = false
        )

        assertEquals(25, plan.targetRemoteSaldo)
        assertTrue(plan.needsRemoteUpsert)
    }

    @Test
    fun `pushes local balance when remote row does not exist yet`() {
        val plan = SaldoSyncCalculator.computeReconciliationPlan(
            accountId = "VC-888111",
            localBalance = 14,
            pendingDelta = 14,
            lastSyncedSupabaseSaldo = -1,
            lastSyncedAccountId = null,
            remoteSaldo = null,
            isOwnerOrVip = false
        )

        assertEquals(14, plan.targetRemoteSaldo)
        assertTrue(plan.needsRemoteUpsert)
    }

    @Test
    fun `concurrent local mutation during in-flight sync is preserved`() {
        // While +1 mission sync pushed 301 to Supabase, user claimed another +2 chat mission (pending became +3, appliedDelta=+1)
        val remainingPending = 3 - 1
        val committed = SaldoSyncCalculator.computeCommittedLocalSaldo(
            remoteAuthoritativeBalance = 301,
            remainingPendingDelta = remainingPending,
            isOwnerOrVip = false
        )

        assertEquals(303, committed)
    }

    @Test
    fun `synced remote match needs no redundant upsert`() {
        val plan = SaldoSyncCalculator.computeReconciliationPlan(
            accountId = "VC-104829",
            localBalance = 300,
            pendingDelta = 0,
            lastSyncedSupabaseSaldo = 300,
            lastSyncedAccountId = "VC-104829",
            remoteSaldo = 300,
            isOwnerOrVip = false
        )

        assertEquals(300, plan.targetRemoteSaldo)
        assertFalse(plan.needsRemoteUpsert)
    }

    @Test
    fun `owner account enforces minimum developer diamonds`() {
        val plan = SaldoSyncCalculator.computeReconciliationPlan(
            accountId = "VC-275918",
            localBalance = DiamondEconomy.OWNER_DEVELOPER_DIAMONDS,
            pendingDelta = 0,
            lastSyncedSupabaseSaldo = 0,
            lastSyncedAccountId = "VC-275918",
            remoteSaldo = 0,
            isOwnerOrVip = true
        )

        assertEquals(DiamondEconomy.OWNER_DEVELOPER_DIAMONDS, plan.targetRemoteSaldo)
        assertTrue(plan.needsRemoteUpsert)
    }
}
