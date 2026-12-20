package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class NazrDraft(
    val title: String,
    val intention: String,
    val category: NazrCategory,
    val status: NazrStatus,
    val conditionType: ConditionType,
    val targetCount: Long,
    val completedCount: Long,
    val unitLabel: String,
    val reminderEnabled: Boolean,
    val reminderFrequency: ReminderFrequency,
    val reminderHour: Int,
    val reminderMinute: Int,
    val dueDateMillis: Long,
    val vowDateMillis: Long,
    val notes: String,
)

class NazrRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("برای دسترسی به نذرها باید وارد حساب گوگل شوید.")

    private fun nazrsCollection(uid: String) =
        db.collection("users").document(uid).collection("nazrs")

    fun observeNazrs(userId: String): Flow<List<Nazr>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/nazrs"
        emitAll(
            nazrsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Nazr::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<Nazr> {
                            when (it.statusEnum) {
                                NazrStatus.ACTIVE -> 0
                                NazrStatus.WAITING -> 1
                                NazrStatus.FULFILLED -> 2
                            }
                        }.thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createNazr(draft: NazrDraft): Result<Nazr> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/nazrs"
        return try {
            val uid = requireUserId()
            val clean = sanitizeDraft(draft)
            val docRef = nazrsCollection(uid).document()
            docPath = docRef.path
            val fulfilledMillis = if (clean.status == NazrStatus.FULFILLED) System.currentTimeMillis() else 0L

            val payload = mapOf(
                "userId" to uid,
                "title" to clean.title,
                "intention" to clean.intention,
                "category" to clean.category.name,
                "status" to clean.status.name,
                "conditionType" to clean.conditionType.name,
                "targetCount" to clean.targetCount,
                "completedCount" to clean.completedCount,
                "unitLabel" to clean.unitLabel,
                "reminderEnabled" to clean.reminderEnabled,
                "reminderFrequency" to clean.reminderFrequency.name,
                "reminderHour" to clean.reminderHour.toLong(),
                "reminderMinute" to clean.reminderMinute.toLong(),
                "dueDateMillis" to clean.dueDateMillis,
                "vowDateMillis" to clean.vowDateMillis,
                "fulfilledDateMillis" to fulfilledMillis,
                "notes" to clean.notes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()

            Result.success(
                Nazr(
                    id = docRef.id,
                    userId = uid,
                    title = clean.title,
                    intention = clean.intention,
                    category = clean.category.name,
                    status = clean.status.name,
                    conditionType = clean.conditionType.name,
                    targetCount = clean.targetCount,
                    completedCount = clean.completedCount,
                    unitLabel = clean.unitLabel,
                    reminderEnabled = clean.reminderEnabled,
                    reminderFrequency = clean.reminderFrequency.name,
                    reminderHour = clean.reminderHour.toLong(),
                    reminderMinute = clean.reminderMinute.toLong(),
                    dueDateMillis = clean.dueDateMillis,
                    vowDateMillis = clean.vowDateMillis,
                    fulfilledDateMillis = fulfilledMillis,
                    notes = clean.notes,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNazr(existing: Nazr, draft: NazrDraft): Result<Nazr> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/nazrs/${existing.id}"
        return try {
            val uid = requireUserId()
            require(existing.id.isNotBlank()) { "Nazr ID must not be blank for update" }
            val clean = sanitizeDraft(draft)
            val docRef = nazrsCollection(uid).document(existing.id)
            docPath = docRef.path
            val fulfilledMillis = when {
                clean.status == NazrStatus.FULFILLED && existing.fulfilledDateMillis > 0L -> existing.fulfilledDateMillis
                clean.status == NazrStatus.FULFILLED -> System.currentTimeMillis()
                else -> 0L
            }

            val payload = mapOf(
                "title" to clean.title,
                "intention" to clean.intention,
                "category" to clean.category.name,
                "status" to clean.status.name,
                "conditionType" to clean.conditionType.name,
                "targetCount" to clean.targetCount,
                "completedCount" to clean.completedCount,
                "unitLabel" to clean.unitLabel,
                "reminderEnabled" to clean.reminderEnabled,
                "reminderFrequency" to clean.reminderFrequency.name,
                "reminderHour" to clean.reminderHour.toLong(),
                "reminderMinute" to clean.reminderMinute.toLong(),
                "dueDateMillis" to clean.dueDateMillis,
                "vowDateMillis" to clean.vowDateMillis,
                "fulfilledDateMillis" to fulfilledMillis,
                "notes" to clean.notes,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(payload).await()

            Result.success(
                existing.copy(
                    title = clean.title,
                    intention = clean.intention,
                    category = clean.category.name,
                    status = clean.status.name,
                    conditionType = clean.conditionType.name,
                    targetCount = clean.targetCount,
                    completedCount = clean.completedCount,
                    unitLabel = clean.unitLabel,
                    reminderEnabled = clean.reminderEnabled,
                    reminderFrequency = clean.reminderFrequency.name,
                    reminderHour = clean.reminderHour.toLong(),
                    reminderMinute = clean.reminderMinute.toLong(),
                    dueDateMillis = clean.dueDateMillis,
                    vowDateMillis = clean.vowDateMillis,
                    fulfilledDateMillis = fulfilledMillis,
                    notes = clean.notes,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProgressAndStatus(
        nazr: Nazr,
        newCompletedCount: Long,
        newStatus: NazrStatus,
    ): Result<Nazr> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/nazrs/${nazr.id}"
        return try {
            val uid = requireUserId()
            require(nazr.id.isNotBlank()) { "Nazr ID must not be blank" }
            val safeTarget = nazr.targetCount.coerceAtLeast(1L)
            val safeCompleted = newCompletedCount.coerceIn(0L, safeTarget)
            val fulfilledMillis = if (newStatus == NazrStatus.FULFILLED) {
                if (nazr.fulfilledDateMillis > 0L) nazr.fulfilledDateMillis else System.currentTimeMillis()
            } else {
                0L
            }
            val docRef = nazrsCollection(uid).document(nazr.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completedCount" to safeCompleted,
                    "status" to newStatus.name,
                    "fulfilledDateMillis" to fulfilledMillis,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(
                nazr.copy(
                    completedCount = safeCompleted,
                    status = newStatus.name,
                    fulfilledDateMillis = fulfilledMillis,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateReminder(
        nazr: Nazr,
        enabled: Boolean,
        frequency: ReminderFrequency,
        hour: Int,
        minute: Int,
    ): Result<Nazr> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/nazrs/${nazr.id}"
        return try {
            val uid = requireUserId()
            require(nazr.id.isNotBlank()) { "Nazr ID must not be blank" }
            val safeFrequency = if (enabled && frequency == ReminderFrequency.NONE) {
                ReminderFrequency.DAILY
            } else {
                frequency
            }
            val safeHour = hour.coerceIn(0, 23)
            val safeMinute = minute.coerceIn(0, 59)
            val docRef = nazrsCollection(uid).document(nazr.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "reminderEnabled" to enabled,
                    "reminderFrequency" to safeFrequency.name,
                    "reminderHour" to safeHour.toLong(),
                    "reminderMinute" to safeMinute.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(
                nazr.copy(
                    reminderEnabled = enabled,
                    reminderFrequency = safeFrequency.name,
                    reminderHour = safeHour.toLong(),
                    reminderMinute = safeMinute.toLong(),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNazr(nazrId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/nazrs/$nazrId"
        return try {
            val uid = requireUserId()
            require(nazrId.isNotBlank()) { "Nazr ID must not be blank" }
            val docRef = nazrsCollection(uid).document(nazrId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeDraft(draft: NazrDraft): NazrDraft {
        val cleanTitle = draft.title.trim().take(120)
        require(cleanTitle.isNotEmpty()) { "عنوان نذر نمی‌تواند خالی باشد." }
        val cleanUnit = draft.unitLabel.trim().ifEmpty { "بار" }.take(30)
        val cleanTarget = draft.targetCount.coerceIn(1L, 1_000_000_000L)
        val cleanCompleted = when (draft.status) {
            NazrStatus.FULFILLED -> cleanTarget
            else -> draft.completedCount.coerceIn(0L, cleanTarget)
        }
        val cleanFrequency = if (draft.reminderEnabled && draft.reminderFrequency == ReminderFrequency.NONE) {
            ReminderFrequency.DAILY
        } else {
            draft.reminderFrequency
        }
        return draft.copy(
            title = cleanTitle,
            intention = draft.intention.trim().take(300),
            unitLabel = cleanUnit,
            targetCount = cleanTarget,
            completedCount = cleanCompleted,
            reminderFrequency = cleanFrequency,
            reminderHour = draft.reminderHour.coerceIn(0, 23),
            reminderMinute = draft.reminderMinute.coerceIn(0, 59),
            dueDateMillis = draft.dueDateMillis.coerceAtLeast(0L),
            vowDateMillis = draft.vowDateMillis.coerceAtLeast(0L),
            notes = draft.notes.trim().take(600),
        )
    }
}
