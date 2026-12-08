package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.example.data.AppLanguage
import com.example.data.BusinessProfile
import com.example.data.UiState
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.NavyGlassCard
import com.example.ui.components.StatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.LossCrimson
import com.example.ui.theme.ProfitEmerald

@Composable
fun SettingsScreen(
    profileState: UiState<BusinessProfile?>,
    language: AppLanguage,
    darkMode: Boolean,
    hasSampleData: Boolean,
    strings: AppStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onSaveProfile: (String, String, String, String, String, AppLanguage, Boolean) -> Unit,
    onLoadSampleData: () -> Unit,
    onClearSampleData: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccountData: () -> Unit,
) {
    val profile = (profileState as? UiState.Success)?.data
    var businessName by remember(profile?.businessName) { mutableStateOf(profile?.businessName ?: "My Dukaan") }
    var ownerName by remember(profile?.ownerName) { mutableStateOf(profile?.ownerName ?: "Owner") }
    var phone by remember(profile?.phone) { mutableStateOf(profile?.phone ?: "") }
    var gstin by remember(profile?.gstin) { mutableStateOf(profile?.gstin ?: "") }
    var address by remember(profile?.businessAddress) { mutableStateOf(profile?.businessAddress ?: "") }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogBody by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Business Profile Form
        item {
            NavyGlassCard(accentBorder = true) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.businessProfile,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (!profile?.email.isNullOrBlank()) {
                        Text(
                            text = profile?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text(strings.businessName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_business_name")
                    )
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text(strings.ownerName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text(strings.phone) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gstin,
                            onValueChange = { gstin = it },
                            label = { Text(strings.gstin) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(strings.address) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveProfile(businessName, ownerName, phone, gstin, address, language, darkMode)
                        },
                        enabled = businessName.isNotBlank() && ownerName.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("save_profile_button")
                    ) {
                        Text(strings.saveChanges, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Language & Theme Preferences
        item {
            NavyGlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                        LanguageTogglePill(current = language, onSelect = onLanguageChange)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.themeModeLabel, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (darkMode) strings.darkMode else strings.lightMode,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = darkMode,
                            onCheckedChange = onDarkModeChange,
                            modifier = Modifier.testTag("theme_mode_switch")
                        )
                    }
                }
            }
        }

        // Sample Data Controls
        item {
            NavyGlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Science, contentDescription = null, tint = BurnishedGold)
                        Text("Sample Business Data", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Sample records are tagged separately and can be removed at any time without affecting real invoices or inventory.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onLoadSampleData,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                        ) { Text(strings.loadSampleData) }
                        if (hasSampleData) {
                            OutlinedButton(
                                onClick = onClearSampleData,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) { Text(strings.clearSampleData) }
                        }
                    }
                }
            }
        }

        // Subscription Plans Overview (Transparent Server-Verified Policy)
        item {
            NavyGlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = BurnishedGold)
                            Text(strings.subscriptionPlans, style = MaterialTheme.typography.titleMedium)
                        }
                        StatusChip(profile?.planTier ?: "FREE", ProfitEmerald)
                    }
                    Text("• Free Plan: ₹0 (Core Ledger, GST Billing, Inventory)", style = MaterialTheme.typography.bodySmall)
                    Text("• Pro Monthly: ₹99/month  |  Pro Yearly: ₹999/year", style = MaterialTheme.typography.bodySmall)
                    Text("• Business Plan: ₹199/month", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = strings.planBillingNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Legal, Privacy, Support
        item {
            NavyGlassCard {
                Column(modifier = Modifier.padding(8.dp)) {
                    TextButton(
                        onClick = {
                            infoDialogTitle = strings.privacyPolicy
                            infoDialogBody = "DukaanGrow AI isolates every shopkeeper's records strictly under their authenticated Firebase UID. Data is encrypted in transit and stored in Cloud Firestore. You can export reports or permanently delete all your cloud records anytime from Settings."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PrivacyTip, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.privacyPolicy, modifier = Modifier.weight(1f))
                    }
                    TextButton(
                        onClick = {
                            infoDialogTitle = strings.termsConditions
                            infoDialogBody = "DukaanGrow AI provides digital invoicing, inventory tracking, and AI-assisted business insights for Indian merchants. Users are responsible for verifying GST rates, HSN codes, and statutory filings with a qualified tax professional."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Gavel, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.termsConditions, modifier = Modifier.weight(1f))
                    }
                    TextButton(
                        onClick = {
                            infoDialogTitle = strings.helpSupport
                            infoDialogBody = "For onboarding help, GST invoice formatting, or account inquiries, contact DukaanGrow AI Support via your registered web workspace or email support@dukaangrow.example."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.helpSupport, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Sign Out & Account Deletion
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.signOut, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LossCrimson.copy(alpha = 0.16f),
                        contentColor = LossCrimson
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("delete_account_button")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.deleteAccount, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteAccount) },
            text = { Text(strings.deleteAccountConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccountData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LossCrimson)
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancel) }
            }
        )
    }

    if (infoDialogTitle != null && infoDialogBody != null) {
        AlertDialog(
            onDismissRequest = {
                infoDialogTitle = null
                infoDialogBody = null
            },
            title = { Text(infoDialogTitle ?: "") },
            text = { Text(infoDialogBody ?: "") },
            confirmButton = {
                TextButton(onClick = {
                    infoDialogTitle = null
                    infoDialogBody = null
                }) { Text("OK") }
            }
        )
    }
}
