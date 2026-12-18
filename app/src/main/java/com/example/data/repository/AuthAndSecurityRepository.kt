package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.FounderManifest
import com.example.core.SecurityCrypto
import com.example.data.model.SecurityConfig
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class AuthAndSecurityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun observeSecurityConfig(userId: String): Flow<SecurityConfig?> {
        val docRef = db.collection("users").document(userId)
            .collection("securityConfig").document(TOTP_DOC_ID)
        return docRef.snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        SecurityConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else null
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, docRef.path)
                }
                throw error
            }
    }

    suspend fun ensureDefaultSecurityConfig(userId: String): Result<Unit> {
        val path = "users/$userId/securityConfig/$TOTP_DOC_ID"
        return try {
            val uid = auth.currentUser?.uid ?: error("User must be signed in.")
            check(uid == userId) { "UID mismatch" }
            val docRef = db.document(path)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val initial = SecurityConfig(
                    userId = uid,
                    twoFactorEnabled = false,
                    encryptedSecret = "",
                    backupCodeHashes = emptyList(),
                    founderName = FounderManifest.FOUNDER_AND_ENGINEER,
                    preferredLanguage = "en"
                )
                docRef.set(initial.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTwoFactorActivation(
        userId: String,
        rawSecret: String,
        rawBackupCodes: List<String>
    ): Result<Unit> {
        val path = "users/$userId/securityConfig/$TOTP_DOC_ID"
        return try {
            val uid = auth.currentUser?.uid ?: error("User must be signed in.")
            check(uid == userId)
            val encrypted = SecurityCrypto.encryptAesGcm(rawSecret)
            val hashes = rawBackupCodes.take(8).map { SecurityCrypto.sha256Hex(it) }
            val docRef = db.document(path)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val config = SecurityConfig(
                    userId = uid,
                    twoFactorEnabled = true,
                    encryptedSecret = encrypted,
                    backupCodeHashes = hashes,
                    founderName = FounderManifest.FOUNDER_AND_ENGINEER,
                    preferredLanguage = "en"
                )
                docRef.set(config.toCreateMap()).await()
            } else {
                docRef.update(
                    mapOf(
                        "twoFactorEnabled" to true,
                        "encryptedSecret" to encrypted,
                        "backupCodeHashes" to hashes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun disableTwoFactor(userId: String): Result<Unit> {
        val path = "users/$userId/securityConfig/$TOTP_DOC_ID"
        return try {
            val uid = auth.currentUser?.uid ?: error("User must be signed in.")
            check(uid == userId)
            db.document(path).update(
                mapOf(
                    "twoFactorEnabled" to false,
                    "encryptedSecret" to "",
                    "backupCodeHashes" to emptyList<String>(),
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

    suspend fun updatePreferredLanguage(userId: String, langCode: String): Result<Unit> {
        val path = "users/$userId/securityConfig/$TOTP_DOC_ID"
        return try {
            val uid = auth.currentUser?.uid ?: error("User must be signed in.")
            check(uid == userId)
            val docRef = db.document(path)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "preferredLanguage" to langCode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun consumeBackupCodeIfMatches(
        userId: String,
        config: SecurityConfig,
        candidateCode: String
    ): Boolean {
        val candidateHash = SecurityCrypto.sha256Hex(candidateCode)
        if (candidateHash !in config.backupCodeHashes) return false
        val remaining = config.backupCodeHashes.filterNot { it == candidateHash }
        val path = "users/$userId/securityConfig/$TOTP_DOC_ID"
        return try {
            db.document(path).update(
                mapOf(
                    "twoFactorEnabled" to config.twoFactorEnabled,
                    "encryptedSecret" to config.encryptedSecret,
                    "backupCodeHashes" to remaining,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            true // Allow local offline unlock even if network drops while burning code
        }
    }

    companion object {
        private const val TOTP_DOC_ID = "totp"
        private const val TAG = "Auth"

        fun attemptAutoSignIn(
            context: Context,
            credentialManager: CredentialManager,
            onAuthSuccess: () -> Unit,
            onUnauthenticated: () -> Unit,
            scope: CoroutineScope
        ) {
            if (Firebase.auth.currentUser != null) {
                onAuthSuccess()
                return
            }
            val activity = context.findActivity() ?: run {
                onUnauthenticated()
                return
            }
            val clientId = try {
                context.getString(R.string.default_web_client_id)
            } catch (_: Exception) {
                onUnauthenticated()
                return
            }
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            scope.launch {
                try {
                    val cred = credentialManager.getCredential(activity, request).credential
                    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                        Firebase.auth.signInWithCredential(
                            GoogleAuthProvider.getCredential(token, null)
                        ).await()
                        onAuthSuccess()
                    } else {
                        onUnauthenticated()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    onUnauthenticated()
                }
            }
        }

        fun onGoogleSignInClicked(
            context: Context,
            credentialManager: CredentialManager,
            onAuthSuccess: () -> Unit,
            onAuthError: (String) -> Unit,
            scope: CoroutineScope,
            onAuthCancelled: () -> Unit = {}
        ) {
            val activity = context.findActivity() ?: run {
                onAuthError("Unable to launch Google Sign-In without an Activity context")
                return
            }
            val clientId = try {
                context.getString(R.string.default_web_client_id)
            } catch (_: Exception) {
                onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
                return
            }
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            scope.launch {
                try {
                    val cred = credentialManager.getCredential(activity, request).credential
                    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                        Firebase.auth.signInWithCredential(
                            GoogleAuthProvider.getCredential(token, null)
                        ).await()
                        onAuthSuccess()
                    } else {
                        onAuthError("Unexpected credential type returned by Credential Manager.")
                    }
                } catch (e: GetCredentialCancellationException) {
                    Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                    onAuthCancelled()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Google Sign-In failed", e)
                    onAuthError(e.localizedMessage ?: "Sign in failed")
                }
            }
        }

        fun signOut(
            credentialManager: CredentialManager,
            scope: CoroutineScope,
            onSignOutComplete: () -> Unit = {}
        ) {
            scope.launch {
                withContext(NonCancellable) {
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to clear credential state: ${e.message}")
                    } finally {
                        Firebase.auth.signOut()
                        onSignOutComplete()
                    }
                }
            }
        }
    }
}
