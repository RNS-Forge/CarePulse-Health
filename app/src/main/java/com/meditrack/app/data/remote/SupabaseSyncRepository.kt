package com.meditrack.app.data.remote

import android.util.Log
import com.meditrack.app.alarm.AlarmScheduler
import com.meditrack.app.data.local.dao.ChatDao
import com.meditrack.app.data.local.dao.DoseLogDao
import com.meditrack.app.data.local.dao.MedicineDao
import com.meditrack.app.data.local.dao.UserDao
import com.meditrack.app.data.local.entity.AuthAccountEntity
import com.meditrack.app.data.local.entity.ChatMessageEntity
import com.meditrack.app.data.local.entity.ChatSessionEntity
import com.meditrack.app.data.local.entity.DoseLogEntity
import com.meditrack.app.data.local.entity.MedicineEntity
import com.meditrack.app.data.local.entity.UserEntity
import com.meditrack.app.data.preferences.AppPreferences
import com.meditrack.app.domain.model.Frequency
import com.meditrack.app.domain.model.Medicine
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.json.JSONArray
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class SupabaseAccountDto(
    val email: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("password_hash") val passwordHash: String,
    @SerialName("is_verified") val isVerified: Boolean = true,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

@Serializable
private data class SupabaseProfileDto(
    val email: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("date_of_birth") val dateOfBirth: Long? = null,
    @SerialName("updated_at") val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
private data class SupabaseMedicineDto(
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("local_id") val localId: Int,
    val name: String,
    val dosage: String,
    val frequency: String,
    @SerialName("scheduled_times") val scheduledTimes: String,
    @SerialName("start_date") val startDate: Long,
    @SerialName("end_date") val endDate: Long? = null,
    @SerialName("total_stock") val totalStock: Int,
    @SerialName("remaining_stock") val remainingStock: Int,
    @SerialName("refill_threshold") val refillThreshold: Int,
    val notes: String? = null,
    val color: Int,
    @SerialName("is_active") val isActive: Boolean,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("alarm_tone") val alarmTone: String = "carepulse_chime"
)

@Serializable
private data class SupabaseDoseLogDto(
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("local_id") val localId: Int,
    @SerialName("medicine_local_id") val medicineLocalId: Int,
    @SerialName("medicine_name") val medicineName: String,
    @SerialName("scheduled_time") val scheduledTime: Long,
    @SerialName("logged_time") val loggedTime: Long? = null,
    val status: String,
    val notes: String? = null
)

@Serializable
private data class SupabaseChatSessionDto(
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("local_id") val localId: Long,
    val title: String,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long
)

@Serializable
private data class SupabaseChatMessageDto(
    @SerialName("owner_email") val ownerEmail: String,
    @SerialName("local_id") val localId: Long,
    @SerialName("session_local_id") val sessionLocalId: Long,
    val text: String,
    @SerialName("is_user") val isUser: Boolean,
    @SerialName("sources_json") val sourcesJson: String = "[]",
    @SerialName("action_summary") val actionSummary: String? = null,
    @SerialName("created_at") val createdAt: Long
)

@Singleton
class SupabaseSyncRepository @Inject constructor(
    private val medicineDao: MedicineDao,
    private val doseLogDao: DoseLogDao,
    private val userDao: UserDao,
    private val chatDao: ChatDao,
    private val appPreferences: AppPreferences,
    private val alarmScheduler: AlarmScheduler
) {
    companion object {
        private const val TAG = "SupabaseSync"
    }

    val isConfigured: Boolean
        get() = SupabaseClientProvider.client != null

    private suspend fun resolveOwnerEmail(explicitEmail: String? = null): String? {
        val candidate = explicitEmail ?: appPreferences.state.first().loggedInEmail
        return candidate?.trim()?.lowercase()?.ifBlank { null }
    }

    // ── Accounts & Profile ──

    suspend fun fetchAccount(email: String): AuthAccountEntity? = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.client ?: return@withContext null
        val cleanEmail = email.trim().lowercase()
        runCatching {
            val rows = client.from("app_accounts").select {
                filter { eq("email", cleanEmail) }
            }.decodeList<SupabaseAccountDto>()
            rows.firstOrNull()?.let { dto ->
                AuthAccountEntity(
                    email = dto.email,
                    displayName = dto.displayName,
                    passwordHash = dto.passwordHash,
                    isVerified = dto.isVerified,
                    createdAt = dto.createdAt
                )
            }
        }.onFailure { Log.w(TAG, "fetchAccount failed: ${it.message}") }
            .getOrNull()
    }

    suspend fun upsertAccount(account: AuthAccountEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.client ?: return@withContext Result.success(Unit)
        runCatching {
            client.from("app_accounts").upsert(
                SupabaseAccountDto(
                    email = account.email.trim().lowercase(),
                    displayName = account.displayName,
                    passwordHash = account.passwordHash,
                    isVerified = account.isVerified,
                    createdAt = account.createdAt
                )
            )
            Unit
        }.onFailure { Log.w(TAG, "upsertAccount failed: ${it.message}") }
    }

    suspend fun upsertProfile(email: String, displayName: String, dateOfBirth: Long?) =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.client ?: return@withContext
            val cleanEmail = email.trim().lowercase()
            if (cleanEmail.isBlank()) return@withContext
            runCatching {
                client.from("user_profiles").upsert(
                    SupabaseProfileDto(
                        email = cleanEmail,
                        displayName = displayName,
                        dateOfBirth = dateOfBirth,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }.onFailure { Log.w(TAG, "upsertProfile failed: ${it.message}") }
        }

    // ── Medicines & Dose Logs ──

    suspend fun syncMedicine(medicine: MedicineEntity) = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.client ?: return@withContext
        val owner = resolveOwnerEmail(medicine.ownerEmail) ?: return@withContext
        runCatching {
            client.from("medicines").delete {
                filter {
                    eq("owner_email", owner)
                    eq("local_id", medicine.id)
                }
            }
            client.from("medicines").insert(
                SupabaseMedicineDto(
                    ownerEmail = owner,
                    localId = medicine.id,
                    name = medicine.name,
                    dosage = medicine.dosage,
                    frequency = medicine.frequency,
                    scheduledTimes = medicine.scheduledTimes,
                    startDate = medicine.startDate,
                    endDate = medicine.endDate,
                    totalStock = medicine.totalStock,
                    remainingStock = medicine.remainingStock,
                    refillThreshold = medicine.refillThreshold,
                    notes = medicine.notes,
                    color = medicine.color,
                    isActive = medicine.isActive,
                    createdAt = medicine.createdAt,
                    alarmTone = medicine.alarmTone
                )
            )
        }.onFailure { Log.w(TAG, "syncMedicine failed: ${it.message}") }
    }

    suspend fun syncDoseLog(doseLog: DoseLogEntity, ownerEmail: String? = null) =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.client ?: return@withContext
            val owner = resolveOwnerEmail(ownerEmail) ?: return@withContext
            runCatching {
                client.from("dose_logs").delete {
                    filter {
                        eq("owner_email", owner)
                        eq("medicine_local_id", doseLog.medicineId)
                        eq("scheduled_time", doseLog.scheduledTime)
                    }
                }
                client.from("dose_logs").insert(
                    SupabaseDoseLogDto(
                        ownerEmail = owner,
                        localId = doseLog.id,
                        medicineLocalId = doseLog.medicineId,
                        medicineName = doseLog.medicineName,
                        scheduledTime = doseLog.scheduledTime,
                        loggedTime = doseLog.loggedTime,
                        status = doseLog.status,
                        notes = doseLog.notes
                    )
                )
            }.onFailure { Log.w(TAG, "syncDoseLog failed: ${it.message}") }
        }

    // ── AI Chat Sessions & Messages ──

    suspend fun syncChatSession(session: ChatSessionEntity) = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.client ?: return@withContext
        val owner = resolveOwnerEmail(session.ownerEmail) ?: return@withContext
        runCatching {
            client.from("chat_sessions").delete {
                filter {
                    eq("owner_email", owner)
                    eq("local_id", session.id)
                }
            }
            client.from("chat_sessions").insert(
                SupabaseChatSessionDto(
                    ownerEmail = owner,
                    localId = session.id,
                    title = session.title,
                    createdAt = session.createdAt,
                    updatedAt = session.updatedAt
                )
            )
        }.onFailure { Log.w(TAG, "syncChatSession failed: ${it.message}") }
    }

    suspend fun syncChatMessage(message: ChatMessageEntity, ownerEmail: String? = null) =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.client ?: return@withContext
            val owner = resolveOwnerEmail(ownerEmail) ?: return@withContext
            runCatching {
                client.from("chat_messages").delete {
                    filter {
                        eq("owner_email", owner)
                        eq("session_local_id", message.sessionId)
                        eq("local_id", message.id)
                    }
                }
                client.from("chat_messages").insert(
                    SupabaseChatMessageDto(
                        ownerEmail = owner,
                        localId = message.id,
                        sessionLocalId = message.sessionId,
                        text = message.text,
                        isUser = message.isUser,
                        sourcesJson = message.sourcesJson,
                        actionSummary = message.actionSummary,
                        createdAt = message.createdAt
                    )
                )
            }.onFailure { Log.w(TAG, "syncChatMessage failed: ${it.message}") }
        }

    suspend fun deleteChatSessionRemote(sessionId: Long) = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.client ?: return@withContext
        val owner = resolveOwnerEmail() ?: return@withContext
        runCatching {
            client.from("chat_messages").delete {
                filter {
                    eq("owner_email", owner)
                    eq("session_local_id", sessionId)
                }
            }
            client.from("chat_sessions").delete {
                filter {
                    eq("owner_email", owner)
                    eq("local_id", sessionId)
                }
            }
        }.onFailure { Log.w(TAG, "deleteChatSessionRemote failed: ${it.message}") }
    }

    // ── Full User Sync (Pull + Push) ──

    suspend fun pullAllForUser(email: String) = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.client ?: return@withContext
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank()) return@withContext

        runCatching {
            // 1. Profile
            val profiles = client.from("user_profiles").select {
                filter { eq("email", cleanEmail) }
            }.decodeList<SupabaseProfileDto>()
            profiles.firstOrNull()?.let { remoteProfile ->
                val current = userDao.getUserSync() ?: UserEntity()
                userDao.insertUser(
                    current.copy(
                        id = 1,
                        email = cleanEmail,
                        displayName = remoteProfile.displayName.ifBlank { current.displayName },
                        dateOfBirth = remoteProfile.dateOfBirth ?: current.dateOfBirth
                    )
                )
            }

            // 2. Medicines
            val remoteMeds = client.from("medicines").select {
                filter { eq("owner_email", cleanEmail) }
            }.decodeList<SupabaseMedicineDto>()

            val existingLocalMeds = medicineDao.getAllMedicines().first()
            val remoteToLocalMedId = mutableMapOf<Int, Int>()

            remoteMeds.forEach { remote ->
                val matchedLocal = existingLocalMeds.firstOrNull { local ->
                    (local.ownerEmail == null || local.ownerEmail.equals(cleanEmail, ignoreCase = true)) &&
                        (local.id == remote.localId ||
                            (local.name == remote.name && local.createdAt == remote.createdAt))
                }
                if (matchedLocal != null) {
                    remoteToLocalMedId[remote.localId] = matchedLocal.id
                } else {
                    val insertedId = medicineDao.insertMedicine(
                        MedicineEntity(
                            name = remote.name,
                            dosage = remote.dosage,
                            frequency = remote.frequency,
                            scheduledTimes = remote.scheduledTimes,
                            startDate = remote.startDate,
                            endDate = remote.endDate,
                            totalStock = remote.totalStock,
                            remainingStock = remote.remainingStock,
                            refillThreshold = remote.refillThreshold,
                            notes = remote.notes,
                            color = remote.color,
                            isActive = remote.isActive,
                            createdAt = remote.createdAt,
                            ownerEmail = cleanEmail,
                            alarmTone = remote.alarmTone
                        )
                    ).toInt()
                    remoteToLocalMedId[remote.localId] = insertedId

                    if (remote.isActive && remote.remainingStock > 0) {
                        val timesList = parseTimes(remote.scheduledTimes)
                        val freq = runCatching { Frequency.valueOf(remote.frequency) }
                            .getOrDefault(Frequency.CUSTOM)
                        alarmScheduler.scheduleMedicineAlarms(
                            Medicine(
                                id = insertedId,
                                name = remote.name,
                                dosage = remote.dosage,
                                frequency = freq,
                                scheduledTimes = timesList,
                                startDate = remote.startDate,
                                endDate = remote.endDate,
                                totalStock = remote.totalStock,
                                remainingStock = remote.remainingStock,
                                refillThreshold = remote.refillThreshold,
                                notes = remote.notes,
                                color = remote.color,
                                isActive = remote.isActive,
                                createdAt = remote.createdAt,
                                ownerEmail = cleanEmail,
                                alarmTone = remote.alarmTone
                            )
                        )
                    }
                }
            }

            // 3. Dose Logs
            val remoteLogs = client.from("dose_logs").select {
                filter { eq("owner_email", cleanEmail) }
            }.decodeList<SupabaseDoseLogDto>()

            remoteLogs.forEach { remote ->
                val resolvedMedId = remoteToLocalMedId[remote.medicineLocalId] ?: remote.medicineLocalId
                val existing = doseLogDao.getDoseLogByMedicineAndTime(resolvedMedId, remote.scheduledTime)
                if (existing == null) {
                    doseLogDao.insertDoseLog(
                        DoseLogEntity(
                            medicineId = resolvedMedId,
                            medicineName = remote.medicineName,
                            scheduledTime = remote.scheduledTime,
                            loggedTime = remote.loggedTime,
                            status = remote.status,
                            notes = remote.notes
                        )
                    )
                }
            }

            // 4. Chat Sessions & Messages
            val remoteSessions = client.from("chat_sessions").select {
                filter { eq("owner_email", cleanEmail) }
            }.decodeList<SupabaseChatSessionDto>()
            val existingSessions = chatDao.getSessionsForUser(cleanEmail).first()
            val remoteToLocalSessionId = mutableMapOf<Long, Long>()

            remoteSessions.forEach { remote ->
                val match = existingSessions.firstOrNull { local ->
                    local.id == remote.localId ||
                        (local.title == remote.title && local.createdAt == remote.createdAt)
                }
                if (match != null) {
                    remoteToLocalSessionId[remote.localId] = match.id
                } else {
                    val newId = chatDao.insertSession(
                        ChatSessionEntity(
                            title = remote.title,
                            ownerEmail = cleanEmail,
                            createdAt = remote.createdAt,
                            updatedAt = remote.updatedAt
                        )
                    )
                    remoteToLocalSessionId[remote.localId] = newId
                }
            }

            val remoteMessages = client.from("chat_messages").select {
                filter { eq("owner_email", cleanEmail) }
            }.decodeList<SupabaseChatMessageDto>()

            remoteMessages.groupBy { it.sessionLocalId }.forEach { (remoteSessionId, msgs) ->
                val localSessionId = remoteToLocalSessionId[remoteSessionId] ?: return@forEach
                val existingMsgs = chatDao.getMessagesForSessionList(localSessionId)
                msgs.sortedBy { it.createdAt }.forEach { msg ->
                    val exists = existingMsgs.any { it.createdAt == msg.createdAt && it.isUser == msg.isUser }
                    if (!exists) {
                        chatDao.insertMessage(
                            ChatMessageEntity(
                                sessionId = localSessionId,
                                text = msg.text,
                                isUser = msg.isUser,
                                sourcesJson = msg.sourcesJson,
                                actionSummary = msg.actionSummary,
                                createdAt = msg.createdAt
                            )
                        )
                    }
                }
            }
        }.onFailure { Log.w(TAG, "pullAllForUser failed: ${it.message}") }
    }

    suspend fun pushAllForUser(email: String) = withContext(Dispatchers.IO) {
        if (SupabaseClientProvider.client == null) return@withContext
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank()) return@withContext

        runCatching {
            val profile = userDao.getUserSync()
            if (profile != null) {
                upsertProfile(cleanEmail, profile.displayName, profile.dateOfBirth)
            }

            val userMeds = medicineDao.getAllMedicines().first()
                .filter { it.ownerEmail == null || it.ownerEmail.equals(cleanEmail, ignoreCase = true) }
            userMeds.forEach { med -> syncMedicine(med.copy(ownerEmail = cleanEmail)) }

            val userMedIds = userMeds.map { it.id }.toSet()
            val logs = doseLogDao.getAllDoseLogsOnce().filter { it.medicineId in userMedIds }
            logs.forEach { log -> syncDoseLog(log, cleanEmail) }

            val sessions = chatDao.getSessionsForUser(cleanEmail).first()
            sessions.forEach { session ->
                syncChatSession(session.copy(ownerEmail = cleanEmail))
                val msgs = chatDao.getMessagesForSessionList(session.id)
                msgs.forEach { msg -> syncChatMessage(msg, cleanEmail) }
            }
        }.onFailure { Log.w(TAG, "pushAllForUser failed: ${it.message}") }
    }

    private fun parseTimes(rawJson: String): List<String> = runCatching {
        val arr = JSONArray(rawJson)
        (0 until arr.length()).map { arr.getString(it) }
    }.getOrDefault(emptyList())
}
