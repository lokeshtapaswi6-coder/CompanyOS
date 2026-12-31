package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AuditLog
import com.example.data.model.BillingCycle
import com.example.data.model.Company
import com.example.data.model.CompanyLink
import com.example.data.model.CompanyRole
import com.example.data.model.Membership
import com.example.data.model.OperatingMode
import com.example.data.model.PlanTier
import com.example.data.model.RoleConfig
import com.example.data.model.TaxRegime
import com.example.data.model.UserProfile
import com.example.domain.CompanyCalculators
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
import java.util.UUID

class CompanyRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun currentEmail(): String = auth.currentUser?.email.orEmpty().ifBlank { "user@companyos.app" }

    fun currentDisplayName(): String =
        auth.currentUser?.displayName.orEmpty().ifBlank {
            currentEmail().substringBefore("@").ifBlank { "User" }
        }

    suspend fun syncUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val email = currentEmail()
            val displayName = currentDisplayName()
            val photoUrl = auth.currentUser?.photoUrl?.toString().orEmpty()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName.take(100),
                        "email" to email.take(200),
                        "photoUrl" to photoUrl.take(500),
                        "lastActiveCompanyId" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to displayName.take(100),
                        "photoUrl" to photoUrl.take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "Blank uid" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun saveLastActiveCompany(companyId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "lastActiveCompanyId" to companyId.take(128),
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

    fun observeCompanyLinks(uid: String): Flow<List<CompanyLink>> = flow {
        require(uid.isNotBlank()) { "Blank uid" }
        val path = "users/$uid/companyLinks"
        emitAll(
            db.collection("users").document(uid).collection("companyLinks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CompanyLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "ACTIVE" }
                        .sortedBy { it.companyName.lowercase() }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeCompany(companyId: String): Flow<Company?> = flow {
        val uid = requireUserId()
        val path = "companies/$companyId"
        emitAll(
            db.collection("companies").document(companyId).snapshots()
                .map { snap -> snap.toObject(Company::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeRoles(companyId: String): Flow<List<RoleConfig>> = flow {
        val uid = requireUserId()
        val path = "companies/$companyId/roles"
        emitAll(
            db.collection("companies").document(companyId).collection("roles").snapshots()
                .map { snap -> snap.toObjects(RoleConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMemberships(companyId: String): Flow<List<Membership>> = flow {
        val uid = requireUserId()
        val path = "companies/$companyId/memberships"
        emitAll(
            db.collection("companies").document(companyId).collection("memberships").snapshots()
                .map { snap ->
                    snap.toObjects(Membership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAuditLogs(companyId: String, maxCount: Long = 80L): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        val path = "companies/$companyId/auditLogs"
        emitAll(
            db.collection("companies").document(companyId).collection("auditLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(maxCount)
                .snapshots()
                .map { snap -> snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    /**
     * Atomically creates a new company workspace, owner membership, 4 default RBAC role configs,
     * initial FREE subscription record (deferred gateway), user workspace switcher link, and audit log.
     */
    suspend fun createCompanyWorkspace(
        name: String,
        legalName: String,
        category: String,
        operatingMode: OperatingMode,
        contactEmail: String,
        contactPhone: String,
        address: String,
        taxId: String,
        currencyCode: String,
        currencySymbol: String,
        taxRegime: TaxRegime,
        defaultTaxRateBps: Long,
        fiscalYearStartMonth: Long,
        invoicePrefix: String
    ): Result<String> {
        var path = "companies"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Company name is required." }
            val cleanPrefix = invoicePrefix.trim().uppercase().filter { it.isLetterOrDigit() || it == '-' }.ifBlank { "INV" }.take(12)
            val companyId = "co_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "companies/$companyId"

            val batch = db.batch()
            val compRef = db.collection("companies").document(companyId)
            batch.set(
                compRef,
                mapOf(
                    "ownerId" to uid,
                    "name" to cleanName,
                    "legalName" to legalName.trim().take(160),
                    "category" to category.trim().ifBlank { "Other" }.take(60),
                    "operatingMode" to operatingMode.name,
                    "contactEmail" to contactEmail.trim().take(200),
                    "contactPhone" to contactPhone.trim().take(40),
                    "address" to address.trim().take(300),
                    "taxId" to taxId.trim().take(60),
                    "currencyCode" to currencyCode.trim().uppercase().take(3).ifBlank { "INR" },
                    "currencySymbol" to currencySymbol.trim().take(5).ifBlank { "₹" },
                    "taxRegime" to taxRegime.name,
                    "defaultTaxRateBps" to defaultTaxRateBps.coerceIn(0L, 5000L),
                    "fiscalYearStartMonth" to fiscalYearStartMonth.coerceIn(1L, 12L),
                    "invoicePrefix" to cleanPrefix,
                    "nextInvoiceNumber" to 1L,
                    "planTier" to PlanTier.FREE.name,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val memberRef = compRef.collection("memberships").document(uid)
            batch.set(
                memberRef,
                mapOf(
                    "companyId" to companyId,
                    "userId" to uid,
                    "email" to currentEmail().take(200),
                    "displayName" to currentDisplayName().take(120),
                    "role" to CompanyRole.OWNER.name,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            for (role in CompanyCalculators.defaultRoleConfigs(companyId)) {
                batch.set(
                    compRef.collection("roles").document(role.roleKey),
                    mapOf(
                        "companyId" to companyId,
                        "roleKey" to role.roleKey,
                        "label" to role.label,
                        "financialDataRead" to role.financialDataRead,
                        "financialDataWrite" to role.financialDataWrite,
                        "employeesRead" to role.employeesRead,
                        "employeesWrite" to role.employeesWrite,
                        "payrollRead" to role.payrollRead,
                        "payrollWrite" to role.payrollWrite,
                        "inventoryRead" to role.inventoryRead,
                        "inventoryWrite" to role.inventoryWrite,
                        "invoicesRead" to role.invoicesRead,
                        "invoicesWrite" to role.invoicesWrite,
                        "reportsRead" to role.reportsRead,
                        "settingsWrite" to role.settingsWrite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val freeSpec = CompanyCalculators.fixedPlans.first()
            batch.set(
                compRef.collection("subscriptions").document("current"),
                mapOf(
                    "companyId" to companyId,
                    "planTier" to PlanTier.FREE.name,
                    "billingCycle" to BillingCycle.MONTHLY.name,
                    "maxEmployees" to freeSpec.maxEmployees,
                    "maxProducts" to freeSpec.maxProducts,
                    "maxBranches" to freeSpec.maxBranches,
                    "maxMonthlyInvoices" to freeSpec.maxMonthlyInvoices,
                    "maxWorkspaces" to freeSpec.maxWorkspaces,
                    "estimatedPriceMinor" to 0L,
                    "currencyCode" to currencyCode.trim().uppercase().take(3).ifBlank { "INR" },
                    "paymentGatewayStatus" to "NOT_CONFIGURED_DEFERRED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val linkRef = db.collection("users").document(uid).collection("companyLinks").document(companyId)
            batch.set(
                linkRef,
                mapOf(
                    "companyId" to companyId,
                    "companyName" to cleanName,
                    "category" to category.trim().ifBlank { "Other" }.take(60),
                    "operatingMode" to operatingMode.name,
                    "role" to CompanyRole.OWNER.name,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                batch.set(
                    userRef,
                    mapOf(
                        "userId" to uid,
                        "displayName" to currentDisplayName().take(100),
                        "email" to currentEmail().take(200),
                        "photoUrl" to (auth.currentUser?.photoUrl?.toString().orEmpty()).take(500),
                        "lastActiveCompanyId" to companyId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    userRef,
                    mapOf(
                        "lastActiveCompanyId" to companyId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()

            // Log creation audit entry after membership is committed
            logAudit(
                companyId = companyId,
                actorRole = CompanyRole.OWNER.name,
                action = "COMPANY_CREATED",
                targetType = "COMPANY",
                targetId = companyId,
                summary = "Created workspace $cleanName (${operatingMode.label})"
            )

            Result.success(companyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCompanySettings(
        companyId: String,
        name: String,
        legalName: String,
        contactEmail: String,
        contactPhone: String,
        address: String,
        taxId: String,
        currencyCode: String,
        currencySymbol: String,
        taxRegime: TaxRegime,
        defaultTaxRateBps: Long,
        invoicePrefix: String,
        operatingMode: OperatingMode,
        actorRole: String
    ): Result<Unit> {
        val path = "companies/$companyId"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Company name cannot be empty." }
            val cleanPrefix = invoicePrefix.trim().uppercase().filter { it.isLetterOrDigit() || it == '-' }.ifBlank { "INV" }.take(12)
            val batch = db.batch()
            batch.update(
                db.collection("companies").document(companyId),
                mapOf(
                    "name" to cleanName,
                    "legalName" to legalName.trim().take(160),
                    "contactEmail" to contactEmail.trim().take(200),
                    "contactPhone" to contactPhone.trim().take(40),
                    "address" to address.trim().take(300),
                    "taxId" to taxId.trim().take(60),
                    "currencyCode" to currencyCode.trim().uppercase().take(3),
                    "currencySymbol" to currencySymbol.trim().take(5),
                    "taxRegime" to taxRegime.name,
                    "defaultTaxRateBps" to defaultTaxRateBps.coerceIn(0L, 5000L),
                    "invoicePrefix" to cleanPrefix,
                    "operatingMode" to operatingMode.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (actorRole == CompanyRole.OWNER.name || actorRole == CompanyRole.ADMINISTRATOR.name) {
                batch.update(
                    db.collection("users").document(uid).collection("companyLinks").document(companyId),
                    mapOf(
                        "companyName" to cleanName,
                        "operatingMode" to operatingMode.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            logAudit(companyId, actorRole, "SETTINGS_UPDATED", "COMPANY", companyId, "Updated company settings for $cleanName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoleConfig(companyId: String, role: RoleConfig, actorRole: String): Result<Unit> {
        val path = "companies/$companyId/roles/${role.roleKey}"
        return try {
            requireUserId()
            require(role.roleKey != CompanyRole.OWNER.name) { "Owner permissions cannot be restricted." }
            db.collection("companies").document(companyId).collection("roles").document(role.roleKey)
                .update(
                    mapOf(
                        "financialDataRead" to role.financialDataRead,
                        "financialDataWrite" to role.financialDataWrite,
                        "employeesRead" to role.employeesRead,
                        "employeesWrite" to role.employeesWrite,
                        "payrollRead" to role.payrollRead,
                        "payrollWrite" to role.payrollWrite,
                        "inventoryRead" to role.inventoryRead,
                        "inventoryWrite" to role.inventoryWrite,
                        "invoicesRead" to role.invoicesRead,
                        "invoicesWrite" to role.invoicesWrite,
                        "reportsRead" to role.reportsRead,
                        "settingsWrite" to role.settingsWrite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            logAudit(companyId, actorRole, "ROLE_UPDATED", "ROLE", role.roleKey, "Updated RBAC permissions for ${role.label}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Links an existing Google user UID directly into a company with a role (e.g., Employee Portal member)
     * and creates their fast switcher link so they immediately see the workspace on their next launch.
     */
    suspend fun addOrUpdateMember(
        company: Company,
        targetUid: String,
        displayName: String,
        email: String,
        role: CompanyRole,
        employeeId: String,
        actorRole: String
    ): Result<Unit> {
        val cleanUid = targetUid.trim().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(128)
        val path = "companies/${company.id}/memberships/$cleanUid"
        return try {
            requireUserId()
            require(cleanUid.isNotEmpty()) { "Valid user ID is required to grant workspace access." }
            require(role != CompanyRole.OWNER) { "Cannot assign secondary Owner role." }
            val batch = db.batch()
            val memRef = db.collection("companies").document(company.id).collection("memberships").document(cleanUid)
            batch.set(
                memRef,
                mapOf(
                    "companyId" to company.id,
                    "userId" to cleanUid,
                    "email" to email.trim().take(200),
                    "displayName" to displayName.trim().take(120),
                    "role" to role.name,
                    "employeeId" to employeeId.trim().take(128),
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val linkRef = db.collection("users").document(cleanUid).collection("companyLinks").document(company.id)
            batch.set(
                linkRef,
                mapOf(
                    "companyId" to company.id,
                    "companyName" to company.name.take(120),
                    "category" to company.category.take(60),
                    "operatingMode" to company.operatingMode,
                    "role" to role.name,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            logAudit(company.id, actorRole, "MEMBER_GRANTED", "MEMBERSHIP", cleanUid, "Assigned ${role.label} access to $displayName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun logAudit(
        companyId: String,
        actorRole: String,
        action: String,
        targetType: String,
        targetId: String,
        summary: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        val path = "companies/$companyId/auditLogs"
        try {
            db.collection("companies").document(companyId).collection("auditLogs").add(
                mapOf(
                    "companyId" to companyId,
                    "actorUid" to uid,
                    "actorRole" to actorRole.ifBlank { CompanyRole.EMPLOYEE.name },
                    "action" to action.take(80),
                    "targetType" to targetType.take(60),
                    "targetId" to targetId.take(128),
                    "summary" to summary.take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }
}
