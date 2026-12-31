package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.firebase.launchGoogleSignIn
import com.example.data.model.OperatingMode
import com.example.data.model.TaxRegime
import com.example.domain.CompanyCalculators
import com.example.ui.components.BadgeTone
import com.example.ui.components.CompanyCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Crimson50
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Indigo50
import com.example.ui.theme.Indigo900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(com.example.ui.theme.Navy950),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_auth_backdrop_1798711071127),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(com.example.ui.theme.Navy950.copy(alpha = 0.35f))
        )
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_companyos_logo_1798709198631),
                contentDescription = "CompanyOS Logo",
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(18.dp))
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "CompanyOS",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite
                )
                Text(
                    text = "Your Business. One Control Centre.\nFor Enterprises, General Stores & Medical Shops.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = PureWhite.copy(alpha = 0.96f),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FeatureBullet(Icons.Outlined.Shield, "Tenant-Isolated Workspaces", "Manage multiple companies or shops with backend RBAC in Cloud Firestore.")
                    HorizontalDivider(color = Slate200)
                    FeatureBullet(Icons.Outlined.Badge, "Dedicated Employee Portal", "Staff receive only their own tasks, attendance, leaves, and payslips.")
                    HorizontalDivider(color = Slate200)
                    FeatureBullet(Icons.AutoMirrored.Outlined.ReceiptLong, "Walk-in POS & GST Billing", "Bill walk-in shoppers instantly without saving customer profiles.")
                }
            }

            if (errorMsg != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Crimson50,
                    border = BorderStroke(1.dp, Crimson700.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = Crimson700,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    errorMsg = null
                    isLoading = true
                    launchGoogleSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMsg = msg
                        },
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.RoyalBlue600),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PureWhite, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Signing in…")
                } else {
                    Text("Continue with Google", style = MaterialTheme.typography.labelLarge)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = PureWhite.copy(alpha = 0.82f), modifier = Modifier.size(15.dp))
                Text(
                    text = "Protected by Google Sign-In & Firebase Free Spark Tier.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun FeatureBullet(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Indigo50),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Indigo900, modifier = Modifier.size(18.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Slate900)
            Text(body, style = MaterialTheme.typography.bodySmall, color = Slate600)
        }
    }
}

@Composable
fun OnboardingWizardScreen(
    defaultEmail: String,
    canCancel: Boolean,
    isBusy: Boolean,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    onCancel: () -> Unit,
    onCreate: (
        name: String,
        legalName: String,
        category: String,
        mode: OperatingMode,
        email: String,
        phone: String,
        address: String,
        taxId: String,
        currencyCode: String,
        currencySymbol: String,
        taxRegime: TaxRegime,
        defaultTaxRateBps: Long,
        fiscalYearStartMonth: Long,
        invoicePrefix: String
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var legalName by remember { mutableStateOf("") }
    var contactEmail by remember { mutableStateOf(defaultEmail) }
    var contactPhone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var taxId by remember { mutableStateOf("") }

    var category by remember { mutableStateOf(CompanyCalculators.businessCategories.first()) }
    var selectedMode by remember { mutableStateOf(CompanyCalculators.recommendOperatingMode(category)) }

    var selectedCurrencyIdx by remember { mutableIntStateOf(0) }
    var taxRegime by remember { mutableStateOf(TaxRegime.GST) }
    var defaultTaxPercent by remember { mutableStateOf("18") }
    var fiscalMonth by remember { mutableStateOf("4") }
    var invoicePrefix by remember { mutableStateOf("INV") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val totalSteps = 4
    val recommendedMode = remember(category) { CompanyCalculators.recommendOperatingMode(category) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Set Up Your Company", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text("Step ${step + 1} of $totalSteps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canCancel) {
                    TextButton(onClick = onCancel) { Text("Cancel") }
                } else if (onSignOut != null) {
                    TextButton(onClick = onSignOut) { Text("Sign out") }
                }
            }
            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Crimson50,
                    border = BorderStroke(1.dp, Crimson700.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_error_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = errorMessage,
                            color = Crimson700,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (onRetry != null) {
                            TextButton(onClick = onRetry) {
                                Text("Retry", color = Crimson700, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (step + 1) / totalSteps.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant
            )
            Spacer(Modifier.height(20.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (step) {
                    0 -> {
                        Text("Business Information", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        Text("Tell us about the company workspace you're creating. You can add more companies anytime.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; validationError = null },
                            label = { Text("Company Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("onboarding_company_name")
                        )
                        OutlinedTextField(
                            value = legalName,
                            onValueChange = { legalName = it },
                            label = { Text("Legal / Registered Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = contactEmail,
                            onValueChange = { contactEmail = it },
                            label = { Text("Business Email") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = contactPhone,
                            onValueChange = { contactPhone = it },
                            label = { Text("Phone Number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Business Address") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = taxId,
                            onValueChange = { taxId = it },
                            label = { Text("Tax ID / GSTIN (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    1 -> {
                        Text("Business Category", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        Text("We'll recommend the best operating mode for your workflow.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CompanyCalculators.businessCategories.forEach { cat ->
                            val selected = category == cat
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Indigo50 else PureWhite,
                                border = BorderStroke(1.dp, if (selected) Indigo900 else Slate200),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        category = cat
                                        selectedMode = CompanyCalculators.recommendOperatingMode(cat)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            cat,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Slate900,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (CompanyCalculators.supportsBarcodeScanning(cat, CompanyCalculators.recommendOperatingMode(cat))) {
                                            StatusBadge("Barcode Ready", BadgeTone.TEAL)
                                        }
                                    }
                                    if (selected) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = Indigo900, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        Text("Operating Mode", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        Text("Based on \"$category\", we recommend ${recommendedMode.label}. You can choose another mode below.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OperatingMode.entries.forEach { mode ->
                            val selected = selectedMode == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Indigo50 else PureWhite,
                                border = BorderStroke(1.dp, if (selected) Indigo900 else Slate200),
                                modifier = Modifier.fillMaxWidth().clickable { selectedMode = mode }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(mode.label, style = MaterialTheme.typography.titleMedium, color = Slate900)
                                        if (mode == recommendedMode) {
                                            StatusBadge("Recommended", BadgeTone.INDIGO)
                                        }
                                        if (CompanyCalculators.supportsBarcodeScanning("", mode)) {
                                            StatusBadge("Barcode", BadgeTone.TEAL)
                                        }
                                    }
                                    Text(mode.summary, style = MaterialTheme.typography.bodySmall, color = Slate600)
                                }
                            }
                        }
                    }

                    3 -> {
                        Text("Currency & Tax Configuration", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        Text("Configure invoicing defaults for this company. You can change these anytime in Settings.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Text("Currency", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompanyCalculators.supportedCurrencies.chunked(2).forEach { rowItems ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowItems.forEach { triple ->
                                        val idx = CompanyCalculators.supportedCurrencies.indexOf(triple)
                                        val selected = idx == selectedCurrencyIdx
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (selected) Indigo50 else PureWhite,
                                            border = BorderStroke(1.dp, if (selected) Indigo900 else Slate200),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { selectedCurrencyIdx = idx }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(triple.second, fontWeight = FontWeight.Bold, color = Indigo900)
                                                Text(triple.first, style = MaterialTheme.typography.titleSmall, color = Slate900)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text("Tax Structure", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                        TaxRegime.entries.forEach { regime ->
                            val selected = taxRegime == regime
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) Indigo50 else PureWhite,
                                border = BorderStroke(1.dp, if (selected) Indigo900 else Slate200),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    taxRegime = regime
                                    if (regime == TaxRegime.NONE) defaultTaxPercent = "0"
                                }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(regime.label, style = MaterialTheme.typography.titleSmall, color = Slate900)
                                    if (selected) Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Indigo900, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = defaultTaxPercent,
                                onValueChange = { defaultTaxPercent = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Default Tax %") },
                                enabled = taxRegime != TaxRegime.NONE,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = invoicePrefix,
                                onValueChange = { invoicePrefix = it.uppercase().take(10) },
                                label = { Text("Invoice Prefix") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = fiscalMonth,
                            onValueChange = { fiscalMonth = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Fiscal Year Start Month (1–12)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (validationError != null) {
                    Text(validationError.orEmpty(), color = Crimson700, style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1; validationError = null },
                        modifier = Modifier.height(50.dp).weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (step == 0 && name.trim().isEmpty()) {
                            validationError = "Please enter your company name to continue."
                            return@Button
                        }
                        if (step < totalSteps - 1) {
                            step += 1
                            validationError = null
                        } else {
                            val currency = CompanyCalculators.supportedCurrencies[selectedCurrencyIdx]
                            val bps = ((defaultTaxPercent.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceIn(0L, 5000L)
                            val fyMonth = (fiscalMonth.toLongOrNull() ?: 4L).coerceIn(1L, 12L)
                            onCreate(
                                name, legalName, category, selectedMode, contactEmail, contactPhone,
                                address, taxId, currency.first, currency.second, taxRegime, bps, fyMonth,
                                invoicePrefix.ifBlank { "INV" }
                            )
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = Indigo900),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(50.dp).weight(1.4f).testTag("onboarding_next_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PureWhite, strokeWidth = 2.dp)
                    } else {
                        Text(if (step < totalSteps - 1) "Continue" else "Create Workspace")
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
