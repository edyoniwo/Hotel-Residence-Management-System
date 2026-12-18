package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.FounderManifest
import com.example.core.LocalizedLabels
import com.example.core.SecurityCrypto
import com.example.data.local.SyncOutboxEntity
import com.example.data.model.SecurityConfig
import com.example.ui.UiState

@Composable
fun SecurityAndFounderScreen(
    userEmail: String,
    labels: LocalizedLabels,
    currentLanguage: AppLanguage,
    isOffline: Boolean,
    securityConfigState: UiState<SecurityConfig?>,
    pendingTotpSecret: String?,
    generatedBackupCodes: List<String>,
    outboxItems: List<SyncOutboxEntity>,
    onBegin2FA: () -> Unit,
    onConfirm2FA: (String) -> Unit,
    onDisable2FA: () -> Unit,
    onLockSession: () -> Unit,
    onSyncNow: () -> Unit,
    onDismissConflict: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    var verifyCode by remember { mutableStateOf("") }
    val securityConfig = (securityConfigState as? UiState.Success)?.data
    val is2FaActive = securityConfig?.twoFactorEnabled == true

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // 1. Founder & Principal Architect Showcase
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("FOUNDER & PRINCIPAL ARCHITECT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(FounderManifest.FOUNDER_AND_ENGINEER, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        "${FounderManifest.PRODUCT_NAME} (${FounderManifest.VERSION}) — ${FounderManifest.EDITION}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Devices, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            "Cross-Device Sync: Phones, Tablets, Foldables & Desktop Web/Kiosks connected via Cloud Firestore + Offline Room Core.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 2. Two-Step Authentication (TOTP RFC-6238 + QR + Recovery Codes)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(labels.securityTitle, style = MaterialTheme.typography.titleLarge)
                        }
                        Surface(
                            color = if (is2FaActive) MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (is2FaActive) "2FA ACTIVE" else "2FA OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (is2FaActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        "Protect front-desk folios and guest records with Google Sign-In + RFC-6238 Authenticator App 2FA (AES-256-GCM encrypted via AndroidKeyStore).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!is2FaActive && pendingTotpSecret == null) {
                        Button(
                            onClick = onBegin2FA,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("begin_2fa_button")
                        ) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Enable Two-Step Authentication")
                        }
                    }

                    if (pendingTotpSecret != null) {
                        val otpUri = remember(pendingTotpSecret, userEmail) {
                            SecurityCrypto.buildOtpAuthUri(userEmail, pendingTotpSecret)
                        }
                        val qrBitmap = remember(otpUri) { SecurityCrypto.generateQrBitmap(otpUri, 420) }

                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "2FA Authenticator QR Code",
                                modifier = Modifier
                                    .size(190.dp)
                                    .align(Alignment.CenterHorizontally)
                            )
                        }
                        Text(
                            "Scan with Google Authenticator / Authy, or enter manual key:\n$pendingTotpSecret",
                            style = MaterialTheme.typography.labelSmall
                        )

                        OutlinedTextField(
                            value = verifyCode,
                            onValueChange = { if (it.length <= 6) verifyCode = it },
                            label = { Text("Enter 6-digit Authenticator Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("enroll_2fa_code_input")
                        )

                        Button(
                            onClick = { onConfirm2FA(verifyCode) },
                            enabled = verifyCode.length == 6,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("confirm_2fa_button")
                        ) {
                            Text("Verify & Activate 2FA")
                        }
                    }

                    if (generatedBackupCodes.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Save Your 8 One-Time Backup Codes:", fontWeight = FontWeight.Bold)
                                Text(
                                    generatedBackupCodes.chunked(4).joinToString("\n") { it.joinToString("   ") },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    if (is2FaActive) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onLockSession,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("lock_2fa_session_button")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Lock & Test Gate")
                            }
                            OutlinedButton(
                                onClick = onDisable2FA,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("disable_2fa_button")
                            ) {
                                Text("Disable 2FA")
                            }
                        }
                    }
                }
            }
        }

        // 3. Offline Sync Outbox & Conflict Resolution
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Offline Sync Outbox (${outboxItems.size})", style = MaterialTheme.typography.titleLarge)
                        }
                        Button(
                            onClick = onSyncNow,
                            enabled = !isOffline && outboxItems.isNotEmpty(),
                            modifier = Modifier.height(48.dp).testTag("sync_outbox_button")
                        ) {
                            Text(labels.syncNow)
                        }
                    }
                    if (outboxItems.isEmpty()) {
                        Text(
                            "All devices synchronized. Zero pending offline mutations.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(outboxItems, key = { it.mutationId }) { item ->
            val isConflict = item.status == "CONFLICT"
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isConflict) MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isConflict) {
                                Icon(Icons.Filled.Warning, contentDescription = "Sync conflict", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            }
                            Text(item.summary, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = item.conflictReason ?: "${item.operationType} • ${item.status}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isConflict) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isConflict) {
                        OutlinedButton(onClick = { onDismissConflict(item.mutationId) }, modifier = Modifier.height(48.dp)) {
                            Text("Resolve")
                        }
                    }
                }
            }
        }

        // 4. Interface Language (Includes RTL Arabic)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Command Console Language", style = MaterialTheme.typography.titleLarge)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.take(3).forEach { lang ->
                            FilterChip(
                                selected = currentLanguage == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.drop(3).forEach { lang ->
                            FilterChip(
                                selected = currentLanguage == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                }
            }
        }
    }
}
