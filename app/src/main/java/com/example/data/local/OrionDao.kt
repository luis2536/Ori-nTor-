package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OrionDao {
    // ---- Nodes ----
    @Query("SELECT * FROM pool_nodes ORDER BY isLocal DESC, hashRateHs DESC, id ASC")
    fun observeNodes(): Flow<List<PoolNodeEntity>>

    @Query("SELECT COUNT(*) FROM pool_nodes")
    fun observeNodeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNode(node: PoolNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNodes(nodes: List<PoolNodeEntity>)

    @Query("UPDATE pool_nodes SET status = :status, powerLimitPercent = :powerLimit, hashRateHs = :hashRateHs, lastSeenMs = :nowMs WHERE id = :id")
    suspend fun updateNodeControl(id: String, status: String, powerLimit: Int, hashRateHs: Int, nowMs: Long)

    @Query("DELETE FROM pool_nodes WHERE id = :id")
    suspend fun deleteNodeById(id: String)

    @Query("SELECT * FROM pool_nodes")
    suspend fun getNodesSnapshot(): List<PoolNodeEntity>

    // ---- Autonomous Agents ----
    @Query("SELECT * FROM agent_rules ORDER BY id ASC")
    fun observeAgentRules(): Flow<List<AgentRuleEntity>>

    @Query("SELECT COUNT(*) FROM agent_rules WHERE enabled = 1")
    fun observeActiveAgentCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgentRules(rules: List<AgentRuleEntity>)

    @Update
    suspend fun updateAgentRule(rule: AgentRuleEntity)

    @Query("SELECT * FROM agent_rules")
    suspend fun getAgentRulesSnapshot(): List<AgentRuleEntity>

    // ---- Agent Events ----
    @Query("SELECT * FROM agent_events ORDER BY timestampMs DESC LIMIT 120")
    fun observeAgentEvents(): Flow<List<AgentEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: AgentEventEntity)

    @Query("DELETE FROM agent_events")
    suspend fun clearEvents()

    // ---- Payout Ledger ----
    @Query("SELECT * FROM payout_ledger ORDER BY createdAtMs DESC")
    fun observePayouts(): Flow<List<PayoutLedgerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayout(payout: PayoutLedgerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayouts(payouts: List<PayoutLedgerEntity>)

    @Query("UPDATE payout_ledger SET status = :status WHERE id = :id")
    suspend fun updatePayoutStatus(id: String, status: String)
}
