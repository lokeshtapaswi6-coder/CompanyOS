package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CompanyRole(val label: String) {
    OWNER("Owner"),
    ADMINISTRATOR("Administrator"),
    MANAGER("Manager"),
    EMPLOYEE("Employee");

    companion object {
        fun fromRaw(raw: String?): CompanyRole =
            entries.firstOrNull { it.name == raw } ?: EMPLOYEE
    }
}

enum class OperatingMode(val label: String, val summary: String) {
    RETAIL_POS("General Store / Counter POS", "Fast walk-in bills for kirana, medical & retail shops — no customer required"),
    COMMERCE("Commerce & Inventory", "Prioritizes stock, SKU alerts, sales, and GST/tax billing"),
    SERVICES("Services & Billing", "Prioritizes clients, invoicing, tasks, and staff time"),
    BALANCED("Balanced Enterprise", "Full visibility across finance, inventory, HR, and operations"),
    MANUFACTURING("Production & Distribution", "Multi-stage stock movements, orders, and workforce tracking");

    companion object {
        fun fromRaw(raw: String?): OperatingMode =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

enum class TaxRegime(val label: String) {
    GST("GST (CGST/SGST/IGST)"),
    SALES_TAX("Sales Tax"),
    VAT("VAT"),
    NONE("No Tax / Exempt");

    companion object {
        fun fromRaw(raw: String?): TaxRegime =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class PlanTier(val label: String) {
    FREE("Free"),
    PRO("Pro"),
    PREMIUM("Premium"),
    CUSTOM("Custom Enterprise");

    companion object {
        fun fromRaw(raw: String?): PlanTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class BillingCycle(val label: String) {
    MONTHLY("Monthly"),
    ANNUAL("Annual");

    companion object {
        fun fromRaw(raw: String?): BillingCycle =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class InvoiceStatus(val label: String) {
    DRAFT("Draft"),
    ISSUED("Issued"),
    PARTIALLY_PAID("Partially Paid"),
    PAID("Paid"),
    OVERDUE("Overdue"),
    VOID("Void");

    companion object {
        fun fromRaw(raw: String?): InvoiceStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TaskStatus(val label: String) {
    TODO("To Do"),
    IN_PROGRESS("In Progress"),
    BLOCKED("Blocked"),
    DONE("Done");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: TODO
    }
}

enum class LeaveType(val label: String) {
    CASUAL("Casual"),
    SICK("Sick"),
    EARNED("Earned"),
    UNPAID("Unpaid");

    companion object {
        fun fromRaw(raw: String?): LeaveType =
            entries.firstOrNull { it.name == raw } ?: CASUAL
    }
}

enum class LeaveStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): LeaveStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    HALF_DAY("Half Day"),
    ABSENT("Absent"),
    REMOTE("Remote");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

enum class MovementType(val label: String, val addsStock: Boolean) {
    RESTOCK("Restock", true),
    SALE("Sale", false),
    ADJUSTMENT_IN("Adjustment (+)", true),
    ADJUSTMENT_OUT("Adjustment (-)", false),
    RETURN("Customer Return", true);

    companion object {
        fun fromRaw(raw: String?): MovementType =
            entries.firstOrNull { it.name == raw } ?: ADJUSTMENT_IN
    }
}

enum class PayrollStatus(val label: String) {
    DRAFT("Draft"),
    APPROVED("Approved"),
    PAID("Paid");

    companion object {
        fun fromRaw(raw: String?): PayrollStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val lastActiveCompanyId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompanyLink(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val companyName: String = "",
    val category: String = "",
    val operatingMode: String = OperatingMode.BALANCED.name,
    val role: String = CompanyRole.OWNER.name,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Company(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val legalName: String = "",
    val category: String = "",
    val operatingMode: String = OperatingMode.BALANCED.name,
    val contactEmail: String = "",
    val contactPhone: String = "",
    val address: String = "",
    val taxId: String = "",
    val currencyCode: String = "INR",
    val currencySymbol: String = "₹",
    val taxRegime: String = TaxRegime.GST.name,
    val defaultTaxRateBps: Long = 1800L,
    val fiscalYearStartMonth: Long = 4L,
    val invoicePrefix: String = "INV",
    val nextInvoiceNumber: Long = 1L,
    val planTier: String = PlanTier.FREE.name,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Membership(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = CompanyRole.EMPLOYEE.name,
    val employeeId: String = "",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoleConfig(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val roleKey: String = CompanyRole.EMPLOYEE.name,
    val label: String = "",
    val financialDataRead: Boolean = false,
    val financialDataWrite: Boolean = false,
    val employeesRead: Boolean = false,
    val employeesWrite: Boolean = false,
    val payrollRead: Boolean = false,
    val payrollWrite: Boolean = false,
    val inventoryRead: Boolean = false,
    val inventoryWrite: Boolean = false,
    val invoicesRead: Boolean = false,
    val invoicesWrite: Boolean = false,
    val reportsRead: Boolean = false,
    val settingsWrite: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompanySubscription(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val planTier: String = PlanTier.FREE.name,
    val billingCycle: String = BillingCycle.MONTHLY.name,
    val maxEmployees: Long = 5L,
    val maxProducts: Long = 100L,
    val maxBranches: Long = 1L,
    val maxMonthlyInvoices: Long = 50L,
    val maxWorkspaces: Long = 1L,
    val estimatedPriceMinor: Long = 0L,
    val currencyCode: String = "INR",
    val paymentGatewayStatus: String = "NOT_CONFIGURED_DEFERRED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomPlanQuote(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val requestedByUid: String = "",
    val employeeCount: Long = 50L,
    val skuCapacity: Long = 5000L,
    val branchCount: Long = 3L,
    val monthlyInvoiceVolume: Long = 1000L,
    val workspaceCount: Long = 2L,
    val extendedAuditRetention: Boolean = false,
    val multiLevelApprovals: Boolean = false,
    val customRoleTemplates: Boolean = false,
    val billingCycle: String = BillingCycle.MONTHLY.name,
    val currencyCode: String = "INR",
    val estimatedMonthlyMinor: Long = 0L,
    val estimatedAnnualMinor: Long = 0L,
    val discountPercent: Long = 0L,
    val status: String = "DRAFT",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val employeeCode: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val designation: String = "",
    val department: String = "",
    val joiningDate: String = "",
    val employmentStatus: String = "ACTIVE",
    val linkedUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmployeeCompensation(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val employeeId: String = "",
    val baseSalaryMinor: Long = 0L,
    val allowancesMinor: Long = 0L,
    val deductionsMinor: Long = 0L,
    val payFrequency: String = "MONTHLY",
    val currencyCode: String = "INR",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val employeeId: String = "",
    val employeeUid: String = "",
    val employeeName: String = "",
    val dateKey: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val checkInTime: String = "",
    val checkOutTime: String = "",
    val totalMinutes: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val employeeId: String = "",
    val employeeUid: String = "",
    val employeeName: String = "",
    val leaveType: String = LeaveType.CASUAL.name,
    val startDate: String = "",
    val endDate: String = "",
    val reason: String = "",
    val status: String = LeaveStatus.PENDING.name,
    val reviewerUid: String = "",
    val reviewNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PayrollRun(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val periodKey: String = "",
    val employeeCount: Long = 0L,
    val totalGrossMinor: Long = 0L,
    val totalDeductionsMinor: Long = 0L,
    val totalNetMinor: Long = 0L,
    val currencyCode: String = "INR",
    val status: String = PayrollStatus.DRAFT.name,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Payslip(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val payrollRunId: String = "",
    val periodKey: String = "",
    val employeeId: String = "",
    val employeeUid: String = "",
    val employeeName: String = "",
    val baseSalaryMinor: Long = 0L,
    val allowancesMinor: Long = 0L,
    val deductionsMinor: Long = 0L,
    val netPayMinor: Long = 0L,
    val currencyCode: String = "INR",
    val status: String = PayrollStatus.DRAFT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "",
    val purchasePriceMinor: Long = 0L,
    val sellingPriceMinor: Long = 0L,
    val stockQuantity: Long = 0L,
    val lowStockThreshold: Long = 5L,
    val taxRateBps: Long = 0L,
    val unit: String = "pcs",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InventoryMovement(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val movementType: String = MovementType.RESTOCK.name,
    val quantityDelta: Long = 0L,
    val previousQuantity: Long = 0L,
    val newQuantity: Long = 0L,
    val reason: String = "",
    val actorUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val name: String = "",
    val businessName: String = "",
    val email: String = "",
    val phone: String = "",
    val billingAddress: String = "",
    val taxId: String = "",
    val totalBilledMinor: Long = 0L,
    val outstandingMinor: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val invoiceNumber: String = "",
    val idempotencyKey: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerTaxId: String = "",
    val customerAddress: String = "",
    val currencyCode: String = "INR",
    val taxRegime: String = TaxRegime.GST.name,
    val interStateGst: Boolean = false,
    val subtotalMinor: Long = 0L,
    val discountMinor: Long = 0L,
    val cgstMinor: Long = 0L,
    val sgstMinor: Long = 0L,
    val igstMinor: Long = 0L,
    val taxMinor: Long = 0L,
    val grandTotalMinor: Long = 0L,
    val amountPaidMinor: Long = 0L,
    val status: String = InvoiceStatus.DRAFT.name,
    val issueDate: String = "",
    val dueDate: String = "",
    val notes: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvoiceItem(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val productId: String = "",
    val description: String = "",
    val sku: String = "",
    val quantity: Long = 1L,
    val unitPriceMinor: Long = 0L,
    val discountMinor: Long = 0L,
    val taxRateBps: Long = 0L,
    val lineTotalMinor: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val category: String = "",
    val vendor: String = "",
    val amountMinor: Long = 0L,
    val taxMinor: Long = 0L,
    val currencyCode: String = "INR",
    val paymentMethod: String = "Bank Transfer",
    val expenseDate: String = "",
    val status: String = "RECORDED",
    val notes: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val transactionType: String = "INCOME",
    val referenceType: String = "",
    val referenceId: String = "",
    val summary: String = "",
    val amountMinor: Long = 0L,
    val currencyCode: String = "INR",
    val actorUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessTask(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val title: String = "",
    val description: String = "",
    val assigneeEmployeeId: String = "",
    val assigneeUid: String = "",
    val assigneeName: String = "",
    val creatorUid: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val dueDate: String = "",
    val status: String = TaskStatus.TODO.name,
    val employeeNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val recipientUid: String = "",
    val senderUid: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "GENERAL",
    val status: String = "UNREAD",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val actorUid: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
