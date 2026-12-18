package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.FounderManifest
import com.example.core.LocalizationCatalog
import com.example.data.model.PropertyUnit
import com.example.ui.UiState
import com.example.ui.VanguardViewModel

private sealed class MainTab(val route: String) {
    data object Operations : MainTab("operations")
    data object Payments : MainTab("payments")
    data object Translator : MainTab("translator")
    data object Security : MainTab("security")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VanguardAppScaffold(
    viewModel: VanguardViewModel,
    onSignOut: () -> Unit
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val isOffline by viewModel.isEffectiveOffline.collectAsStateWithLifecycle()
    val unitsState by viewModel.unitsState.collectAsStateWithLifecycle()
    val outboxItems by viewModel.outboxItems.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val translationsState by viewModel.translationsState.collectAsStateWithLifecycle()
    val configuredGateways by viewModel.configuredGateways.collectAsStateWithLifecycle()
    val securityConfigState by viewModel.securityConfigState.collectAsStateWithLifecycle()
    val twoFactorUnlocked by viewModel.twoFactorSessionUnlocked.collectAsStateWithLifecycle()
    val twoFactorError by viewModel.twoFactorGateError.collectAsStateWithLifecycle()
    val pendingTotpSecret by viewModel.pendingTotpSecret.collectAsStateWithLifecycle()
    val backupCodes by viewModel.generatedBackupCodes.collectAsStateWithLifecycle()
    val translatorState by viewModel.translatorState.collectAsStateWithLifecycle()
    val yieldAdviceState by viewModel.yieldAdviceState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val securityConfig = (securityConfigState as? UiState.Success)?.data
    if (securityConfig?.twoFactorEnabled == true && !twoFactorUnlocked) {
        TwoFactorGateScreen(
            userEmail = viewModel.userEmail,
            errorText = twoFactorError,
            onSubmitCode = { code -> viewModel.unlockWithTwoFactorCode(code, securityConfig) },
            onSignOut = onSignOut
        )
        return
    }

    val labels = LocalizationCatalog.labelsFor(language)
    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: MainTab.Operations.route
    val snackbarHostState = remember { SnackbarHostState() }
    var paymentTargetUnit by remember { mutableStateOf<PropertyUnit?>(null) }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp

            val tabs = listOf(
                Triple(MainTab.Operations, labels.navCommand, Icons.Filled.Apartment),
                Triple(MainTab.Payments, labels.navPayments, Icons.Filled.CreditCard),
                Triple(MainTab.Translator, labels.navTranslator, Icons.Filled.Translate),
                Triple(MainTab.Security, labels.navSecurity, Icons.Filled.Security)
            )

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        title = {
                            Column {
                                Text(
                                    text = FounderManifest.PRODUCT_NAME,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = labels.founderCredit,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            // Online / Simulated Offline Toggle
                            Surface(
                                onClick = { viewModel.toggleSimulatedOffline() },
                                color = if (isOffline) MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("offline_mode_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOffline) Icons.Filled.WifiOff else Icons.Filled.Wifi,
                                        contentDescription = if (isOffline) labels.offlineLabel else labels.onlineLabel,
                                        tint = if (isOffline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isOffline) labels.offlineLabel else labels.onlineLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            IconButton(
                                onClick = { viewModel.toggleTheme() },
                                modifier = Modifier.testTag("theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = "Toggle Light or Dark theme"
                                )
                            }

                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out"
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isWide) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            tabs.forEach { (tab, label, icon) ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(MainTab.Operations.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWide) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            Spacer(Modifier.size(12.dp))
                            tabs.forEach { (tab, label, icon) ->
                                NavigationRailItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(MainTab.Operations.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (isOffline || outboxItems.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.CloudOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = if (isOffline) labels.offlineBanner
                                        else "${outboxItems.size} offline item(s) waiting — open Security tab to Sync.",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = MainTab.Operations.route,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(MainTab.Operations.route) {
                                OperationsScreen(
                                    unitsState = unitsState,
                                    labels = labels,
                                    isWideLayout = isWide,
                                    yieldAdviceState = yieldAdviceState,
                                    onCycleHousekeeping = { viewModel.cycleHousekeeping(it) },
                                    onAdjustHvac = { unit, delta -> viewModel.adjustHvac(unit, delta) },
                                    onCheckIn = { unit, name, email, stayType ->
                                        viewModel.checkInGuest(unit, name, email, stayType)
                                    },
                                    onCheckOut = { viewModel.checkOutGuest(it) },
                                    onOpenPaymentForUnit = { unit ->
                                        paymentTargetUnit = unit
                                        navController.navigate(MainTab.Payments.route) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onRequestAiYield = { viewModel.askAiYieldAnalyst("") }
                                )
                            }
                            composable(MainTab.Payments.route) {
                                val units = (unitsState as? UiState.Success)?.data ?: emptyList()
                                PaymentsScreen(
                                    units = units,
                                    preselectedUnit = paymentTargetUnit,
                                    descriptors = viewModel.gatewayDescriptors,
                                    configuredGateways = configuredGateways,
                                    transactionsState = transactionsState,
                                    onExecutePayment = { unit, provider, amount, curr, email, phone, cb ->
                                        viewModel.executePayment(unit, provider, amount, curr, email, phone, cb)
                                    },
                                    onSaveGatewayCredentials = { pId, k1, k2 ->
                                        viewModel.saveGatewayKeys(pId, k1, k2)
                                    }
                                )
                            }
                            composable(MainTab.Translator.route) {
                                TranslatorAndAiScreen(
                                    labels = labels,
                                    translatorState = translatorState,
                                    conciergeState = yieldAdviceState,
                                    historyState = translationsState,
                                    onTranslate = { text, target -> viewModel.translateMessage(text, target) },
                                    onAskConcierge = { prompt -> viewModel.askAiYieldAnalyst(prompt) }
                                )
                            }
                            composable(MainTab.Security.route) {
                                SecurityAndFounderScreen(
                                    userEmail = viewModel.userEmail,
                                    labels = labels,
                                    currentLanguage = language,
                                    isOffline = isOffline,
                                    securityConfigState = securityConfigState,
                                    pendingTotpSecret = pendingTotpSecret,
                                    generatedBackupCodes = backupCodes,
                                    outboxItems = outboxItems,
                                    onBegin2FA = { viewModel.beginTwoFactorEnrollment() },
                                    onConfirm2FA = { code -> viewModel.confirmTwoFactorEnrollment(code) },
                                    onDisable2FA = { viewModel.disableTwoFactor() },
                                    onLockSession = { viewModel.lockSessionForTwoFactor() },
                                    onSyncNow = { viewModel.syncNow() },
                                    onDismissConflict = { id -> viewModel.dismissConflict(id) },
                                    onSelectLanguage = { lang -> viewModel.selectLanguage(lang) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
