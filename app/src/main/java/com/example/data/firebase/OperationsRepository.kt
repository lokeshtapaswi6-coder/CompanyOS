package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BillingCycle
import com.example.data.model.BusinessTask
import com.example.data.model.Company
import com.example.data.model.CompanySubscription
import com.example.data.model.CustomPlanQuote
import com.example.data.model.Customer
import com.example.data.model.Employee
import com.example.data.model.EmployeeCompensation
import com.example.data.model.Expense
import com.example.data.model.FinancialTransaction
import com.example.data.model.InventoryMovement
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveStatus
import com.example.data.model.LeaveType
import com.example.data.model.MovementType
import com.example.data.model.PayrollRun
import com.example.data.model.PayrollStatus
import com.example.data.model.Payslip
import com.example.data.model.PlanTier
import com.example.data.model.Product
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.TaxRegime
import com.example.domain.CompanyCalculators
import com.example.domain.CustomPlanInput
import com.example.domain.InvoiceLineDraft
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class OperationsRepository(
    private val db: FirebaseFirestore,
    private val companyRepo: CompanyRepository
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id)),
        CompanyRepository(context)
    )

    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    private fun companyRef(companyId: String) = db.collection("companies").document(companyId)

    private inline fun <reified T> observeSub(
        companyId: String,
        sub: String,
        crossinline queryBuilder: (Query) -> Query = { it },
        crossinline postProcess: (List<T>) -> List<T> = { it }
    ): Flow<List<T>> = flow {
        val uid = requireUid()
        val path = "companies/$companyId/$sub"
        val query = queryBuilder(companyRef(companyId).collection(sub))
        emitAll(
            query.snapshots()
                .map { snap ->
                    postProcess(snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    // ---- Observations (Spark Free-Tier Friendly: Scoped + Bounded) ----
    fun observeProducts(companyId: String) = observeSub<Product>(
        companyId, "products", { it.limit(200) },
        { list -> list.sortedBy { it.name.lowercase() } }
    )

    fun observeInventoryMovements(companyId: String) = observeSub<InventoryMovement>(
        companyId, "inventoryMovements", { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(120) }
    )

    fun observeCustomers(companyId: String) = observeSub<Customer>(
        companyId, "customers", { it.limit(200) },
        { list -> list.sortedBy { it.name.lowercase() } }
    )

    fun observeInvoices(companyId: String) = observeSub<Invoice>(
        companyId, "invoices", { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(150) }
    )

    suspend fun getInvoiceItems(companyId: String, invoiceId: String): Result<List<InvoiceItem>> {
        val path = "companies/$companyId/invoices/$invoiceId/items"
        return try {
            requireUid()
            val snap = companyRef(companyId).collection("invoices").document(invoiceId).collection("items").get().await()
            Result.success(snap.toObjects(InvoiceItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeExpenses(companyId: String) = observeSub<Expense>(
        companyId, "expenses", { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(150) }
    )

    fun observeTransactions(companyId: String) = observeSub<FinancialTransaction>(
        companyId, "transactions", { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(150) }
    )

    fun observeEmployees(companyId: String) = observeSub<Employee>(
        companyId, "employees", { it.limit(200) },
        { list -> list.sortedBy { it.fullName.lowercase() } }
    )

    fun observeMyEmployeeProfile(companyId: String, uid: String) = observeSub<Employee>(
        companyId, "employees", { it.whereEqualTo("linkedUid", uid).limit(1) }
    ).map { it.firstOrNull() }

    fun observeCompensations(companyId: String) = observeSub<EmployeeCompensation>(
        companyId, "employeeCompensation", { it.limit(200) }
    )

    fun observeAttendanceAll(companyId: String) = observeSub<AttendanceRecord>(
        companyId, "attendance", { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(150) }
    )

    fun observeAttendanceMine(companyId: String, uid: String) = observeSub<AttendanceRecord>(
        companyId, "attendance", { it.whereEqualTo("employeeUid", uid).limit(90) },
        { list -> list.sortedByDescending { it.dateKey } }
    )

    fun observeLeavesAll(companyId: String) = observeSub<LeaveRequest>(
        companyId, "leaves", { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(100) }
    )

    fun observeLeavesMine(companyId: String, uid: String) = observeSub<LeaveRequest>(
        companyId, "leaves", { it.whereEqualTo("employeeUid", uid).limit(60) },
        { list -> list.sortedByDescending { it.startDate } }
    )

    fun observePayrollRuns(companyId: String) = observeSub<PayrollRun>(
        companyId, "payrollRuns", { it.orderBy("periodKey", Query.Direction.DESCENDING).limit(60) }
    )

    fun observePayslipsAll(companyId: String) = observeSub<Payslip>(
        companyId, "payslips", { it.orderBy("periodKey", Query.Direction.DESCENDING).limit(150) }
    )

    fun observePayslipsMine(companyId: String, uid: String) = observeSub<Payslip>(
        companyId, "payslips", {
            it.whereEqualTo("employeeUid", uid).whereNotEqualTo("status", PayrollStatus.DRAFT.name).limit(60)
        },
        { list -> list.sortedByDescending { it.periodKey } }
    )

    fun observeTasksAll(companyId: String) = observeSub<BusinessTask>(
        companyId, "tasks", { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(150) }
    )

    fun observeTasksMine(companyId: String, uid: String) = observeSub<BusinessTask>(
        companyId, "tasks", { it.whereEqualTo("assigneeUid", uid).limit(100) },
        { list -> list.sortedBy { it.dueDate } }
    )

    fun observeNotifications(companyId: String, uid: String) = observeSub<AppNotification>(
        companyId, "notifications", { it.whereEqualTo("recipientUid", uid).limit(50) },
        { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }
    )

    fun observeSubscription(companyId: String): Flow<CompanySubscription?> = flow {
        val uid = requireUid()
        val path = "companies/$companyId/subscriptions/current"
        emitAll(
            companyRef(companyId).collection("subscriptions").document("current").snapshots()
                .map { it.toObject(CompanySubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeCustomQuotes(companyId: String) = observeSub<CustomPlanQuote>(
        companyId, "customPlanQuotes", { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(30) }
    )

    // ---- Inventory Mutations ----
    suspend fun saveProduct(
        companyId: String,
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        purchasePriceMinor: Long,
        sellingPriceMinor: Long,
        stockQuantity: Long,
        lowStockThreshold: Long,
        taxRateBps: Long,
        unit: String,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/$companyId/products"
        return try {
            val uid = requireUid()
            require(name.isNotBlank() && sku.isNotBlank()) { "Product name and SKU are required." }
            require(stockQuantity >= 0L && sellingPriceMinor >= 0L && purchasePriceMinor >= 0L) {
                "Prices and stock quantities must be zero or positive."
            }
            val col = companyRef(companyId).collection("products")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                val batch = db.batch()
                batch.set(
                    docRef,
                    mapOf(
                        "companyId" to companyId,
                        "name" to name.trim().take(140),
                        "sku" to sku.trim().uppercase().take(60),
                        "category" to category.trim().ifBlank { "General" }.take(80),
                        "purchasePriceMinor" to purchasePriceMinor,
                        "sellingPriceMinor" to sellingPriceMinor,
                        "stockQuantity" to stockQuantity,
                        "lowStockThreshold" to lowStockThreshold.coerceAtLeast(0L),
                        "taxRateBps" to taxRateBps.coerceIn(0L, 5000L),
                        "unit" to unit.trim().ifBlank { "pcs" }.take(30),
                        "status" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (stockQuantity > 0L) {
                    val mvRef = companyRef(companyId).collection("inventoryMovements").document()
                    batch.set(
                        mvRef,
                        mapOf(
                            "companyId" to companyId,
                            "productId" to docRef.id,
                            "productName" to name.trim().take(140),
                            "sku" to sku.trim().uppercase().take(60),
                            "movementType" to MovementType.RESTOCK.name,
                            "quantityDelta" to stockQuantity,
                            "previousQuantity" to 0L,
                            "newQuantity" to stockQuantity,
                            "reason" to "Opening stock",
                            "actorUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                companyRepo.logAudit(companyId, actorRole, "PRODUCT_CREATED", "PRODUCT", docRef.id, "Added product ${name.trim()} (${sku.trim().uppercase()})")
            } else {
                col.document(existingId).update(
                    mapOf(
                        "name" to name.trim().take(140),
                        "sku" to sku.trim().uppercase().take(60),
                        "category" to category.trim().ifBlank { "General" }.take(80),
                        "purchasePriceMinor" to purchasePriceMinor,
                        "sellingPriceMinor" to sellingPriceMinor,
                        "lowStockThreshold" to lowStockThreshold.coerceAtLeast(0L),
                        "taxRateBps" to taxRateBps.coerceIn(0L, 5000L),
                        "unit" to unit.trim().ifBlank { "pcs" }.take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                companyRepo.logAudit(companyId, actorRole, "PRODUCT_UPDATED", "PRODUCT", existingId, "Updated product ${name.trim()}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustStockAtomic(
        companyId: String,
        productId: String,
        type: MovementType,
        quantity: Long,
        reason: String,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/$companyId/products/$productId"
        return try {
            val uid = requireUid()
            require(quantity > 0L) { "Adjustment quantity must be greater than zero." }
            require(reason.isNotBlank()) { "Please enter a reason for the stock change." }
            val prodRef = companyRef(companyId).collection("products").document(productId)
            val mvRef = companyRef(companyId).collection("inventoryMovements").document()
            val delta = if (type.addsStock) quantity else -quantity

            db.runTransaction { tx ->
                val snap = tx.get(prodRef)
                val current = snap.getLong("stockQuantity") ?: 0L
                val updated = current + delta
                if (updated < 0L) {
                    throw IllegalStateException("Insufficient stock. Current available quantity is $current.")
                }
                tx.update(prodRef, mapOf("stockQuantity" to updated, "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    mvRef,
                    mapOf(
                        "companyId" to companyId,
                        "productId" to productId,
                        "productName" to (snap.getString("name") ?: ""),
                        "sku" to (snap.getString("sku") ?: ""),
                        "movementType" to type.name,
                        "quantityDelta" to delta,
                        "previousQuantity" to current,
                        "newQuantity" to updated,
                        "reason" to reason.trim().take(300),
                        "actorUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            companyRepo.logAudit(companyId, actorRole, "STOCK_ADJUSTED", "PRODUCT", productId, "${type.label}: $delta (${reason.trim()})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Customer & Billing Mutations ----
    suspend fun saveCustomer(
        companyId: String,
        name: String,
        businessName: String,
        email: String,
        phone: String,
        billingAddress: String,
        taxId: String,
        actorRole: String
    ): Result<String> {
        val path = "companies/$companyId/customers"
        return try {
            requireUid()
            require(name.isNotBlank()) { "Customer name is required." }
            val docRef = companyRef(companyId).collection("customers").document()
            docRef.set(
                mapOf(
                    "companyId" to companyId,
                    "name" to name.trim().take(120),
                    "businessName" to businessName.trim().take(140),
                    "email" to email.trim().take(200),
                    "phone" to phone.trim().take(40),
                    "billingAddress" to billingAddress.trim().take(300),
                    "taxId" to taxId.trim().take(60),
                    "totalBilledMinor" to 0L,
                    "outstandingMinor" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            companyRepo.logAudit(companyId, actorRole, "CUSTOMER_CREATED", "CUSTOMER", docRef.id, "Added customer ${name.trim()}")
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createInvoiceAtomic(
        company: Company,
        customer: Customer,
        lines: List<InvoiceLineDraft>,
        interStateGst: Boolean,
        dueDate: String,
        notes: String,
        idempotencyKey: String,
        actorRole: String
    ): Result<String> {
        val path = "companies/${company.id}/invoices"
        return try {
            val uid = requireUid()
            require(lines.isNotEmpty()) { "Add at least one line item." }
            val regime = TaxRegime.fromRaw(company.taxRegime)
            val totals = CompanyCalculators.calculateInvoiceTotals(lines, regime, interStateGst)
            val compRef = companyRef(company.id)
            val custRef = compRef.collection("customers").document(customer.id)
            val invRef = compRef.collection("invoices").document(idempotencyKey.take(64).ifBlank { "inv_${UUID.randomUUID().toString().replace("-", "").take(14)}" })
            val issueDate = todayKey()

            val invNumber = db.runTransaction { tx ->
                val existingInv = tx.get(invRef)
                if (existingInv.exists()) {
                    return@runTransaction existingInv.getString("invoiceNumber") ?: ""
                }
                val compSnap = tx.get(compRef)
                val nextNum = compSnap.getLong("nextInvoiceNumber") ?: 1L
                val prefix = compSnap.getString("invoicePrefix") ?: company.invoicePrefix
                val number = "$prefix-${nextNum.toString().padStart(4, '0')}"

                val custSnap = tx.get(custRef)
                val prevBilled = custSnap.getLong("totalBilledMinor") ?: 0L
                val prevOut = custSnap.getLong("outstandingMinor") ?: 0L

                tx.update(compRef, mapOf("nextInvoiceNumber" to nextNum + 1L, "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(
                    custRef,
                    mapOf(
                        "totalBilledMinor" to prevBilled + totals.grandTotalMinor,
                        "outstandingMinor" to prevOut + totals.grandTotalMinor,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    invRef,
                    mapOf(
                        "companyId" to company.id,
                        "invoiceNumber" to number,
                        "idempotencyKey" to invRef.id,
                        "customerId" to customer.id,
                        "customerName" to customer.name.take(140),
                        "customerTaxId" to customer.taxId.take(60),
                        "customerAddress" to customer.billingAddress.take(300),
                        "currencyCode" to company.currencyCode,
                        "taxRegime" to regime.name,
                        "interStateGst" to interStateGst,
                        "subtotalMinor" to totals.subtotalMinor,
                        "discountMinor" to totals.discountMinor,
                        "cgstMinor" to totals.cgstMinor,
                        "sgstMinor" to totals.sgstMinor,
                        "igstMinor" to totals.igstMinor,
                        "taxMinor" to totals.taxMinor,
                        "grandTotalMinor" to totals.grandTotalMinor,
                        "amountPaidMinor" to 0L,
                        "status" to InvoiceStatus.ISSUED.name,
                        "issueDate" to issueDate,
                        "dueDate" to dueDate.ifBlank { issueDate },
                        "notes" to notes.trim().take(600),
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                lines.forEachIndexed { idx, line ->
                    tx.set(
                        invRef.collection("items").document("item_${idx + 1}"),
                        mapOf(
                            "companyId" to company.id,
                            "productId" to line.productId.take(128),
                            "description" to line.description.trim().take(200),
                            "sku" to line.sku.trim().take(60),
                            "quantity" to line.quantity.coerceAtLeast(1L),
                            "unitPriceMinor" to line.unitPriceMinor.coerceAtLeast(0L),
                            "discountMinor" to line.discountMinor.coerceAtLeast(0L),
                            "taxRateBps" to line.taxRateBps.coerceIn(0L, 5000L),
                            "lineTotalMinor" to totals.lineTotalsMinor[idx]
                        )
                    )
                }
                number
            }.await()

            companyRepo.logAudit(company.id, actorRole, "INVOICE_ISSUED", "INVOICE", invRef.id, "Issued invoice $invNumber for ${customer.name}")
            Result.success(invNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Fast Walk-in / Counter Sale for general stores, kirana shops, medical stores, and retail.
     * Requires NO saved customer profile; optionally deducts stock atomically and logs instant Cash/UPI/Card payment.
     */
    suspend fun createQuickSaleAtomic(
        company: Company,
        lines: List<InvoiceLineDraft>,
        walkInLabel: String,
        paymentMethod: String,
        paidImmediately: Boolean,
        interStateGst: Boolean,
        deductStock: Boolean,
        notes: String,
        idempotencyKey: String,
        actorRole: String
    ): Result<String> {
        val path = "companies/${company.id}/invoices"
        return try {
            val uid = requireUid()
            require(lines.isNotEmpty()) { "Add at least one item to bill." }
            val regime = TaxRegime.fromRaw(company.taxRegime)
            val totals = CompanyCalculators.calculateInvoiceTotals(lines, regime, interStateGst)
            val compRef = companyRef(company.id)
            val invRef = compRef.collection("invoices").document(
                idempotencyKey.take(64).ifBlank { "pos_${UUID.randomUUID().toString().replace("-", "").take(14)}" }
            )
            val txRef = compRef.collection("transactions").document()
            val issueDate = todayKey()
            val customerLabel = walkInLabel.trim().ifBlank { "Walk-in Customer" }.take(140)
            val status = if (paidImmediately) InvoiceStatus.PAID.name else InvoiceStatus.ISSUED.name
            val paidMinor = if (paidImmediately) totals.grandTotalMinor else 0L

            // Aggregate quantities per linked productId for stock check/deduction
            val qtyByProduct = if (deductStock) {
                lines.filter { it.productId.isNotBlank() }
                    .groupBy { it.productId }
                    .mapValues { (_, list) -> list.sumOf { it.quantity.coerceAtLeast(1L) } }
            } else {
                emptyMap()
            }

            val invNumber = db.runTransaction { tx ->
                // 1. ALL reads first (Firestore transaction invariant)
                val existingInv = tx.get(invRef)
                if (existingInv.exists()) {
                    return@runTransaction existingInv.getString("invoiceNumber") ?: ""
                }
                val compSnap = tx.get(compRef)
                val productSnaps = qtyByProduct.keys.associateWith { pid ->
                    tx.get(compRef.collection("products").document(pid))
                }

                // Validate stock availability before mutating anything
                val stockUpdates = mutableListOf<Triple<String, Long, Long>>() // id, prev, new
                for ((pid, deductQty) in qtyByProduct) {
                    val pSnap = productSnaps[pid] ?: continue
                    if (!pSnap.exists()) continue
                    val prev = pSnap.getLong("stockQuantity") ?: 0L
                    if (deductQty > prev) {
                        val pName = pSnap.getString("name") ?: "item"
                        throw IllegalStateException("Not enough stock for $pName (available: $prev, needed: $deductQty).")
                    }
                    stockUpdates += Triple(pid, prev, prev - deductQty)
                }

                val nextNum = compSnap.getLong("nextInvoiceNumber") ?: 1L
                val prefix = compSnap.getString("invoicePrefix") ?: company.invoicePrefix
                val number = "$prefix-${nextNum.toString().padStart(4, '0')}"

                // 2. ALL writes
                tx.update(compRef, mapOf("nextInvoiceNumber" to nextNum + 1L, "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    invRef,
                    mapOf(
                        "companyId" to company.id,
                        "invoiceNumber" to number,
                        "idempotencyKey" to invRef.id,
                        "customerId" to CompanyCalculators.WALK_IN_CUSTOMER_ID,
                        "customerName" to customerLabel,
                        "customerTaxId" to "",
                        "customerAddress" to "",
                        "currencyCode" to company.currencyCode,
                        "taxRegime" to regime.name,
                        "interStateGst" to interStateGst,
                        "subtotalMinor" to totals.subtotalMinor,
                        "discountMinor" to totals.discountMinor,
                        "cgstMinor" to totals.cgstMinor,
                        "sgstMinor" to totals.sgstMinor,
                        "igstMinor" to totals.igstMinor,
                        "taxMinor" to totals.taxMinor,
                        "grandTotalMinor" to totals.grandTotalMinor,
                        "amountPaidMinor" to paidMinor,
                        "status" to status,
                        "issueDate" to issueDate,
                        "dueDate" to issueDate,
                        "notes" to listOf("Walk-in POS · $paymentMethod", notes.trim()).filter { it.isNotBlank() }.joinToString(" · ").take(600),
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                lines.forEachIndexed { idx, line ->
                    tx.set(
                        invRef.collection("items").document("item_${idx + 1}"),
                        mapOf(
                            "companyId" to company.id,
                            "productId" to line.productId.take(128),
                            "description" to line.description.trim().ifBlank { "Item" }.take(200),
                            "sku" to line.sku.trim().take(60),
                            "quantity" to line.quantity.coerceAtLeast(1L),
                            "unitPriceMinor" to line.unitPriceMinor.coerceAtLeast(0L),
                            "discountMinor" to line.discountMinor.coerceAtLeast(0L),
                            "taxRateBps" to line.taxRateBps.coerceIn(0L, 5000L),
                            "lineTotalMinor" to totals.lineTotalsMinor[idx]
                        )
                    )
                }
                for ((pid, prev, updated) in stockUpdates) {
                    val pSnap = productSnaps[pid]!!
                    tx.update(compRef.collection("products").document(pid), mapOf("stockQuantity" to updated, "updatedAt" to FieldValue.serverTimestamp()))
                    tx.set(
                        compRef.collection("inventoryMovements").document(),
                        mapOf(
                            "companyId" to company.id,
                            "productId" to pid,
                            "productName" to pSnap.getString("name").orEmpty().trim().ifBlank { "Item" }.take(140),
                            "sku" to pSnap.getString("sku").orEmpty().trim().ifBlank { "SKU" }.take(60),
                            "movementType" to MovementType.SALE.name,
                            "quantityDelta" to (updated - prev),
                            "previousQuantity" to prev,
                            "newQuantity" to updated,
                            "reason" to "Counter sale $number",
                            "actorUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (paidImmediately) {
                    tx.set(
                        txRef,
                        mapOf(
                            "companyId" to company.id,
                            "transactionType" to "PAYMENT_RECEIVED",
                            "referenceType" to "INVOICE",
                            "referenceId" to invRef.id,
                            "summary" to "Counter sale $number ($paymentMethod · $customerLabel)",
                            "amountMinor" to totals.grandTotalMinor,
                            "currencyCode" to company.currencyCode,
                            "actorUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                number
            }.await()

            companyRepo.logAudit(
                company.id, actorRole, "QUICK_SALE_CREATED", "INVOICE", invRef.id,
                "Walk-in bill $invNumber ($paymentMethod, ${if (paidImmediately) "PAID" else "DUE"})"
            )
            Result.success(invNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordInvoicePayment(
        companyId: String,
        invoice: Invoice,
        paymentMinor: Long,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/$companyId/invoices/${invoice.id}"
        return try {
            val uid = requireUid()
            require(paymentMinor > 0L) { "Payment amount must be greater than zero." }
            val compRef = companyRef(companyId)
            val invRef = compRef.collection("invoices").document(invoice.id)
            val isWalkIn = invoice.customerId == CompanyCalculators.WALK_IN_CUSTOMER_ID
            val custRef = if (isWalkIn) null else compRef.collection("customers").document(invoice.customerId)
            val txRef = compRef.collection("transactions").document()

            db.runTransaction { tx ->
                val snap = tx.get(invRef)
                val custSnap = custRef?.let { tx.get(it) }
                val status = snap.getString("status") ?: InvoiceStatus.ISSUED.name
                if (status == InvoiceStatus.VOID.name || status == InvoiceStatus.PAID.name) {
                    throw IllegalStateException("Invoice is already locked ($status).")
                }
                val grand = snap.getLong("grandTotalMinor") ?: 0L
                val paid = snap.getLong("amountPaidMinor") ?: 0L
                val remaining = (grand - paid).coerceAtLeast(0L)
                if (paymentMinor > remaining) {
                    throw IllegalStateException("Payment exceeds outstanding balance.")
                }
                val newPaid = paid + paymentMinor
                val newStatus = if (newPaid >= grand) InvoiceStatus.PAID.name else InvoiceStatus.PARTIALLY_PAID.name
                tx.update(
                    invRef,
                    mapOf(
                        "amountPaidMinor" to newPaid,
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (custRef != null && custSnap != null && custSnap.exists()) {
                    val prevOut = custSnap.getLong("outstandingMinor") ?: 0L
                    tx.update(
                        custRef,
                        mapOf(
                            "outstandingMinor" to (prevOut - paymentMinor).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.set(
                    txRef,
                    mapOf(
                        "companyId" to companyId,
                        "transactionType" to "PAYMENT_RECEIVED",
                        "referenceType" to "INVOICE",
                        "referenceId" to invoice.id,
                        "summary" to "Payment for ${invoice.invoiceNumber} (${invoice.customerName})",
                        "amountMinor" to paymentMinor,
                        "currencyCode" to invoice.currencyCode,
                        "actorUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            companyRepo.logAudit(companyId, actorRole, "PAYMENT_RECORDED", "INVOICE", invoice.id, "Recorded payment on ${invoice.invoiceNumber}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun voidInvoice(companyId: String, invoice: Invoice, actorRole: String): Result<Unit> {
        val path = "companies/$companyId/invoices/${invoice.id}"
        return try {
            requireUid()
            val compRef = companyRef(companyId)
            val invRef = compRef.collection("invoices").document(invoice.id)
            val isWalkIn = invoice.customerId == CompanyCalculators.WALK_IN_CUSTOMER_ID
            val custRef = if (isWalkIn) null else compRef.collection("customers").document(invoice.customerId)
            db.runTransaction { tx ->
                val snap = tx.get(invRef)
                val custSnap = custRef?.let { tx.get(it) }
                val status = snap.getString("status") ?: ""
                if (status == InvoiceStatus.VOID.name || status == InvoiceStatus.PAID.name) {
                    throw IllegalStateException("Cannot void an invoice in status $status.")
                }
                val grand = snap.getLong("grandTotalMinor") ?: 0L
                val paid = snap.getLong("amountPaidMinor") ?: 0L
                val unpaid = (grand - paid).coerceAtLeast(0L)
                tx.update(invRef, mapOf("status" to InvoiceStatus.VOID.name, "updatedAt" to FieldValue.serverTimestamp()))
                if (custRef != null && custSnap != null && custSnap.exists()) {
                    val prevOut = custSnap.getLong("outstandingMinor") ?: 0L
                    tx.update(custRef, mapOf("outstandingMinor" to (prevOut - unpaid).coerceAtLeast(0L), "updatedAt" to FieldValue.serverTimestamp()))
                }
            }.await()
            companyRepo.logAudit(companyId, actorRole, "INVOICE_VOIDED", "INVOICE", invoice.id, "Voided invoice ${invoice.invoiceNumber}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Finance / Expenses ----
    suspend fun recordExpense(
        company: Company,
        category: String,
        vendor: String,
        amountMinor: Long,
        taxMinor: Long,
        paymentMethod: String,
        expenseDate: String,
        notes: String,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/${company.id}/expenses"
        return try {
            val uid = requireUid()
            require(vendor.isNotBlank() && amountMinor > 0L) { "Vendor and positive amount required." }
            val compRef = companyRef(company.id)
            val expRef = compRef.collection("expenses").document()
            val txRef = compRef.collection("transactions").document()
            val batch = db.batch()
            batch.set(
                expRef,
                mapOf(
                    "companyId" to company.id,
                    "category" to category.trim().ifBlank { "Operations" }.take(80),
                    "vendor" to vendor.trim().take(120),
                    "amountMinor" to amountMinor,
                    "taxMinor" to taxMinor.coerceAtLeast(0L),
                    "currencyCode" to company.currencyCode,
                    "paymentMethod" to paymentMethod.trim().ifBlank { "Bank Transfer" }.take(40),
                    "expenseDate" to expenseDate.ifBlank { todayKey() },
                    "status" to "PAID",
                    "notes" to notes.trim().take(500),
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "companyId" to company.id,
                    "transactionType" to "EXPENSE",
                    "referenceType" to "EXPENSE",
                    "referenceId" to expRef.id,
                    "summary" to "$category — ${vendor.trim()}",
                    "amountMinor" to amountMinor,
                    "currencyCode" to company.currencyCode,
                    "actorUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            companyRepo.logAudit(company.id, actorRole, "EXPENSE_RECORDED", "EXPENSE", expRef.id, "Recorded expense for ${vendor.trim()}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ---- Employees & Confidential Compensation ----
    suspend fun saveEmployee(
        company: Company,
        existingId: String?,
        employeeCode: String,
        fullName: String,
        email: String,
        phone: String,
        designation: String,
        department: String,
        joiningDate: String,
        employmentStatus: String,
        linkedUid: String,
        actorRole: String
    ): Result<String> {
        val path = "companies/${company.id}/employees"
        return try {
            requireUid()
            require(fullName.isNotBlank() && email.isNotBlank()) { "Name and email are required." }
            val col = companyRef(company.id).collection("employees")
            val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            if (existingId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "companyId" to company.id,
                        "employeeCode" to employeeCode.trim().ifBlank { "EMP-${(100..999).random()}" }.take(40),
                        "fullName" to fullName.trim().take(120),
                        "email" to email.trim().take(200),
                        "phone" to phone.trim().take(40),
                        "designation" to designation.trim().ifBlank { "Associate" }.take(100),
                        "department" to department.trim().ifBlank { "General" }.take(100),
                        "joiningDate" to joiningDate.ifBlank { todayKey() },
                        "employmentStatus" to employmentStatus.ifBlank { "ACTIVE" },
                        "linkedUid" to linkedUid.trim().take(128),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                companyRepo.logAudit(company.id, actorRole, "EMPLOYEE_ADDED", "EMPLOYEE", docRef.id, "Added employee ${fullName.trim()}")
            } else {
                docRef.update(
                    mapOf(
                        "fullName" to fullName.trim().take(120),
                        "email" to email.trim().take(200),
                        "phone" to phone.trim().take(40),
                        "designation" to designation.trim().ifBlank { "Associate" }.take(100),
                        "department" to department.trim().ifBlank { "General" }.take(100),
                        "employmentStatus" to employmentStatus.ifBlank { "ACTIVE" },
                        "linkedUid" to linkedUid.trim().take(128),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                companyRepo.logAudit(company.id, actorRole, "EMPLOYEE_UPDATED", "EMPLOYEE", docRef.id, "Updated employee ${fullName.trim()} ($employmentStatus)")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCompensation(
        company: Company,
        employeeId: String,
        baseSalaryMinor: Long,
        allowancesMinor: Long,
        deductionsMinor: Long,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/${company.id}/employeeCompensation/$employeeId"
        return try {
            requireUid()
            val ref = companyRef(company.id).collection("employeeCompensation").document(employeeId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "companyId" to company.id,
                        "employeeId" to employeeId,
                        "baseSalaryMinor" to baseSalaryMinor.coerceAtLeast(0L),
                        "allowancesMinor" to allowancesMinor.coerceAtLeast(0L),
                        "deductionsMinor" to deductionsMinor.coerceAtLeast(0L),
                        "payFrequency" to "MONTHLY",
                        "currencyCode" to company.currencyCode,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "baseSalaryMinor" to baseSalaryMinor.coerceAtLeast(0L),
                        "allowancesMinor" to allowancesMinor.coerceAtLeast(0L),
                        "deductionsMinor" to deductionsMinor.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            companyRepo.logAudit(company.id, actorRole, "COMPENSATION_UPDATED", "EMPLOYEE", employeeId, "Updated salary structure")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- Attendance & Leaves (Shared Employee Portal & Admin) ----
    suspend fun checkInAttendance(
        companyId: String,
        employeeId: String,
        employeeName: String,
        status: AttendanceStatus = AttendanceStatus.PRESENT,
        notes: String = ""
    ): Result<Unit> {
        val dateKey = todayKey()
        val recId = "${employeeId.ifBlank { requireUid() }}_$dateKey"
        val path = "companies/$companyId/attendance/$recId"
        return try {
            val uid = requireUid()
            val ref = companyRef(companyId).collection("attendance").document(recId)
            val existing = ref.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("Already checked in for $dateKey."))
            }
            ref.set(
                mapOf(
                    "companyId" to companyId,
                    "employeeId" to employeeId.ifBlank { uid },
                    "employeeUid" to uid,
                    "employeeName" to employeeName.ifBlank { "Staff Member" }.take(120),
                    "dateKey" to dateKey,
                    "status" to status.name,
                    "checkInTime" to nowTime(),
                    "checkOutTime" to "",
                    "totalMinutes" to 0L,
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun checkOutAttendance(companyId: String, recordId: String, totalMinutes: Long): Result<Unit> {
        val path = "companies/$companyId/attendance/$recordId"
        return try {
            requireUid()
            companyRef(companyId).collection("attendance").document(recordId).update(
                mapOf(
                    "checkOutTime" to nowTime(),
                    "totalMinutes" to totalMinutes.coerceIn(0L, 1440L),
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

    suspend fun submitLeaveRequest(
        companyId: String,
        employeeId: String,
        employeeName: String,
        type: LeaveType,
        startDate: String,
        endDate: String,
        reason: String
    ): Result<Unit> {
        val path = "companies/$companyId/leaves"
        return try {
            val uid = requireUid()
            require(reason.isNotBlank() && startDate.isNotBlank() && endDate.isNotBlank()) {
                "Dates and reason are required."
            }
            companyRef(companyId).collection("leaves").document().set(
                mapOf(
                    "companyId" to companyId,
                    "employeeId" to employeeId.ifBlank { uid },
                    "employeeUid" to uid,
                    "employeeName" to employeeName.ifBlank { "Employee" }.take(120),
                    "leaveType" to type.name,
                    "startDate" to startDate.trim().take(20),
                    "endDate" to endDate.trim().take(20),
                    "reason" to reason.trim().take(500),
                    "status" to LeaveStatus.PENDING.name,
                    "reviewerUid" to "",
                    "reviewNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelOwnLeave(companyId: String, leaveId: String): Result<Unit> {
        val path = "companies/$companyId/leaves/$leaveId"
        return try {
            requireUid()
            companyRef(companyId).collection("leaves").document(leaveId).update(
                mapOf("status" to LeaveStatus.CANCELLED.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewLeave(
        companyId: String,
        leaveId: String,
        decision: LeaveStatus,
        note: String,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/$companyId/leaves/$leaveId"
        return try {
            val uid = requireUid()
            require(decision == LeaveStatus.APPROVED || decision == LeaveStatus.REJECTED)
            companyRef(companyId).collection("leaves").document(leaveId).update(
                mapOf(
                    "status" to decision.name,
                    "reviewerUid" to uid,
                    "reviewNote" to note.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            companyRepo.logAudit(companyId, actorRole, "LEAVE_${decision.name}", "LEAVE", leaveId, "${decision.label} leave request")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Payroll Runs & Payslips ----
    suspend fun generatePayrollRun(
        company: Company,
        periodKey: String,
        employees: List<Employee>,
        compensations: List<EmployeeCompensation>,
        actorRole: String
    ): Result<Unit> {
        val cleanPeriod = periodKey.trim().filter { it.isDigit() || it == '-' }.take(12)
        val path = "companies/${company.id}/payrollRuns/$cleanPeriod"
        return try {
            val uid = requireUid()
            require(cleanPeriod.length >= 7) { "Use period format YYYY-MM." }
            val runRef = companyRef(company.id).collection("payrollRuns").document(cleanPeriod)
            val existing = runRef.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("Payroll run for $cleanPeriod already exists."))
            }
            val compMap = compensations.associateBy { it.employeeId }
            val active = employees.filter { it.employmentStatus != "INACTIVE" }
            if (active.isEmpty()) return Result.failure(IllegalStateException("Add active employees first."))

            var totalGross = 0L
            var totalDed = 0L
            var totalNet = 0L
            val batch = db.batch()
            for (emp in active) {
                val c = compMap[emp.id] ?: continue
                val gross = c.baseSalaryMinor + c.allowancesMinor
                val net = (gross - c.deductionsMinor).coerceAtLeast(0L)
                totalGross += gross
                totalDed += c.deductionsMinor
                totalNet += net
                val slipId = "${cleanPeriod}_${emp.id}"
                batch.set(
                    companyRef(company.id).collection("payslips").document(slipId),
                    mapOf(
                        "companyId" to company.id,
                        "payrollRunId" to cleanPeriod,
                        "periodKey" to cleanPeriod,
                        "employeeId" to emp.id,
                        "employeeUid" to emp.linkedUid.ifBlank { emp.id },
                        "employeeName" to emp.fullName,
                        "baseSalaryMinor" to c.baseSalaryMinor,
                        "allowancesMinor" to c.allowancesMinor,
                        "deductionsMinor" to c.deductionsMinor,
                        "netPayMinor" to net,
                        "currencyCode" to company.currencyCode,
                        "status" to PayrollStatus.DRAFT.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (totalGross == 0L) {
                return Result.failure(IllegalStateException("Configure salary structures for employees before running payroll."))
            }
            batch.set(
                runRef,
                mapOf(
                    "companyId" to company.id,
                    "periodKey" to cleanPeriod,
                    "employeeCount" to active.count { compMap.containsKey(it.id) }.toLong(),
                    "totalGrossMinor" to totalGross,
                    "totalDeductionsMinor" to totalDed,
                    "totalNetMinor" to totalNet,
                    "currencyCode" to company.currencyCode,
                    "status" to PayrollStatus.DRAFT.name,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            companyRepo.logAudit(company.id, actorRole, "PAYROLL_CREATED", "PAYROLL", cleanPeriod, "Generated draft payroll for $cleanPeriod")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun advancePayrollStatus(
        company: Company,
        run: PayrollRun,
        target: PayrollStatus,
        payslips: List<Payslip>,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/${company.id}/payrollRuns/${run.id}"
        return try {
            val uid = requireUid()
            val batch = db.batch()
            batch.update(
                companyRef(company.id).collection("payrollRuns").document(run.id),
                mapOf("status" to target.name, "updatedAt" to FieldValue.serverTimestamp())
            )
            payslips.filter { it.payrollRunId == run.id }.forEach { slip ->
                batch.update(
                    companyRef(company.id).collection("payslips").document(slip.id),
                    mapOf("status" to target.name, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            if (target == PayrollStatus.PAID) {
                batch.set(
                    companyRef(company.id).collection("transactions").document(),
                    mapOf(
                        "companyId" to company.id,
                        "transactionType" to "PAYROLL_PAYOUT",
                        "referenceType" to "PAYROLL",
                        "referenceId" to run.id,
                        "summary" to "Payroll payout for ${run.periodKey}",
                        "amountMinor" to run.totalNetMinor,
                        "currencyCode" to company.currencyCode,
                        "actorUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            companyRepo.logAudit(company.id, actorRole, "PAYROLL_${target.name}", "PAYROLL", run.id, "Marked payroll ${run.periodKey} as ${target.label}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Tasks ----
    suspend fun createTask(
        companyId: String,
        title: String,
        description: String,
        assigneeEmployeeId: String,
        assigneeUid: String,
        assigneeName: String,
        priority: TaskPriority,
        dueDate: String,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/$companyId/tasks"
        return try {
            val uid = requireUid()
            require(title.isNotBlank()) { "Task title is required." }
            val resolvedUid = assigneeUid.ifBlank { uid }
            val ref = companyRef(companyId).collection("tasks").document()
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "companyId" to companyId,
                    "title" to title.trim().take(160),
                    "description" to description.trim().take(1000),
                    "assigneeEmployeeId" to assigneeEmployeeId.take(128),
                    "assigneeUid" to resolvedUid,
                    "assigneeName" to assigneeName.ifBlank { "Team Member" }.take(120),
                    "creatorUid" to uid,
                    "priority" to priority.name,
                    "dueDate" to dueDate.ifBlank { todayKey() },
                    "status" to TaskStatus.TODO.name,
                    "employeeNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                companyRef(companyId).collection("notifications").document(),
                mapOf(
                    "companyId" to companyId,
                    "recipientUid" to resolvedUid,
                    "senderUid" to uid,
                    "title" to "New task assigned",
                    "message" to title.trim().take(480),
                    "category" to "TASK",
                    "status" to "UNREAD",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            companyRepo.logAudit(companyId, actorRole, "TASK_CREATED", "TASK", ref.id, "Assigned task '${title.trim()}' to $assigneeName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskEmployeeStatus(
        companyId: String,
        taskId: String,
        status: TaskStatus,
        note: String
    ): Result<Unit> {
        val path = "companies/$companyId/tasks/$taskId"
        return try {
            requireUid()
            companyRef(companyId).collection("tasks").document(taskId).update(
                mapOf(
                    "status" to status.name,
                    "employeeNote" to note.trim().take(500),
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

    suspend fun markNotificationRead(companyId: String, notificationId: String): Result<Unit> {
        val path = "companies/$companyId/notifications/$notificationId"
        return try {
            requireUid()
            companyRef(companyId).collection("notifications").document(notificationId).update(
                mapOf("status" to "READ", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Subscription & Dynamic Usage-Based Custom Plan Quotes (Deferred Gateway) ----
    suspend fun selectFixedPlan(
        company: Company,
        tier: PlanTier,
        cycle: BillingCycle,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/${company.id}/subscriptions/current"
        return try {
            requireUid()
            val spec = CompanyCalculators.fixedPlans.first { it.tier == tier }
            val price = if (cycle == BillingCycle.ANNUAL) spec.annualMonthlyPriceMinor * 12L else spec.monthlyPriceMinor
            val batch = db.batch()
            batch.update(
                companyRef(company.id).collection("subscriptions").document("current"),
                mapOf(
                    "planTier" to tier.name,
                    "billingCycle" to cycle.name,
                    "maxEmployees" to spec.maxEmployees,
                    "maxProducts" to spec.maxProducts,
                    "maxBranches" to spec.maxBranches,
                    "maxMonthlyInvoices" to spec.maxMonthlyInvoices,
                    "maxWorkspaces" to spec.maxWorkspaces,
                    "estimatedPriceMinor" to price,
                    "currencyCode" to "USD",
                    "paymentGatewayStatus" to "NOT_CONFIGURED_DEFERRED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                companyRef(company.id),
                mapOf("planTier" to tier.name, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            companyRepo.logAudit(company.id, actorRole, "PLAN_UPDATED", "SUBSCRIPTION", "current", "Selected ${tier.label} (${cycle.label}, payment deferred)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCustomPlanQuote(
        company: Company,
        input: CustomPlanInput,
        submitAsRequest: Boolean,
        notes: String,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/${company.id}/customPlanQuotes"
        return try {
            val uid = requireUid()
            val estimate = CompanyCalculators.calculateCustomPlan(input)
            val status = if (submitAsRequest) "QUOTE_REQUESTED" else "DRAFT"
            val qRef = companyRef(company.id).collection("customPlanQuotes").document()
            val batch = db.batch()
            batch.set(
                qRef,
                mapOf(
                    "companyId" to company.id,
                    "requestedByUid" to uid,
                    "employeeCount" to input.employeeCount,
                    "skuCapacity" to input.skuCapacity,
                    "branchCount" to input.branchCount,
                    "monthlyInvoiceVolume" to input.monthlyInvoiceVolume,
                    "workspaceCount" to input.workspaceCount,
                    "extendedAuditRetention" to input.extendedAuditRetention,
                    "multiLevelApprovals" to input.multiLevelApprovals,
                    "customRoleTemplates" to input.customRoleTemplates,
                    "billingCycle" to input.billingCycle.name,
                    "currencyCode" to "USD",
                    "estimatedMonthlyMinor" to estimate.netMonthlyMinor,
                    "estimatedAnnualMinor" to estimate.netAnnualMinor,
                    "discountPercent" to (estimate.volumeDiscountPercent + estimate.annualDiscountPercent).coerceAtMost(50L),
                    "status" to status,
                    "notes" to notes.trim().take(600),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (submitAsRequest) {
                batch.update(
                    companyRef(company.id).collection("subscriptions").document("current"),
                    mapOf(
                        "planTier" to PlanTier.CUSTOM.name,
                        "billingCycle" to input.billingCycle.name,
                        "maxEmployees" to input.employeeCount,
                        "maxProducts" to input.skuCapacity,
                        "maxBranches" to input.branchCount,
                        "maxMonthlyInvoices" to input.monthlyInvoiceVolume,
                        "maxWorkspaces" to input.workspaceCount,
                        "estimatedPriceMinor" to if (input.billingCycle == BillingCycle.ANNUAL) estimate.netAnnualMinor else estimate.netMonthlyMinor,
                        "currencyCode" to "USD",
                        "paymentGatewayStatus" to "NOT_CONFIGURED_DEFERRED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    companyRef(company.id),
                    mapOf("planTier" to PlanTier.CUSTOM.name, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            companyRepo.logAudit(
                company.id, actorRole,
                if (submitAsRequest) "CUSTOM_QUOTE_REQUESTED" else "CUSTOM_QUOTE_DRAFT",
                "SUBSCRIPTION", qRef.id,
                "Usage-based custom plan: ${input.employeeCount} staff, ${input.skuCapacity} SKUs"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        fun currentPeriodKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        fun nowTime(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())
    }
}
