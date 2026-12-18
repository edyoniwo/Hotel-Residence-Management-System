package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.ai.GeminiHospitalityService
import com.example.data.local.VanguardRoomDatabase
import com.example.data.payments.GatewayCredentialsStore
import com.example.data.payments.GlobalPaymentHub
import com.example.data.repository.AuthAndSecurityRepository
import com.example.data.repository.VanguardRepository
import com.example.data.repository.authStateFlow
import com.example.ui.VanguardViewModel
import com.example.ui.observeDeviceOnlineStatus
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.VanguardAppScaffold
import com.example.ui.theme.VanguardStayTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure App Check with launch intent before Compose UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            VanguardRootApp()
        }
    }
}

@Composable
fun VanguardRootApp(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        AuthAndSecurityRepository.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    val user = currentUser
    if (user == null) {
        VanguardStayTheme(darkTheme = true) {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        key(user.uid) {
            val viewModel: VanguardViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(databaseId)
                        val roomDb = VanguardRoomDatabase.getInstance(app)
                        val credsStore = GatewayCredentialsStore(app)
                        val paymentHub = GlobalPaymentHub(credsStore)
                        val authRepo = AuthAndSecurityRepository(firestore)
                        val vanguardRepo = VanguardRepository(firestore, roomDb, paymentHub)
                        val geminiService = GeminiHospitalityService()
                        val connectivityFlow = observeDeviceOnlineStatus(app)

                        VanguardViewModel(
                            currentUserId = user.uid,
                            userEmail = user.email ?: "operator@vanguardstay.com",
                            userDisplayName = user.displayName ?: "EDWARD TSEMI ONIWO",
                            vanguardRepository = vanguardRepo,
                            authRepository = authRepo,
                            geminiService = geminiService,
                            paymentHub = paymentHub,
                            credentialsStore = credsStore,
                            networkOnlineFlow = connectivityFlow
                        )
                    }
                }
            )
            val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
            VanguardStayTheme(darkTheme = darkTheme) {
                VanguardAppScaffold(
                    viewModel = viewModel,
                    onSignOut = {
                        AuthAndSecurityRepository.signOut(credentialManager, scope)
                    }
                )
            }
        }
    }
}
