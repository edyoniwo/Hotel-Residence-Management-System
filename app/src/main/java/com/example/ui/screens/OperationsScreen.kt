package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.core.LocalizedLabels
import com.example.data.model.HousekeepingStatus
import com.example.data.model.OccupancyStatus
import com.example.data.model.PropertyUnit
import com.example.data.model.StayMode
import com.example.data.model.StayType
import com.example.ui.AiPanelState
import com.example.ui.UiState

@Composable
fun OperationsScreen(
    unitsState: UiState<List<PropertyUnit>>,
    labels: LocalizedLabels,
    isWideLayout: Boolean,
    yieldAdviceState: AiPanelState,
    onCycleHousekeeping: (PropertyUnit) -> Unit,
    onAdjustHvac: (PropertyUnit, Int) -> Unit,
    onCheckIn: (PropertyUnit, String, String, StayType) -> Unit,
    onCheckOut: (PropertyUnit) -> Unit,
    onOpenPaymentForUnit: (PropertyUnit) -> Unit,
    onRequestAiYield: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filterMode by remember { mutableStateOf("ALL") }
    var checkInUnit by remember { mutableStateOf<PropertyUnit?>(null) }

    when (unitsState) {
        is UiState.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = unitsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        is UiState.Success -> {
            val allUnits = unitsState.data
            val filteredUnits = allUnits.filter { filterMode == "ALL" || it.stayMode == filterMode }
            val occupiedCount = allUnits.count { it.occupancyStatus == OccupancyStatus.OCCUPIED.name }
            val cleanCount = allUnits.count {
                it.housekeepingStatus == HousekeepingStatus.CLEAN.name ||
                    it.housekeepingStatus == HousekeepingStatus.INSPECTED.name
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isWideLayout) 300.dp else 320.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = modifier.fillMaxSize()
            ) {
                // Header KPI Strip & Filters
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiCard("Occupancy", "$occupiedCount / ${allUnits.size}", Modifier.weight(1f))
                            KpiCard("Ready Units", "$cleanCount", Modifier.weight(1f))
                            KpiCard("Mode", "Hotel + Res", Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("ALL", StayMode.HOTEL.name, StayMode.RESIDENCE.name).forEach { mode ->
                                FilterChip(
                                    selected = filterMode == mode,
                                    onClick = { filterMode = mode },
                                    label = { Text(mode) },
                                    modifier = Modifier.testTag("filter_mode_$mode")
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(
                                onClick = onRequestAiYield,
                                modifier = Modifier.height(48.dp).testTag("ai_yield_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("AI Yield")
                            }
                        }

                        if (yieldAdviceState !is AiPanelState.Idle) {
                            AiAdviceBanner(yieldAdviceState)
                        }
                    }
                }

                items(filteredUnits, key = { it.id }) { unit ->
                    UnitCommandCard(
                        unit = unit,
                        labels = labels,
                        onCycleHousekeeping = { onCycleHousekeeping(unit) },
                        onAdjustHvac = { delta -> onAdjustHvac(unit, delta) },
                        onOpenCheckIn = { checkInUnit = unit },
                        onCheckOut = { onCheckOut(unit) },
                        onCollectPayment = { onOpenPaymentForUnit(unit) }
                    )
                }
            }
        }
    }

    val targetUnit = checkInUnit
    if (targetUnit != null) {
        CheckInDialog(
            unit = targetUnit,
            onDismiss = { checkInUnit = null },
            onConfirm = { name, email, stayType ->
                onCheckIn(targetUnit, name, email, stayType)
                checkInUnit = null
            }
        )
    }
}

@Composable
private fun KpiCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AiAdviceBanner(state: AiPanelState) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("Gemini AI Revenue & Ops Brief", style = MaterialTheme.typography.titleMedium)
            }
            when (state) {
                is AiPanelState.Loading -> Text("Analyzing occupancy & dynamic yield...", style = MaterialTheme.typography.bodyMedium)
                is AiPanelState.Streaming -> Text(state.text, style = MaterialTheme.typography.bodyMedium)
                is AiPanelState.Done -> Text(state.text, style = MaterialTheme.typography.bodyMedium)
                is AiPanelState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                AiPanelState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun UnitCommandCard(
    unit: PropertyUnit,
    labels: LocalizedLabels,
    onCycleHousekeeping: () -> Unit,
    onAdjustHvac: (Int) -> Unit,
    onOpenCheckIn: () -> Unit,
    onCheckOut: () -> Unit,
    onCollectPayment: () -> Unit
) {
    val isOccupied = unit.occupancyStatus == OccupancyStatus.OCCUPIED.name
    val isResidence = unit.stayMode == StayMode.RESIDENCE.name

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Hotel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text("Unit ${unit.unitNumber}", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${unit.stayMode} • ${unit.category.replace("_", " ")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = if (isOccupied) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)
                    else MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = unit.occupancyStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOccupied) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // AI Dynamic Rate + Smart IoT HVAC row
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("AI Yield Rate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "${unit.currency} ${unit.dynamicAiRate.toInt()}/${if (isResidence) "mo" else "nt"}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Thermostat, contentDescription = "HVAC temperature", modifier = Modifier.size(18.dp))
                        IconButton(onClick = { onAdjustHvac(-1) }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease HVAC temperature", modifier = Modifier.size(18.dp))
                        }
                        Text("${unit.hvacTempCelsius}°C", style = MaterialTheme.typography.labelSmall)
                        IconButton(onClick = { onAdjustHvac(1) }) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase HVAC temperature", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (!unit.guestName.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(unit.guestName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            if (!unit.digitalKeyToken.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        text = "${unit.smartLockId} • ${unit.digitalKeyToken}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Housekeeping Cycle Button (48.dp touch target)
            OutlinedButton(
                onClick = onCycleHousekeeping,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("hk_button_${unit.id}")
            ) {
                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(8.dp))
                Text("Housekeeping: ${unit.housekeepingStatus}")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { if (isOccupied) onCheckOut() else onOpenCheckIn() },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("checkin_out_${unit.id}")
                ) {
                    Text(if (isOccupied) labels.checkOutAction else labels.checkInAction)
                }
                OutlinedButton(
                    onClick = onCollectPayment,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("pay_unit_${unit.id}")
                ) {
                    Icon(Icons.Filled.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(labels.collectPayment)
                }
            }
        }
    }
}

@Composable
private fun CheckInDialog(
    unit: PropertyUnit,
    onDismiss: () -> Unit,
    onConfirm: (String, String, StayType) -> Unit
) {
    var guestName by remember { mutableStateOf("") }
    var guestEmail by remember { mutableStateOf("") }
    var stayType by remember {
        mutableStateOf(
            if (unit.stayMode == StayMode.RESIDENCE.name) StayType.LONG_LEASE else StayType.SHORT_TERM
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Check-In & BLE Key — Unit ${unit.unitNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = guestName,
                    onValueChange = { guestName = it },
                    label = { Text("Guest / Resident Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("checkin_guest_name")
                )
                OutlinedTextField(
                    value = guestEmail,
                    onValueChange = { guestEmail = it },
                    label = { Text("Guest Email (for Digital Key)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("checkin_guest_email")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = stayType == StayType.SHORT_TERM,
                        onClick = { stayType = StayType.SHORT_TERM },
                        label = { Text("Hotel Stay") }
                    )
                    FilterChip(
                        selected = stayType == StayType.LONG_LEASE,
                        onClick = { stayType = StayType.LONG_LEASE },
                        label = { Text("Monthly Lease") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(guestName, guestEmail, stayType) },
                enabled = guestName.isNotBlank() && guestEmail.contains("@"),
                modifier = Modifier.testTag("confirm_checkin_button")
            ) {
                Text("Issue BLE Key")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
