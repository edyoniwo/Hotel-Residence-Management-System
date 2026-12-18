package com.example.data.repository

import android.util.Log
import com.example.core.SecurityCrypto
import com.example.data.local.LocalUnitEntity
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.VanguardRoomDatabase
import com.example.data.model.BookingRecord
import com.example.data.model.HousekeepingStatus
import com.example.data.model.OccupancyStatus
import com.example.data.model.PaymentTransaction
import com.example.data.model.PropertyUnit
import com.example.data.model.StayMode
import com.example.data.model.StayType
import com.example.data.model.TranslationLog
import com.example.data.model.UnitCategory
import com.example.data.payments.GlobalPaymentHub
import com.example.data.payments.PaymentIntentRequest
import com.example.data.payments.PaymentIntentResult
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class VanguardRepository(
    private val db: FirebaseFirestore,
    private val localDb: VanguardRoomDatabase,
    private val paymentHub: GlobalPaymentHub,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        return uid
    }

    fun observeCloudUnits(userId: String): Flow<List<PropertyUnit>> {
        val colRef = db.collection("users").document(userId).collection("units")
        return colRef.snapshots()
            .map { snap ->
                snap.toObjects(
                    PropertyUnit::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.unitNumber }
            }
            .onEach { units ->
                if (units.isNotEmpty()) {
                    localDb.unitDao().upsertAll(units.map { it.toLocalEntity() })
                }
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    fun observeLocalUnits(userId: String): Flow<List<PropertyUnit>> =
        localDb.unitDao().observeUnits(userId).map { list -> list.map { it.toDomain() } }

    fun observeOutbox(userId: String): Flow<List<SyncOutboxEntity>> =
        localDb.outboxDao().observePendingAndConflicts(userId)

    fun observeBookings(userId: String): Flow<List<BookingRecord>> {
        val colRef = db.collection("users").document(userId).collection("bookings")
        return colRef.orderBy("createdAt", Query.Direction.DESCENDING).snapshots()
            .map { snap ->
                snap.toObjects(
                    BookingRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    fun observeTransactions(userId: String): Flow<List<PaymentTransaction>> {
        val colRef = db.collection("users").document(userId).collection("transactions")
        return colRef.orderBy("createdAt", Query.Direction.DESCENDING).snapshots()
            .map { snap ->
                snap.toObjects(
                    PaymentTransaction::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    fun observeTranslations(userId: String): Flow<List<TranslationLog>> {
        val colRef = db.collection("users").document(userId).collection("translations")
        return colRef.orderBy("createdAt", Query.Direction.DESCENDING).limit(20).snapshots()
            .map { snap ->
                snap.toObjects(
                    TranslationLog::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    suspend fun seedInitialPortfolioIfEmpty(userId: String): Result<Unit> {
        val path = "users/$userId/units"
        return try {
            val uid = requireUserId(userId)
            val colRef = db.collection("users").document(uid).collection("units")
            val existing = colRef.limit(1).get().await()
            if (existing.isEmpty) {
                val starters = listOf(
                    PropertyUnit(
                        id = "unit_101",
                        userId = uid,
                        unitNumber = "101",
                        category = UnitCategory.STANDARD_ROOM.name,
                        stayMode = StayMode.HOTEL.name,
                        housekeepingStatus = HousekeepingStatus.CLEAN.name,
                        occupancyStatus = OccupancyStatus.VACANT.name,
                        baseRate = 185.0,
                        dynamicAiRate = 215.0,
                        currency = "USD",
                        smartLockId = "BLE-LOCK-101",
                        hvacTempCelsius = 21L,
                        version = 1L
                    ),
                    PropertyUnit(
                        id = "unit_204",
                        userId = uid,
                        unitNumber = "204",
                        category = UnitCategory.SUITE.name,
                        stayMode = StayMode.HOTEL.name,
                        housekeepingStatus = HousekeepingStatus.INSPECTED.name,
                        occupancyStatus = OccupancyStatus.OCCUPIED.name,
                        baseRate = 340.0,
                        dynamicAiRate = 395.0,
                        currency = "USD",
                        smartLockId = "BLE-LOCK-204",
                        hvacTempCelsius = 20L,
                        guestName = "Claire Moreau",
                        guestEmail = "claire.moreau@example.com",
                        digitalKeyToken = SecurityCrypto.issueOfflineDigitalKey("BLE-LOCK-204", "claire.moreau@example.com", "2026-12-20"),
                        stayType = StayType.SHORT_TERM.name,
                        version = 1L
                    ),
                    PropertyUnit(
                        id = "unit_501",
                        userId = uid,
                        unitNumber = "Res-501",
                        category = UnitCategory.STUDIO_APT.name,
                        stayMode = StayMode.RESIDENCE.name,
                        housekeepingStatus = HousekeepingStatus.CLEAN.name,
                        occupancyStatus = OccupancyStatus.VACANT.name,
                        baseRate = 2450.0,
                        dynamicAiRate = 2590.0,
                        currency = "USD",
                        smartLockId = "MATTER-LOCK-501",
                        hvacTempCelsius = 22L,
                        version = 1L
                    ),
                    PropertyUnit(
                        id = "unit_900",
                        userId = uid,
                        unitNumber = "PH-900",
                        category = UnitCategory.PENTHOUSE.name,
                        stayMode = StayMode.RESIDENCE.name,
                        housekeepingStatus = HousekeepingStatus.DIRTY.name,
                        occupancyStatus = OccupancyStatus.VACANT.name,
                        baseRate = 6200.0,
                        dynamicAiRate = 6650.0,
                        currency = "USD",
                        smartLockId = "MATTER-LOCK-900",
                        hvacTempCelsius = 23L,
                        version = 1L
                    )
                )
                starters.forEach { unit ->
                    colRef.document(unit.id).set(unit.toCreateMap()).await()
                }
                localDb.unitDao().upsertAll(starters.map { it.toLocalEntity() })
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cycleHousekeeping(userId: String, unit: PropertyUnit, isOffline: Boolean): Result<Unit> {
        val current = HousekeepingStatus.safeParse(unit.housekeepingStatus)
        val next = HousekeepingStatus.entries[(current.ordinal + 1) % HousekeepingStatus.entries.size]
        val nextVersion = unit.version + 1L
        val updated = unit.copy(housekeepingStatus = next.name, version = nextVersion)
        localDb.unitDao().upsert(updated.toLocalEntity())

        if (isOffline) {
            val payload = JSONObject().apply {
                put("housekeepingStatus", next.name)
                put("version", nextVersion)
            }.toString()
            localDb.outboxDao().enqueue(
                SyncOutboxEntity(
                    mutationId = "mut_${UUID.randomUUID().toString().take(8)}",
                    userId = userId,
                    operationType = "HOUSEKEEPING",
                    targetDocId = unit.id,
                    baseVersion = unit.version,
                    payloadJson = payload,
                    summary = "Unit ${unit.unitNumber} -> ${next.name}"
                )
            )
            return Result.success(Unit)
        }

        val path = "users/$userId/units/${unit.id}"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("units").document(unit.id)
                .update(
                    mapOf(
                        "housekeepingStatus" to next.name,
                        "version" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustHvacTemp(userId: String, unit: PropertyUnit, delta: Int, isOffline: Boolean): Result<Unit> {
        val targetTemp = (unit.hvacTempCelsius + delta).coerceIn(16L, 30L)
        val nextVersion = unit.version + 1L
        val updated = unit.copy(hvacTempCelsius = targetTemp, version = nextVersion)
        localDb.unitDao().upsert(updated.toLocalEntity())

        if (isOffline) {
            val payload = JSONObject().apply {
                put("hvacTempCelsius", targetTemp)
                put("version", nextVersion)
            }.toString()
            localDb.outboxDao().enqueue(
                SyncOutboxEntity(
                    mutationId = "mut_${UUID.randomUUID().toString().take(8)}",
                    userId = userId,
                    operationType = "HVAC",
                    targetDocId = unit.id,
                    baseVersion = unit.version,
                    payloadJson = payload,
                    summary = "Unit ${unit.unitNumber} HVAC -> ${targetTemp}°C"
                )
            )
            return Result.success(Unit)
        }

        val path = "users/$userId/units/${unit.id}"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("units").document(unit.id)
                .update(
                    mapOf(
                        "hvacTempCelsius" to targetTemp,
                        "version" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun checkInGuest(
        userId: String,
        unit: PropertyUnit,
        guestName: String,
        guestEmail: String,
        stayType: StayType,
        isOffline: Boolean
    ): Result<String> {
        val cleanName = guestName.trim().take(120)
        val cleanEmail = guestEmail.trim().take(180)
        require(cleanName.isNotBlank() && cleanEmail.contains("@")) {
            "Enter a valid guest name and email."
        }

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val checkInIso = sdf.format(Date())
        val durationMs = if (stayType == StayType.LONG_LEASE) 30L * 86_400_000L else 3L * 86_400_000L
        val checkOutIso = sdf.format(Date(System.currentTimeMillis() + durationMs))
        val keyToken = SecurityCrypto.issueOfflineDigitalKey(unit.smartLockId, cleanEmail, checkOutIso)
        val nextVersion = unit.version + 1L

        val updatedUnit = unit.copy(
            occupancyStatus = OccupancyStatus.OCCUPIED.name,
            housekeepingStatus = HousekeepingStatus.INSPECTED.name,
            guestName = cleanName,
            guestEmail = cleanEmail,
            digitalKeyToken = keyToken,
            stayType = stayType.name,
            hvacTempCelsius = 21L,
            version = nextVersion
        )
        localDb.unitDao().upsert(updatedUnit.toLocalEntity())

        val bookingId = "bk_${UUID.randomUUID().toString().replace("-", "").take(12)}"

        if (isOffline) {
            val payload = JSONObject().apply {
                put("bookingId", bookingId)
                put("unitNumber", unit.unitNumber)
                put("guestName", cleanName)
                put("guestEmail", cleanEmail)
                put("stayType", stayType.name)
                put("digitalKeyToken", keyToken)
                put("totalAmount", unit.dynamicAiRate)
                put("currency", unit.currency)
                put("checkInIso", checkInIso)
                put("checkOutIso", checkOutIso)
                put("version", nextVersion)
            }.toString()
            localDb.outboxDao().enqueue(
                SyncOutboxEntity(
                    mutationId = "mut_${UUID.randomUUID().toString().take(8)}",
                    userId = userId,
                    operationType = "CHECK_IN",
                    targetDocId = unit.id,
                    baseVersion = unit.version,
                    payloadJson = payload,
                    summary = "Offline Check-In: $cleanName -> Unit ${unit.unitNumber}"
                )
            )
            return Result.success(keyToken)
        }

        val unitPath = "users/$userId/units/${unit.id}"
        return try {
            val uid = requireUserId(userId)
            val booking = BookingRecord(
                id = bookingId,
                userId = uid,
                unitId = unit.id,
                unitNumber = unit.unitNumber,
                guestName = cleanName,
                guestEmail = cleanEmail,
                stayType = stayType.name,
                status = "CHECKED_IN",
                totalAmount = unit.dynamicAiRate,
                currency = unit.currency,
                digitalKeyToken = keyToken,
                checkInIso = checkInIso,
                checkOutIso = checkOutIso
            )
            db.collection("users").document(uid).collection("bookings").document(bookingId)
                .set(booking.toCreateMap()).await()

            db.collection("users").document(uid).collection("units").document(unit.id)
                .update(
                    mapOf(
                        "occupancyStatus" to OccupancyStatus.OCCUPIED.name,
                        "housekeepingStatus" to HousekeepingStatus.INSPECTED.name,
                        "guestName" to cleanName,
                        "guestEmail" to cleanEmail,
                        "digitalKeyToken" to keyToken,
                        "stayType" to stayType.name,
                        "hvacTempCelsius" to 21L,
                        "version" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(keyToken)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, unitPath)
            Result.failure(e)
        }
    }

    suspend fun checkOutGuest(userId: String, unit: PropertyUnit, isOffline: Boolean): Result<Unit> {
        val nextVersion = unit.version + 1L
        val updatedUnit = unit.copy(
            occupancyStatus = OccupancyStatus.VACANT.name,
            housekeepingStatus = HousekeepingStatus.DIRTY.name,
            guestName = null,
            guestEmail = null,
            digitalKeyToken = null,
            stayType = null,
            hvacTempCelsius = 24L, // Eco-mode on checkout
            version = nextVersion
        )
        localDb.unitDao().upsert(updatedUnit.toLocalEntity())

        if (isOffline) {
            val payload = JSONObject().apply {
                put("version", nextVersion)
            }.toString()
            localDb.outboxDao().enqueue(
                SyncOutboxEntity(
                    mutationId = "mut_${UUID.randomUUID().toString().take(8)}",
                    userId = userId,
                    operationType = "CHECK_OUT",
                    targetDocId = unit.id,
                    baseVersion = unit.version,
                    payloadJson = payload,
                    summary = "Offline Check-Out -> Unit ${unit.unitNumber} (Eco-Mode)"
                )
            )
            return Result.success(Unit)
        }

        val unitPath = "users/$userId/units/${unit.id}"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("units").document(unit.id)
                .update(
                    mapOf(
                        "occupancyStatus" to OccupancyStatus.VACANT.name,
                        "housekeepingStatus" to HousekeepingStatus.DIRTY.name,
                        "guestName" to FieldValue.delete(),
                        "guestEmail" to FieldValue.delete(),
                        "digitalKeyToken" to FieldValue.delete(),
                        "stayType" to FieldValue.delete(),
                        "hvacTempCelsius" to 24L,
                        "version" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, unitPath)
            Result.failure(e)
        }
    }

    suspend fun processPayment(
        userId: String,
        unit: PropertyUnit,
        providerId: String,
        amount: Double,
        currency: String,
        customerEmail: String,
        customerPhone: String,
        isOffline: Boolean
    ): Result<PaymentIntentResult> {
        val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            val result = paymentHub.processPayment(
                providerId = providerId,
                req = PaymentIntentRequest(
                    bookingId = "folio_${unit.unitNumber}",
                    unitNumber = unit.unitNumber,
                    amount = amount,
                    currency = currency,
                    customerEmail = customerEmail.ifBlank { "guest@vanguardstay.com" },
                    customerPhone = customerPhone
                ),
                isOfflineMode = isOffline
            )

            if (isOffline) {
                val payload = JSONObject().apply {
                    put("txId", txId)
                    put("bookingId", "folio_${unit.unitNumber}")
                    put("unitNumber", unit.unitNumber)
                    put("providerId", result.providerId)
                    put("externalReference", result.externalReference)
                    put("amount", amount)
                    put("currency", currency)
                    put("status", result.status)
                    put("instructions", result.instructions.take(280))
                }.toString()
                localDb.outboxDao().enqueue(
                    SyncOutboxEntity(
                        mutationId = "mut_${UUID.randomUUID().toString().take(8)}",
                        userId = userId,
                        operationType = "PAYMENT",
                        targetDocId = txId,
                        baseVersion = 1L,
                        payloadJson = payload,
                        summary = "Offline ${result.providerId}: $currency $amount (Unit ${unit.unitNumber})"
                    )
                )
            } else {
                val uid = requireUserId(userId)
                val tx = PaymentTransaction(
                    id = txId,
                    userId = uid,
                    bookingId = "folio_${unit.unitNumber}",
                    unitNumber = unit.unitNumber,
                    providerId = result.providerId,
                    externalReference = result.externalReference,
                    amount = amount,
                    currency = currency,
                    status = result.status,
                    instructions = result.instructions.take(280)
                )
                db.collection("users").document(uid).collection("transactions").document(txId)
                    .set(tx.toCreateMap()).await()
            }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("VanguardRepo", "Payment execution failed", e)
            Result.failure(e)
        }
    }

    suspend fun saveTranslationLog(
        userId: String,
        sourceText: String,
        targetLang: String,
        translatedText: String,
        mode: String,
        isOffline: Boolean
    ): Result<Unit> {
        if (isOffline) return Result.success(Unit)
        val trId = "tr_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "users/$userId/translations/$trId"
        return try {
            val uid = requireUserId(userId)
            val log = TranslationLog(
                id = trId,
                userId = uid,
                sourceText = sourceText.take(900),
                targetLang = targetLang,
                translatedText = translatedText.take(1800),
                mode = mode
            )
            db.collection("users").document(uid).collection("translations").document(trId)
                .set(log.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun flushSyncOutbox(userId: String): Result<Pair<Int, Int>> {
        return try {
            val uid = requireUserId(userId)
            val pending = localDb.outboxDao().getPendingMutations(uid)
            var syncedCount = 0
            var conflictCount = 0

            for (item in pending) {
                val payload = JSONObject(item.payloadJson)
                when (item.operationType) {
                    "HOUSEKEEPING", "HVAC", "CHECK_IN", "CHECK_OUT" -> {
                        val unitRef = db.collection("users").document(uid)
                            .collection("units").document(item.targetDocId)
                        val snap = unitRef.get().await()
                        val serverUnit = snap.toObject(
                            PropertyUnit::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        if (serverUnit != null && item.baseVersion < serverUnit.version) {
                            if (item.operationType == "CHECK_IN" &&
                                serverUnit.occupancyStatus == OccupancyStatus.OCCUPIED.name
                            ) {
                                localDb.outboxDao().updateStatus(
                                    item.mutationId,
                                    "CONFLICT",
                                    "Double-booking prevented: Unit ${serverUnit.unitNumber} is already occupied by ${serverUnit.guestName ?: "another guest"}."
                                )
                                conflictCount++
                                continue
                            }
                        }

                        val nextVer = (serverUnit?.version ?: item.baseVersion) + 1L
                        when (item.operationType) {
                            "HOUSEKEEPING" -> unitRef.update(
                                mapOf(
                                    "housekeepingStatus" to payload.getString("housekeepingStatus"),
                                    "version" to nextVer,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                            "HVAC" -> unitRef.update(
                                mapOf(
                                    "hvacTempCelsius" to payload.getLong("hvacTempCelsius"),
                                    "version" to nextVer,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                            "CHECK_IN" -> {
                                val bkId = payload.getString("bookingId")
                                val booking = BookingRecord(
                                    id = bkId,
                                    userId = uid,
                                    unitId = item.targetDocId,
                                    unitNumber = payload.getString("unitNumber"),
                                    guestName = payload.getString("guestName"),
                                    guestEmail = payload.getString("guestEmail"),
                                    stayType = payload.getString("stayType"),
                                    status = "CHECKED_IN",
                                    totalAmount = payload.getDouble("totalAmount"),
                                    currency = payload.getString("currency"),
                                    digitalKeyToken = payload.getString("digitalKeyToken"),
                                    checkInIso = payload.getString("checkInIso"),
                                    checkOutIso = payload.getString("checkOutIso")
                                )
                                db.collection("users").document(uid).collection("bookings")
                                    .document(bkId).set(booking.toCreateMap()).await()
                                unitRef.update(
                                    mapOf(
                                        "occupancyStatus" to OccupancyStatus.OCCUPIED.name,
                                        "housekeepingStatus" to HousekeepingStatus.INSPECTED.name,
                                        "guestName" to payload.getString("guestName"),
                                        "guestEmail" to payload.getString("guestEmail"),
                                        "digitalKeyToken" to payload.getString("digitalKeyToken"),
                                        "stayType" to payload.getString("stayType"),
                                        "hvacTempCelsius" to 21L,
                                        "version" to nextVer,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                            "CHECK_OUT" -> unitRef.update(
                                mapOf(
                                    "occupancyStatus" to OccupancyStatus.VACANT.name,
                                    "housekeepingStatus" to HousekeepingStatus.DIRTY.name,
                                    "guestName" to FieldValue.delete(),
                                    "guestEmail" to FieldValue.delete(),
                                    "digitalKeyToken" to FieldValue.delete(),
                                    "stayType" to FieldValue.delete(),
                                    "hvacTempCelsius" to 24L,
                                    "version" to nextVer,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                        localDb.outboxDao().deleteById(item.mutationId)
                        syncedCount++
                    }
                    "PAYMENT" -> {
                        val txId = payload.getString("txId")
                        val tx = PaymentTransaction(
                            id = txId,
                            userId = uid,
                            bookingId = payload.getString("bookingId"),
                            unitNumber = payload.getString("unitNumber"),
                            providerId = payload.getString("providerId"),
                            externalReference = payload.getString("externalReference"),
                            amount = payload.getDouble("amount"),
                            currency = payload.getString("currency"),
                            status = "SETTLED",
                            instructions = payload.getString("instructions")
                        )
                        db.collection("users").document(uid).collection("transactions")
                            .document(txId).set(tx.toCreateMap()).await()
                        localDb.outboxDao().deleteById(item.mutationId)
                        syncedCount++
                    }
                }
            }
            Result.success(syncedCount to conflictCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/sync")
            Result.failure(e)
        }
    }

    suspend fun dismissConflict(mutationId: String) {
        localDb.outboxDao().deleteById(mutationId)
    }

    private fun PropertyUnit.toLocalEntity() = LocalUnitEntity(
        id = id,
        userId = userId,
        unitNumber = unitNumber,
        category = category,
        stayMode = stayMode,
        housekeepingStatus = housekeepingStatus,
        occupancyStatus = occupancyStatus,
        baseRate = baseRate,
        dynamicAiRate = dynamicAiRate,
        currency = currency,
        smartLockId = smartLockId,
        hvacTempCelsius = hvacTempCelsius,
        guestName = guestName,
        guestEmail = guestEmail,
        digitalKeyToken = digitalKeyToken,
        stayType = stayType,
        version = version
    )

    private fun LocalUnitEntity.toDomain() = PropertyUnit(
        id = id,
        userId = userId,
        unitNumber = unitNumber,
        category = category,
        stayMode = stayMode,
        housekeepingStatus = housekeepingStatus,
        occupancyStatus = occupancyStatus,
        baseRate = baseRate,
        dynamicAiRate = dynamicAiRate,
        currency = currency,
        smartLockId = smartLockId,
        hvacTempCelsius = hvacTempCelsius,
        guestName = guestName,
        guestEmail = guestEmail,
        digitalKeyToken = digitalKeyToken,
        stayType = stayType,
        version = version
    )
}
