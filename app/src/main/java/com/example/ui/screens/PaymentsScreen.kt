package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentTransaction
import com.example.data.model.PropertyUnit
import com.example.data.payments.GatewayDescriptor
import com.example.ui.UiState

@Composable
fun PaymentsScreen(
    units: List<PropertyUnit>,
    preselectedUnit: PropertyUnit?,
    descriptors: List<GatewayDescriptor>,
    configuredGateways: Set<String>,
    transactionsState: UiState<List<PaymentTransaction>>,
    onExecutePayment: (PropertyUnit, String, Double, String, String, String, (String) -> Unit) -> Unit,
    onSaveGatewayCredentials: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedUnit by remember(preselectedUnit, units) {
        mutableStateOf(preselectedUnit ?: units.firstOrNull())
    }
    var selectedProvider by remember { mutableStateOf("STRIPE") }
    var selectedCurrency by remember { mutableStateOf("USD") }
    var customerEmail by remember { mutableStateOf("guest@vanguardstay.com") }
    var customerPhone by remember { mutableStateOf("+254712345678") }
    var latestResult by remember { mutableStateOf<String?>(null) }
    var configuringGateway by remember { mutableStateOf<GatewayDescriptor?>(null) }

    val activeDescriptor = descriptors.firstOrNull { it.providerId == selectedProvider }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Open Global Payment Hub", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        "Connect Stripe, Paystack, M-Pesa Daraja, Razorpay, Adyen, or Offline POS freely with zero middleware lock-in.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Unit Selector Chips
                    if (units.isNotEmpty()) {
                        Text("Select Unit Folio", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            units.take(4).forEach { u ->
                                FilterChip(
                                    selected = selectedUnit?.id == u.id,
                                    onClick = { selectedUnit = u },
                                    label = { Text("${u.unitNumber} ($${u.dynamicAiRate.toInt()})") }
                                )
                            }
                        }
                    }

                    // Gateway Selector
                    Text("Select Payment Provider", style = MaterialTheme.typography.labelMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        descriptors.forEach { gw ->
                            val isSelected = selectedProvider == gw.providerId
                            val isConfigured = configuredGateways.contains(gw.providerId) || gw.supportsOffline
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp),
                                onClick = {
                                    selectedProvider = gw.providerId
                                    selectedCurrency = gw.supportedCurrencies.firstOrNull() ?: "USD"
                                },
                                modifier = Modifier.fillMaxWidth().testTag("gw_${gw.providerId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(gw.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${gw.regionLabel} • ${gw.supportedCurrencies.joinToString(", ")}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!gw.supportsOffline) {
                                        OutlinedButton(
                                            onClick = { configuringGateway = gw },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isConfigured) Icons.Filled.CheckCircle else Icons.Filled.Settings,
                                                contentDescription = "Configure ${gw.providerId}",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.size(4.dp))
                                            Text(if (isConfigured) "Key Set" else "API Key")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Currency Chips
                    if (activeDescriptor != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            activeDescriptor.supportedCurrencies.take(5).forEach { curr ->
                                FilterChip(
                                    selected = selectedCurrency == curr,
                                    onClick = { selectedCurrency = curr },
                                    label = { Text(curr) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customerEmail,
                        onValueChange = { customerEmail = it },
                        label = { Text("Guest Receipt Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (selectedProvider == "MPESA_DARAJA") {
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it },
                            label = { Text("M-Pesa Phone (+254...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = {
                            val unit = selectedUnit ?: return@Button
                            onExecutePayment(
                                unit,
                                selectedProvider,
                                unit.dynamicAiRate,
                                selectedCurrency,
                                customerEmail,
                                customerPhone
                            ) { latestResult = it }
                        },
                        enabled = selectedUnit != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("execute_payment_button")
                    ) {
                        Icon(Icons.Filled.CreditCard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(
                            "Execute ${selectedCurrency} ${selectedUnit?.dynamicAiRate?.toInt() ?: 0} via $selectedProvider"
                        )
                    }

                    if (latestResult != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = latestResult!!,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Folio Transactions", style = MaterialTheme.typography.titleMedium)
        }

        when (transactionsState) {
            is UiState.Success -> {
                if (transactionsState.data.isEmpty()) {
                    item {
                        Text(
                            "No transactions yet — execute a payment above to log a folio entry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(transactionsState.data, key = { it.id }) { tx ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Unit ${tx.unitNumber} • ${tx.providerId}", fontWeight = FontWeight.Bold)
                                    Text("${tx.currency} ${tx.amount}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Text("${tx.externalReference} • ${tx.status}", style = MaterialTheme.typography.labelSmall)
                                Text(tx.instructions, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            is UiState.Error -> item {
                Text(transactionsState.message, color = MaterialTheme.colorScheme.error)
            }
            UiState.Loading -> Unit
        }
    }

    val gwToConfig = configuringGateway
    if (gwToConfig != null) {
        var primaryKey by remember { mutableStateOf("") }
        var secondaryKey by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { configuringGateway = null },
            title = { Text("Configure ${gwToConfig.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Keys are encrypted with AES-256-GCM via AndroidKeyStore and never stored in plaintext.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = primaryKey,
                        onValueChange = { primaryKey = it },
                        label = { Text("API / Secret / Consumer Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (gwToConfig.providerId in listOf("MPESA_DARAJA", "RAZORPAY", "ADYEN")) {
                        OutlinedTextField(
                            value = secondaryKey,
                            onValueChange = { secondaryKey = it },
                            label = {
                                Text(
                                    when (gwToConfig.providerId) {
                                        "ADYEN" -> "Merchant Account Name"
                                        else -> "Consumer / Key Secret"
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveGatewayCredentials(gwToConfig.providerId, primaryKey, secondaryKey)
                    configuringGateway = null
                }) {
                    Text("Encrypt & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { configuringGateway = null }) { Text("Cancel") }
            }
        )
    }
}
