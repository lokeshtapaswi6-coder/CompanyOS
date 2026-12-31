package com.example.ui.executive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.OperationsRepository
import com.example.data.model.Company
import com.example.data.model.Customer
import com.example.data.model.InventoryMovement
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.MovementType
import com.example.data.model.Product
import com.example.data.model.TaxRegime
import com.example.domain.CompanyCalculators
import com.example.domain.InvoiceLineDraft
import com.example.ui.components.BadgeTone
import com.example.ui.components.CompanyCard
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.HeroBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.RoyalBlue600
import java.util.UUID

fun LazyListScope.inventoryContent(
    company: Company?,
    products: List<Product>,
    movements: List<InventoryMovement>,
    query: String,
    showMovements: Boolean,
    barcodeEnabled: Boolean = false,
    onQueryChange: (String) -> Unit,
    onToggleView: (Boolean) -> Unit,
    onAddProduct: () -> Unit,
    onScanBarcode: () -> Unit = {},
    onEditProduct: (Product) -> Unit,
    onAdjustStock: (Product) -> Unit
) {
    val sym = company?.currencySymbol ?: "₹"
    val code = company?.currencyCode ?: "INR"
    val filtered = products.filter {
        query.isBlank() || it.name.contains(query, ignoreCase = true) ||
            it.sku.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true)
    }

    item {
        HeroBannerCard(
            title = "Inventory & Stock",
            subtitle = "${products.size} products · ${products.count { it.stockQuantity <= it.lowStockThreshold }} low-stock alerts",
            imageRes = R.drawable.img_dashboard_skyline_hero_1798711070020,
            leadingIcon = Icons.Outlined.Inventory2,
            trailingContent = {
                Button(
                    onClick = onAddProduct,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = RoyalBlue600),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("+ SKU") }
            }
        )
    }

    if (barcodeEnabled) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onScanBarcode,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.2f).height(48.dp).testTag("inventory_scan_barcode_button")
                ) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Barcode to Add", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
                OutlinedButton(
                    onClick = onAddProduct,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.8f).height(48.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Manual", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showMovements, onClick = { onToggleView(false) }, label = { Text("Products (${products.size})") })
            FilterChip(selected = showMovements, onClick = { onToggleView(true) }, label = { Text("Movements (${movements.size})") })
        }
    }

    if (!showMovements) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text(if (barcodeEnabled) "Search name, SKU / barcode, or category" else "Search name, SKU, or category") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (filtered.isEmpty()) {
            item {
                EmptyModuleState(
                    icon = if (barcodeEnabled) Icons.Outlined.QrCodeScanner else Icons.Outlined.Inventory2,
                    title = "No products yet",
                    description = if (barcodeEnabled) {
                        "Scan product barcodes or add items manually with SKUs and prices for fast walk-in billing."
                    } else {
                        "Add products or service packages with SKUs and prices to track stock and billing."
                    },
                    actionLabel = if (barcodeEnabled) "Scan First Barcode" else "Add First Product",
                    onAction = if (barcodeEnabled) onScanBarcode else onAddProduct
                )
            }
        } else {
            items(filtered, key = { it.id }) { prod ->
                val low = prod.stockQuantity <= prod.lowStockThreshold
                CompanyCard(modifier = Modifier.fillMaxWidth(), onClick = { onEditProduct(prod) }) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                                Text("${prod.sku} · ${prod.category}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(
                                text = "${prod.stockQuantity} ${prod.unit}",
                                tone = if (prod.stockQuantity <= 0L) BadgeTone.CRIMSON else if (low) BadgeTone.AMBER else BadgeTone.EMERALD
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Sell ${CompanyCalculators.formatMinor(prod.sellingPriceMinor, sym, code)} · Buy ${CompanyCalculators.formatMinor(prod.purchasePriceMinor, sym, code)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { onAdjustStock(prod) }) {
                                Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Adjust")
                            }
                        }
                    }
                }
            }
        }
    } else {
        if (movements.isEmpty()) {
            item {
                EmptyModuleState(
                    icon = Icons.Outlined.Inventory2,
                    title = "No stock movements yet",
                    description = "Every opening stock entry, quick sale deduction, and adjustment is logged immutably here."
                )
            }
        } else {
            items(movements, key = { it.id }) { mv ->
                CompanyCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mv.productName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("${mv.sku} · ${mv.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${mv.previousQuantity} → ${mv.newQuantity}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(
                            text = if (mv.quantityDelta >= 0) "+${mv.quantityDelta}" else mv.quantityDelta.toString(),
                            tone = if (mv.quantityDelta >= 0) BadgeTone.EMERALD else BadgeTone.CRIMSON
                        )
                    }
                }
            }
        }
    }
}

fun LazyListScope.salesAndBillingContent(
    company: Company?,
    customers: List<Customer>,
    invoices: List<Invoice>,
    showCustomers: Boolean,
    onToggleView: (Boolean) -> Unit,
    onAddCustomer: () -> Unit,
    onQuickSale: () -> Unit,
    onNewInvoice: () -> Unit,
    onRecordPayment: (Invoice) -> Unit,
    onVoidInvoice: (Invoice) -> Unit,
    onExportPdf: (Invoice) -> Unit
) {
    val sym = company?.currencySymbol ?: "₹"
    val code = company?.currencyCode ?: "INR"

    item {
        HeroBannerCard(
            title = "Sales & Quick Billing",
            subtitle = "Instant walk-in bills for shops — or GST invoices for saved clients.",
            imageRes = R.drawable.img_finance_wave_hero_1798711070713,
            leadingIcon = Icons.Outlined.PointOfSale
        )
    }

    item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onQuickSale,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Outlined.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Quick Sale (Walk-in)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            }
            OutlinedButton(
                onClick = if (showCustomers) onAddCustomer else onNewInvoice,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.9f).height(48.dp)
            ) {
                Text(if (showCustomers) "+ Add Customer" else "Client Invoice", style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showCustomers, onClick = { onToggleView(false) }, label = { Text("Bills & Invoices (${invoices.size})") })
            FilterChip(selected = showCustomers, onClick = { onToggleView(true) }, label = { Text("Customers (${customers.size})") })
        }
    }

    if (!showCustomers) {
        if (invoices.isEmpty()) {
            item {
                EmptyModuleState(
                    icon = Icons.Outlined.PointOfSale,
                    title = "No sales recorded yet",
                    description = "For general stores & medical shops, tap Quick Sale to bill walk-in customers instantly — no customer profile needed!",
                    actionLabel = "Create Quick Sale",
                    onAction = onQuickSale
                )
            }
        } else {
            items(invoices, key = { it.id }) { inv ->
                val locked = inv.status == InvoiceStatus.PAID.name || inv.status == InvoiceStatus.VOID.name
                val balance = (inv.grandTotalMinor - inv.amountPaidMinor).coerceAtLeast(0L)
                val isWalkIn = inv.customerId == CompanyCalculators.WALK_IN_CUSTOMER_ID
                CompanyCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(inv.invoiceNumber, style = MonoMetricMedium, color = MaterialTheme.colorScheme.primary)
                                    if (isWalkIn) StatusBadge("Walk-in", BadgeTone.TEAL)
                                }
                                Text("${inv.customerName} · ${inv.issueDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(
                                text = InvoiceStatus.fromRaw(inv.status).label,
                                tone = when (inv.status) {
                                    InvoiceStatus.PAID.name -> BadgeTone.EMERALD
                                    InvoiceStatus.VOID.name -> BadgeTone.CRIMSON
                                    InvoiceStatus.PARTIALLY_PAID.name -> BadgeTone.AMBER
                                    else -> BadgeTone.INDIGO
                                }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total: ${CompanyCalculators.formatMinor(inv.grandTotalMinor, sym, code)}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Due: ${CompanyCalculators.formatMinor(balance, sym, code)}", style = MonoCodeSmall, color = if (balance > 0) Crimson700 else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onExportPdf(inv) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF", style = MaterialTheme.typography.labelSmall)
                            }
                            if (!locked) {
                                Button(
                                    onClick = { onRecordPayment(inv) },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Pay", style = MaterialTheme.typography.labelSmall) }
                                TextButton(onClick = { onVoidInvoice(inv) }) {
                                    Text("Void", color = Crimson700, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        if (customers.isEmpty()) {
            item {
                EmptyModuleState(
                    icon = Icons.Outlined.PersonAdd,
                    title = "Customers are optional",
                    description = "Save repeat B2B or regular credit customers here. Walk-in retail/medical sales work without adding anyone.",
                    actionLabel = "Add Regular Customer",
                    onAction = onAddCustomer
                )
            }
        } else {
            items(customers, key = { it.id }) { cust ->
                CompanyCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(cust.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                        if (cust.businessName.isNotBlank()) Text(cust.businessName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${cust.email}${if (cust.phone.isNotBlank()) " · ${cust.phone}" else ""}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Billed: ${CompanyCalculators.formatMinor(cust.totalBilledMinor, sym, code)}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Due: ${CompanyCalculators.formatMinor(cust.outstandingMinor, sym, code)}", style = MonoCodeSmall, color = if (cust.outstandingMinor > 0) Crimson700 else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Customerless Walk-in Quick Sale Dialog designed for General Stores / Kirana / Medical / Pharmacy.
 */
@Composable
fun QuickSaleDialog(
    company: Company,
    products: List<Product>,
    barcodeEnabled: Boolean = false,
    scannedBarcodeEvent: Pair<Long, String>? = null,
    onScanBarcode: (() -> Unit)? = null,
    onCompleteSale: (
        lines: List<InvoiceLineDraft>,
        walkInLabel: String,
        paymentMethod: String,
        paidImmediately: Boolean,
        deductStock: Boolean,
        notes: String,
        idempotencyKey: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var walkInLabel by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("Cash") }
    var paidImmediately by remember { mutableStateOf(true) }
    var deductStock by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    var itemDesc by remember { mutableStateOf("") }
    var itemQty by remember { mutableStateOf("1") }
    var itemPrice by remember { mutableStateOf("") }
    var itemTax by remember { mutableStateOf((company.defaultTaxRateBps / 100.0).toString()) }
    var scanFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val lines = remember { mutableStateListOf<InvoiceLineDraft>() }
    val idemKey = remember { "pos_${UUID.randomUUID().toString().replace("-", "").take(14)}" }

    LaunchedEffect(scannedBarcodeEvent?.first) {
        val code = scannedBarcodeEvent?.second ?: return@LaunchedEffect
        val normalized = CompanyCalculators.normalizeScannedBarcode(code)
        val matched = products.firstOrNull {
            it.status == "ACTIVE" && it.sku.equals(normalized, ignoreCase = true)
        }
        if (matched != null) {
            val existingIdx = lines.indexOfFirst { it.productId == matched.id }
            if (existingIdx >= 0) {
                val prev = lines[existingIdx]
                lines[existingIdx] = prev.copy(quantity = prev.quantity + 1L)
            } else {
                lines += InvoiceLineDraft(
                    productId = matched.id,
                    description = matched.name,
                    sku = matched.sku,
                    quantity = 1L,
                    unitPriceMinor = matched.sellingPriceMinor,
                    discountMinor = 0L,
                    taxRateBps = matched.taxRateBps
                )
            }
            scanFeedback = true to "Added ${matched.name} ($normalized)"
        } else {
            scanFeedback = false to "Barcode $normalized not in stock yet. Add it in Inventory."
        }
    }

    val regime = TaxRegime.fromRaw(company.taxRegime)
    val totals = CompanyCalculators.calculateInvoiceTotals(lines, regime, false)
    val sym = company.currencySymbol
    val code = company.currencyCode

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.PointOfSale, contentDescription = null, tint = Emerald700)
                Text("Quick Sale (Walk-in)")
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "No customer setup needed. Scan a barcode, tap products, or type an item price to bill instantly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (barcodeEnabled && onScanBarcode != null) {
                    Button(
                        onClick = onScanBarcode,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("quicksale_scan_barcode_button")
                    ) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Barcode to Add Item")
                    }
                    scanFeedback?.let { (ok, msg) ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (ok) Emerald700 else Crimson700
                        )
                    }
                }
                if (products.isNotEmpty()) {
                    Text("Quick-add from stock:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    products.filter { it.status == "ACTIVE" }.take(6).chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { p ->
                                OutlinedButton(
                                    onClick = {
                                        lines += InvoiceLineDraft(
                                            productId = p.id, description = p.name, sku = p.sku,
                                            quantity = 1L, unitPriceMinor = p.sellingPriceMinor,
                                            discountMinor = 0L, taxRateBps = p.taxRateBps
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(
                                        "${p.name.take(10)} (${p.stockQuantity})",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                OutlinedTextField(value = itemDesc, onValueChange = { itemDesc = it }, label = { Text("Item Name (e.g. Paracetamol, Rice)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = itemQty, onValueChange = { itemQty = it.filter(Char::isDigit) }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.6f))
                    OutlinedTextField(value = itemPrice, onValueChange = { itemPrice = it }, label = { Text("Price ($sym)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = itemTax, onValueChange = { itemTax = it }, label = { Text("Tax %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.7f))
                }
                OutlinedButton(
                    onClick = {
                        if (itemDesc.isNotBlank() && itemPrice.isNotBlank()) {
                            lines += InvoiceLineDraft(
                                description = itemDesc,
                                quantity = (itemQty.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                                unitPriceMinor = CompanyCalculators.parseMajorToMinor(itemPrice),
                                discountMinor = 0L,
                                taxRateBps = ((itemTax.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceIn(0L, 5000L)
                            )
                            itemDesc = ""; itemQty = "1"; itemPrice = ""
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Item to Bill")
                }

                if (lines.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    lines.forEachIndexed { idx, l ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${l.description} × ${l.quantity} · ${CompanyCalculators.formatMinor(l.unitPriceMinor * l.quantity, sym, code)}",
                                style = MonoCodeSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { lines.removeAt(idx) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove item", tint = Crimson700, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Text("Total Bill: ${CompanyCalculators.formatMinor(totals.grandTotalMinor, sym, code)}", style = MonoMetricMedium.copy(fontWeight = FontWeight.Bold), color = Emerald700)
                }

                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Cash", "UPI", "Card", "Due").forEach { m ->
                        FilterChip(
                            selected = paymentMethod == m,
                            onClick = {
                                paymentMethod = m
                                paidImmediately = m != "Due"
                            },
                            label = { Text(m, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Auto-deduct linked stock", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = deductStock, onCheckedChange = { deductStock = it })
                }
                OutlinedTextField(
                    value = walkInLabel,
                    onValueChange = { walkInLabel = it },
                    label = { Text("Customer Name / Phone (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note / Rx Ref (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onCompleteSale(lines.toList(), walkInLabel, paymentMethod, paidImmediately, deductStock, notes, idemKey) },
                enabled = lines.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                shape = RoundedCornerShape(10.dp)
            ) { Text(if (paidImmediately) "Save Paid Bill" else "Save Due Bill") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ProductFormDialog(
    initial: Product?,
    barcodeEnabled: Boolean = false,
    skuScanEvent: Pair<Long, String>? = null,
    onScanSku: (() -> Unit)? = null,
    onSave: (
        name: String, sku: String, category: String,
        buyMinor: Long, sellMinor: Long, stock: Long, lowThreshold: Long,
        taxBps: Long, unit: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var sku by remember { mutableStateOf(initial?.sku.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category.orEmpty().ifBlank { "General" }) }
    var buy by remember { mutableStateOf(initial?.let { (it.purchasePriceMinor / 100.0).toString() } ?: "") }
    var sell by remember { mutableStateOf(initial?.let { (it.sellingPriceMinor / 100.0).toString() } ?: "") }
    var stock by remember { mutableStateOf(initial?.stockQuantity?.toString() ?: "0") }
    var low by remember { mutableStateOf(initial?.lowStockThreshold?.toString() ?: "5") }
    var tax by remember { mutableStateOf(initial?.let { (it.taxRateBps / 100.0).toString() } ?: "18") }
    var unit by remember { mutableStateOf(initial?.unit.orEmpty().ifBlank { "pcs" }) }

    LaunchedEffect(skuScanEvent?.first) {
        val code = skuScanEvent?.second ?: return@LaunchedEffect
        if (code.isNotBlank()) {
            sku = CompanyCalculators.normalizeScannedBarcode(code)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "Add Product" else "Edit Product") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it.uppercase() },
                        label = { Text(if (barcodeEnabled) "SKU / Barcode *" else "SKU / Code *") },
                        singleLine = true,
                        trailingIcon = if (barcodeEnabled && onScanSku != null) {
                            {
                                IconButton(
                                    onClick = onScanSku,
                                    modifier = Modifier.testTag("scan_sku_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.QrCodeScanner,
                                        contentDescription = "Scan barcode",
                                        tint = RoyalBlue600
                                    )
                                }
                            }
                        } else null,
                        modifier = Modifier.weight(1.25f)
                    )
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(0.65f))
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = buy, onValueChange = { buy = it }, label = { Text("Purchase Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sell, onValueChange = { sell = it }, label = { Text("Selling Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (initial == null) {
                        OutlinedTextField(value = stock, onValueChange = { stock = it.filter(Char::isDigit) }, label = { Text("Opening Stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = low, onValueChange = { low = it.filter(Char::isDigit) }, label = { Text("Low Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = tax, onValueChange = { tax = it }, label = { Text("Tax Rate %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name, sku, category,
                        CompanyCalculators.parseMajorToMinor(buy),
                        CompanyCalculators.parseMajorToMinor(sell),
                        stock.toLongOrNull() ?: 0L,
                        low.toLongOrNull() ?: 5L,
                        ((tax.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceIn(0L, 5000L),
                        unit
                    )
                },
                enabled = name.isNotBlank() && sku.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun StockAdjustDialog(
    product: Product,
    onConfirm: (MovementType, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    var type by remember { mutableStateOf(MovementType.RESTOCK) }
    var qty by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Adjust Stock · ${product.sku}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Current stock: ${product.stockQuantity} ${product.unit}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(MovementType.RESTOCK, MovementType.SALE, MovementType.ADJUSTMENT_OUT).forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = qty, onValueChange = { qty = it.filter(Char::isDigit) }, label = { Text("Quantity *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(type, (qty.toLongOrNull() ?: 0L), reason) },
                enabled = (qty.toLongOrNull() ?: 0L) > 0L && reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600)
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CustomerFormDialog(
    onSave: (name: String, business: String, email: String, phone: String, address: String, taxId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var business by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var taxId by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Add Customer") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Contact Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = business, onValueChange = { business = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Billing Address") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = taxId, onValueChange = { taxId = it }, label = { Text("Tax ID / GSTIN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, business, email, phone, address, taxId) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CreateInvoiceDialog(
    company: Company,
    customers: List<Customer>,
    products: List<Product>,
    onIssue: (customer: Customer, lines: List<InvoiceLineDraft>, interStateGst: Boolean, dueDate: String, notes: String, idempotencyKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCustomer by remember { mutableStateOf(customers.firstOrNull()) }
    var interState by remember { mutableStateOf(false) }
    var dueDate by remember { mutableStateOf(OperationsRepository.todayKey()) }
    var notes by remember { mutableStateOf("") }
    var itemDesc by remember { mutableStateOf("") }
    var itemQty by remember { mutableStateOf("1") }
    var itemPrice by remember { mutableStateOf("") }
    var itemDiscount by remember { mutableStateOf("0") }
    var itemTax by remember { mutableStateOf((company.defaultTaxRateBps / 100.0).toString()) }
    val lines = remember { mutableStateListOf<InvoiceLineDraft>() }
    val idemKey = remember { "inv_${UUID.randomUUID().toString().replace("-", "").take(14)}" }

    val regime = TaxRegime.fromRaw(company.taxRegime)
    val totals = CompanyCalculators.calculateInvoiceTotals(lines, regime, interState)
    val sym = company.currencySymbol
    val code = company.currencyCode

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Issue ${if (regime == TaxRegime.GST) "GST Tax Invoice" else "Invoice"}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Customer", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    customers.take(3).forEach { c ->
                        FilterChip(selected = selectedCustomer?.id == c.id, onClick = { selectedCustomer = c }, label = { Text(c.name.take(14)) })
                    }
                }
                if (products.isNotEmpty()) {
                    Text("Quick-fill from inventory:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        products.take(2).forEach { p ->
                            OutlinedButton(
                                onClick = {
                                    lines += InvoiceLineDraft(
                                        productId = p.id, description = p.name, sku = p.sku,
                                        quantity = 1L, unitPriceMinor = p.sellingPriceMinor,
                                        discountMinor = 0L, taxRateBps = p.taxRateBps
                                    )
                                },
                                modifier = Modifier.height(48.dp)
                            ) { Text("+ ${p.sku}", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
                OutlinedTextField(value = itemDesc, onValueChange = { itemDesc = it }, label = { Text("Line Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = itemQty, onValueChange = { itemQty = it.filter(Char::isDigit) }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.6f))
                    OutlinedTextField(value = itemPrice, onValueChange = { itemPrice = it }, label = { Text("Unit Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = itemDiscount, onValueChange = { itemDiscount = it }, label = { Text("Discount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = itemTax, onValueChange = { itemTax = it }, label = { Text("Tax %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedButton(
                    onClick = {
                        if (itemDesc.isNotBlank() && itemPrice.isNotBlank()) {
                            lines += InvoiceLineDraft(
                                description = itemDesc,
                                quantity = (itemQty.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                                unitPriceMinor = CompanyCalculators.parseMajorToMinor(itemPrice),
                                discountMinor = CompanyCalculators.parseMajorToMinor(itemDiscount),
                                taxRateBps = ((itemTax.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceIn(0L, 5000L)
                            )
                            itemDesc = ""; itemPrice = ""; itemDiscount = "0"
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Line Item")
                }

                if (lines.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    lines.forEach { l ->
                        Text("• ${l.description} × ${l.quantity} (${CompanyCalculators.formatMinor(l.unitPriceMinor, sym, code)})", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (regime == TaxRegime.GST) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Inter-State (IGST)", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = interState, onCheckedChange = { interState = it })
                        }
                    }
                    Text("Subtotal: ${CompanyCalculators.formatMinor(totals.subtotalMinor, sym, code)}", style = MonoCodeSmall)
                    if (regime == TaxRegime.GST) {
                        if (interState) Text("IGST: ${CompanyCalculators.formatMinor(totals.igstMinor, sym, code)}", style = MonoCodeSmall)
                        else Text("CGST: ${CompanyCalculators.formatMinor(totals.cgstMinor, sym, code)} · SGST: ${CompanyCalculators.formatMinor(totals.sgstMinor, sym, code)}", style = MonoCodeSmall)
                    } else if (totals.taxMinor > 0L) {
                        Text("Tax: ${CompanyCalculators.formatMinor(totals.taxMinor, sym, code)}", style = MonoCodeSmall)
                    }
                    Text("Grand Total: ${CompanyCalculators.formatMinor(totals.grandTotalMinor, sym, code)}", style = MonoMetricMedium, color = MaterialTheme.colorScheme.primary)
                }

                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cust = selectedCustomer ?: return@Button
                    onIssue(cust, lines.toList(), interState, dueDate, notes, idemKey)
                },
                enabled = selectedCustomer != null && lines.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600)
            ) { Text("Issue") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
