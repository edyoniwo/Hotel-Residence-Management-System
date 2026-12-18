package com.example.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.SecurityCrypto
import com.example.data.ai.AiStreamChunk
import com.example.data.ai.GeminiHospitalityService
import com.example.data.local.SyncOutboxEntity
import com.example.data.model.BookingRecord
import com.example.data.model.PaymentTransaction
import com.example.data.model.PropertyUnit
import com.example.data.model.SecurityConfig
import com.example.data.model.StayType
import com.example.data.model.TranslationLog
import com.example.data.payments.GatewayCredentialsStore
import com.example.data.payments.GatewayDescriptor
import com.example.data.payments.GlobalPaymentHub
import com.example.data.repository.AuthAndSecurityRepository
import com.example.data.repository.VanguardRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiPanelState {
    data object Idle : AiPanelState
    data object Loading : AiPanelState
    data class Streaming(val text: String, val mode: String) : AiPanelState
    data class Done(val text: String, val mode: String) : AiPanelState
    data class Error(val message: String) : AiPanelState
}

fun observeDeviceOnlineStatus(context: Context): Flow<Boolean> = callbackFlow {
    val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    fun checkNow(): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
    trySend(checkNow())
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { trySend(true) }
        override fun onLost(network: Network) { trySend(checkNow()) }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            trySend(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
        }
    }
    val req = NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()
    cm.registerNetworkCallback(req, callback)
    awaitClose { cm.unregisterNetworkCallback(callback) }
}

class VanguardViewModel(
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    private val vanguardRepository: VanguardRepository,
    private val authRepository: AuthAndSecurityRepository,
    private val geminiService: GeminiHospitalityService,
    private val paymentHub: GlobalPaymentHub,
    private val credentialsStore: GatewayCredentialsStore,
    networkOnlineFlow: Flow<Boolean>
) : ViewModel() {

    private val _simulatedOffline = MutableStateFlow(false)
    val simulatedOffline: StateFlow<Boolean> = _simulatedOffline.asStateFlow()

    val isSystemOnline: StateFlow<Boolean> = networkOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val isEffectiveOffline: StateFlow<Boolean> = combine(isSystemOnline, _simulatedOffline) { sysOnline, simOff ->
        !sysOnline || simOff
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _darkTheme = MutableStateFlow(true)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _language = MutableStateFlow(AppLanguage.ENGLISH)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Two-Step Auth (TOTP) Gate
    private val _twoFactorSessionUnlocked = MutableStateFlow(false)
    val twoFactorSessionUnlocked: StateFlow<Boolean> = _twoFactorSessionUnlocked.asStateFlow()

    private val _twoFactorGateError = MutableStateFlow<String?>(null)
    val twoFactorGateError: StateFlow<String?> = _twoFactorGateError.asStateFlow()

    val securityConfigState: StateFlow<UiState<SecurityConfig?>> = authRepository.observeSecurityConfig(currentUserId)
        .map<SecurityConfig?, UiState<SecurityConfig?>> { cfg ->
            if (cfg != null) {
                _language.value = AppLanguage.fromCode(cfg.preferredLanguage)
            }
            UiState.Success(cfg)
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Security config stream error", root)
            emit(UiState.Error(root.message ?: "Failed to load security configuration"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val cloudUnitsState: StateFlow<UiState<List<PropertyUnit>>> = vanguardRepository.observeCloudUnits(currentUserId)
        .map<List<PropertyUnit>, UiState<List<PropertyUnit>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Cloud units stream error", root)
            emit(UiState.Error(root.message ?: "Failed to sync units"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val localUnits: StateFlow<List<PropertyUnit>> = vanguardRepository.observeLocalUnits(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val unitsState: StateFlow<UiState<List<PropertyUnit>>> = combine(
        cloudUnitsState,
        localUnits,
        isEffectiveOffline
    ) { cloud, local, offline ->
        when {
            offline && local.isNotEmpty() -> UiState.Success(local)
            cloud is UiState.Success && cloud.data.isNotEmpty() -> cloud
            local.isNotEmpty() -> UiState.Success(local)
            else -> cloud
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val outboxItems: StateFlow<List<SyncOutboxEntity>> = vanguardRepository.observeOutbox(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bookingsState: StateFlow<UiState<List<BookingRecord>>> = vanguardRepository.observeBookings(currentUserId)
        .map<List<BookingRecord>, UiState<List<BookingRecord>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load bookings"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val transactionsState: StateFlow<UiState<List<PaymentTransaction>>> = vanguardRepository.observeTransactions(currentUserId)
        .map<List<PaymentTransaction>, UiState<List<PaymentTransaction>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load transactions"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val translationsState: StateFlow<UiState<List<TranslationLog>>> = vanguardRepository.observeTranslations(currentUserId)
        .map<List<TranslationLog>, UiState<List<TranslationLog>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load translations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val configuredGateways: StateFlow<Set<String>> = credentialsStore.observeConfiguredProviders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val gatewayDescriptors: List<GatewayDescriptor> = paymentHub.listDescriptors()

    // AI Translator & Yield Analyst
    private val _translatorState = MutableStateFlow<AiPanelState>(AiPanelState.Idle)
    val translatorState: StateFlow<AiPanelState> = _translatorState.asStateFlow()

    private val _yieldAdviceState = MutableStateFlow<AiPanelState>(AiPanelState.Idle)
    val yieldAdviceState: StateFlow<AiPanelState> = _yieldAdviceState.asStateFlow()

    // Pending 2FA Enrollment
    private val _pendingTotpSecret = MutableStateFlow<String?>(null)
    val pendingTotpSecret: StateFlow<String?> = _pendingTotpSecret.asStateFlow()

    private val _generatedBackupCodes = MutableStateFlow<List<String>>(emptyList())
    val generatedBackupCodes: StateFlow<List<String>> = _generatedBackupCodes.asStateFlow()

    private var translatorJob: Job? = null
    private var yieldJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.ensureDefaultSecurityConfig(currentUserId)
            vanguardRepository.seedInitialPortfolioIfEmpty(currentUserId)
        }
    }

    fun clearStatusMessage() { _statusMessage.value = null }
    fun toggleTheme() { _darkTheme.value = !_darkTheme.value }
    fun toggleSimulatedOffline() {
        val next = !_simulatedOffline.value
        _simulatedOffline.value = next
        _statusMessage.value = if (next) {
            "Offline Simulation Mode active — changes queue in Room Outbox."
        } else {
            "Back online — tap Sync Queue to reconcile pending mutations."
        }
    }

    fun selectLanguage(lang: AppLanguage) {
        _language.value = lang
        if (!isEffectiveOffline.value) {
            viewModelScope.launch {
                authRepository.updatePreferredLanguage(currentUserId, lang.code)
            }
        }
    }

    fun unlockWithTwoFactorCode(codeInput: String, config: SecurityConfig) {
        _twoFactorGateError.value = null
        val decryptedSecret = SecurityCrypto.decryptAesGcm(config.encryptedSecret)
        if (SecurityCrypto.verifyTotpCode(decryptedSecret, codeInput)) {
            _twoFactorSessionUnlocked.value = true
            return
        }
        viewModelScope.launch {
            val matchedBackup = authRepository.consumeBackupCodeIfMatches(currentUserId, config, codeInput)
            if (matchedBackup) {
                _twoFactorSessionUnlocked.value = true
                _statusMessage.value = "Unlocked with one-time backup recovery code."
            } else {
                _twoFactorGateError.value = "Invalid 6-digit authenticator code or recovery code."
            }
        }
    }

    fun lockSessionForTwoFactor() {
        _twoFactorSessionUnlocked.value = false
        _twoFactorGateError.value = null
    }

    fun beginTwoFactorEnrollment() {
        _pendingTotpSecret.value = SecurityCrypto.generateBase32Secret()
        _generatedBackupCodes.value = emptyList()
    }

    fun confirmTwoFactorEnrollment(verificationCode: String) {
        val secret = _pendingTotpSecret.value ?: return
        if (!SecurityCrypto.verifyTotpCode(secret, verificationCode)) {
            _statusMessage.value = "Code mismatch — check your authenticator clock and retry."
            return
        }
        val backupCodes = SecurityCrypto.generateBackupCodes()
        viewModelScope.launch {
            val res = authRepository.saveTwoFactorActivation(currentUserId, secret, backupCodes)
            if (res.isSuccess) {
                _generatedBackupCodes.value = backupCodes
                _pendingTotpSecret.value = null
                _twoFactorSessionUnlocked.value = true
                _statusMessage.value = "Two-Step Authentication enabled & encrypted via AndroidKeyStore!"
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save 2FA config."
            }
        }
    }

    fun disableTwoFactor() {
        viewModelScope.launch {
            val res = authRepository.disableTwoFactor(currentUserId)
            if (res.isSuccess) {
                _generatedBackupCodes.value = emptyList()
                _statusMessage.value = "Two-Step Authentication disabled."
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to disable 2FA."
            }
        }
    }

    fun cycleHousekeeping(unit: PropertyUnit) {
        viewModelScope.launch {
            val res = vanguardRepository.cycleHousekeeping(currentUserId, unit, isEffectiveOffline.value)
            _statusMessage.value = if (res.isSuccess) {
                if (isEffectiveOffline.value) "Queued housekeeping update offline for Unit ${unit.unitNumber}."
                else "Updated housekeeping for Unit ${unit.unitNumber}."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Update failed."
            }
        }
    }

    fun adjustHvac(unit: PropertyUnit, delta: Int) {
        viewModelScope.launch {
            vanguardRepository.adjustHvacTemp(currentUserId, unit, delta, isEffectiveOffline.value)
        }
    }

    fun checkInGuest(unit: PropertyUnit, guestName: String, guestEmail: String, stayType: StayType) {
        viewModelScope.launch {
            val res = vanguardRepository.checkInGuest(
                currentUserId, unit, guestName, guestEmail, stayType, isEffectiveOffline.value
            )
            _statusMessage.value = res.fold(
                onSuccess = { key ->
                    if (isEffectiveOffline.value) "Offline Check-In saved! BLE Key: $key"
                    else "Checked in $guestName! BLE Key: $key"
                },
                onFailure = { it.localizedMessage ?: "Check-in failed." }
            )
        }
    }

    fun checkOutGuest(unit: PropertyUnit) {
        viewModelScope.launch {
            val res = vanguardRepository.checkOutGuest(currentUserId, unit, isEffectiveOffline.value)
            _statusMessage.value = if (res.isSuccess) {
                "Unit ${unit.unitNumber} checked out — HVAC set to Eco 24°C & Housekeeping alerted."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Check-out failed."
            }
        }
    }

    fun executePayment(
        unit: PropertyUnit,
        providerId: String,
        amount: Double,
        currency: String,
        customerEmail: String,
        customerPhone: String,
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = vanguardRepository.processPayment(
                currentUserId, unit, providerId, amount, currency, customerEmail, customerPhone, isEffectiveOffline.value
            )
            res.fold(
                onSuccess = { r ->
                    val summary = "[${r.providerId}] ${r.externalReference} • ${r.status}\n${r.instructions}"
                    onResult(summary)
                    _statusMessage.value = "Payment ${r.status}: ${r.externalReference}"
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Payment dispatch failed."
                    onResult("Error: $msg")
                    _statusMessage.value = msg
                }
            )
        }
    }

    fun saveGatewayKeys(providerId: String, primaryKey: String, secondaryKey: String) {
        viewModelScope.launch {
            credentialsStore.saveCredentials(providerId, primaryKey, secondaryKey)
            _statusMessage.value = "$providerId credentials encrypted & saved locally."
        }
    }

    fun syncNow() {
        if (isEffectiveOffline.value) {
            _statusMessage.value = "Cannot sync while offline. Disable Offline Mode or reconnect internet."
            return
        }
        viewModelScope.launch {
            val res = vanguardRepository.flushSyncOutbox(currentUserId)
            res.fold(
                onSuccess = { (synced, conflicts) ->
                    _statusMessage.value = "Synced $synced offline changes. Conflicts flagged: $conflicts"
                },
                onFailure = {
                    _statusMessage.value = it.localizedMessage ?: "Sync failed."
                }
            )
        }
    }

    fun dismissConflict(mutationId: String) {
        viewModelScope.launch { vanguardRepository.dismissConflict(mutationId) }
    }

    fun translateMessage(sourceText: String, targetLang: AppLanguage) {
        translatorJob?.cancel()
        translatorJob = viewModelScope.launch {
            geminiService.translateMessage(sourceText, targetLang, isEffectiveOffline.value)
                .collect { chunk ->
                    when (chunk) {
                        is AiStreamChunk.Loading -> _translatorState.value = AiPanelState.Loading
                        is AiStreamChunk.Partial -> _translatorState.value = AiPanelState.Streaming(chunk.text, chunk.mode)
                        is AiStreamChunk.Complete -> {
                            _translatorState.value = AiPanelState.Done(chunk.text, chunk.mode)
                            vanguardRepository.saveTranslationLog(
                                currentUserId, sourceText, targetLang.code, chunk.text, chunk.mode, isEffectiveOffline.value
                            )
                        }
                        is AiStreamChunk.Error -> _translatorState.value = AiPanelState.Error(chunk.message)
                    }
                }
        }
    }

    fun askAiYieldAnalyst(question: String) {
        val units = (unitsState.value as? UiState.Success)?.data ?: localUnits.value
        yieldJob?.cancel()
        yieldJob = viewModelScope.launch {
            geminiService.generateYieldAndConciergeAdvice(units, question, isEffectiveOffline.value)
                .collect { chunk ->
                    _yieldAdviceState.value = when (chunk) {
                        is AiStreamChunk.Loading -> AiPanelState.Loading
                        is AiStreamChunk.Partial -> AiPanelState.Streaming(chunk.text, chunk.mode)
                        is AiStreamChunk.Complete -> AiPanelState.Done(chunk.text, chunk.mode)
                        is AiStreamChunk.Error -> AiPanelState.Error(chunk.message)
                    }
                }
        }
    }

    private companion object {
        const val TAG = "VanguardVM"
    }
}
