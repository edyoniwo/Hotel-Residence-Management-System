package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StayMode {
    HOTEL, RESIDENCE;
    companion object {
        fun safeParse(raw: String?): StayMode = entries.firstOrNull { it.name == raw } ?: HOTEL
    }
}

enum class UnitCategory {
    STANDARD_ROOM, SUITE, STUDIO_APT, PENTHOUSE;
    companion object {
        fun safeParse(raw: String?): UnitCategory = entries.firstOrNull { it.name == raw } ?: STANDARD_ROOM
    }
}

enum class HousekeepingStatus {
    CLEAN, INSPECTED, DIRTY, OUT_OF_ORDER;
    companion object {
        fun safeParse(raw: String?): HousekeepingStatus = entries.firstOrNull { it.name == raw } ?: CLEAN
    }
}

enum class OccupancyStatus {
    VACANT, OCCUPIED, RESERVED;
    companion object {
        fun safeParse(raw: String?): OccupancyStatus = entries.firstOrNull { it.name == raw } ?: VACANT
    }
}

enum class StayType {
    SHORT_TERM, LONG_LEASE;
    companion object {
        fun safeParse(raw: String?): StayType = entries.firstOrNull { it.name == raw } ?: SHORT_TERM
    }
}

@Keep
@IgnoreExtraProperties
data class SecurityConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val twoFactorEnabled: Boolean = false,
    val encryptedSecret: String = "",
    val backupCodeHashes: List<String> = emptyList(),
    val founderName: String = "EDWARD TSEMI ONIWO",
    val preferredLanguage: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "twoFactorEnabled" to twoFactorEnabled,
        "encryptedSecret" to encryptedSecret,
        "backupCodeHashes" to backupCodeHashes,
        "founderName" to founderName,
        "preferredLanguage" to preferredLanguage,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PropertyUnit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitNumber: String = "",
    val category: String = UnitCategory.STANDARD_ROOM.name,
    val stayMode: String = StayMode.HOTEL.name,
    val housekeepingStatus: String = HousekeepingStatus.CLEAN.name,
    val occupancyStatus: String = OccupancyStatus.VACANT.name,
    val baseRate: Double = 185.0,
    val dynamicAiRate: Double = 210.0,
    val currency: String = "USD",
    val smartLockId: String = "",
    val hvacTempCelsius: Long = 21L,
    val guestName: String? = null,
    val guestEmail: String? = null,
    val digitalKeyToken: String? = null,
    val stayType: String? = null,
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "unitNumber" to unitNumber,
        "category" to category,
        "stayMode" to stayMode,
        "housekeepingStatus" to housekeepingStatus,
        "occupancyStatus" to occupancyStatus,
        "baseRate" to baseRate,
        "dynamicAiRate" to dynamicAiRate,
        "currency" to currency,
        "smartLockId" to smartLockId,
        "hvacTempCelsius" to hvacTempCelsius,
        "guestName" to guestName,
        "guestEmail" to guestEmail,
        "digitalKeyToken" to digitalKeyToken,
        "stayType" to stayType,
        "version" to version,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class BookingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitId: String = "",
    val unitNumber: String = "",
    val guestName: String = "",
    val guestEmail: String = "",
    val stayType: String = StayType.SHORT_TERM.name,
    val status: String = "CHECKED_IN",
    val totalAmount: Double = 0.0,
    val currency: String = "USD",
    val digitalKeyToken: String = "",
    val checkInIso: String = "",
    val checkOutIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "unitId" to unitId,
        "unitNumber" to unitNumber,
        "guestName" to guestName,
        "guestEmail" to guestEmail,
        "stayType" to stayType,
        "status" to status,
        "totalAmount" to totalAmount,
        "currency" to currency,
        "digitalKeyToken" to digitalKeyToken,
        "checkInIso" to checkInIso,
        "checkOutIso" to checkOutIso,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PaymentTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingId: String = "",
    val unitNumber: String = "",
    val providerId: String = "CASH_POS_OFFLINE",
    val externalReference: String = "",
    val amount: Double = 0.0,
    val currency: String = "USD",
    val status: String = "PENDING",
    val instructions: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "bookingId" to bookingId,
        "unitNumber" to unitNumber,
        "providerId" to providerId,
        "externalReference" to externalReference,
        "amount" to amount,
        "currency" to currency,
        "status" to status,
        "instructions" to instructions,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class TranslationLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceText: String = "",
    val targetLang: String = "fr",
    val translatedText: String = "",
    val mode: String = "OFFLINE_DICTIONARY",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "sourceText" to sourceText,
        "targetLang" to targetLang,
        "translatedText" to translatedText,
        "mode" to mode,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
