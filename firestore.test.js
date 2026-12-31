const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_alice";
const EMP_UID = "emp_bob";
const OUTSIDER_UID = "outsider_eve";
const COMPANY_ID = "comp_alpha";
const OTHER_COMPANY_ID = "comp_beta";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTs = () => new Date(Date.now() - 2000);

async function seedCompanyAndRoles() {
  const ts = pastTs();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`companies/${COMPANY_ID}`).set({
      ownerId: OWNER_UID,
      name: "Alpha Traders",
      category: "Retail",
      operatingMode: "COMMERCE",
      currencyCode: "INR",
      currencySymbol: "₹",
      taxRegime: "GST",
      defaultTaxRateBps: 1800,
      fiscalYearStartMonth: 4,
      invoicePrefix: "ALP",
      nextInvoiceNumber: 1,
      planTier: "FREE",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/memberships/${OWNER_UID}`).set({
      companyId: COMPANY_ID,
      userId: OWNER_UID,
      email: "alice@alpha.com",
      displayName: "Alice Owner",
      role: "OWNER",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/memberships/${EMP_UID}`).set({
      companyId: COMPANY_ID,
      userId: EMP_UID,
      email: "bob@alpha.com",
      displayName: "Bob Employee",
      role: "EMPLOYEE",
      employeeId: "emp_1",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/roles/EMPLOYEE`).set({
      companyId: COMPANY_ID,
      roleKey: "EMPLOYEE",
      label: "Employee",
      financialDataRead: false,
      financialDataWrite: false,
      employeesRead: false,
      employeesWrite: false,
      payrollRead: false,
      payrollWrite: false,
      inventoryRead: false,
      inventoryWrite: false,
      invoicesRead: false,
      invoicesWrite: false,
      reportsRead: false,
      settingsWrite: false,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/employees/emp_1`).set({
      companyId: COMPANY_ID,
      employeeCode: "E-001",
      fullName: "Bob Employee",
      email: "bob@alpha.com",
      designation: "Associate",
      department: "Operations",
      joiningDate: "2026-01-10",
      employmentStatus: "ACTIVE",
      linkedUid: EMP_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/employees/emp_2`).set({
      companyId: COMPANY_ID,
      employeeCode: "E-002",
      fullName: "Carol Other",
      email: "carol@alpha.com",
      designation: "Manager",
      department: "Sales",
      joiningDate: "2026-01-15",
      employmentStatus: "ACTIVE",
      linkedUid: "carol_uid",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/employeeCompensation/emp_1`).set({
      companyId: COMPANY_ID,
      employeeId: "emp_1",
      baseSalaryMinor: 5000000,
      allowancesMinor: 500000,
      deductionsMinor: 200000,
      payFrequency: "MONTHLY",
      currencyCode: "INR",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/transactions/tx_1`).set({
      companyId: COMPANY_ID,
      transactionType: "INCOME",
      referenceType: "INVOICE",
      referenceId: "inv_1",
      summary: "Sale payment",
      amountMinor: 100000,
      currencyCode: "INR",
      actorUid: OWNER_UID,
      createdAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/products/prod_1`).set({
      companyId: COMPANY_ID,
      name: "Widget A",
      sku: "WDG-01",
      category: "Hardware",
      purchasePriceMinor: 5000,
      sellingPriceMinor: 9000,
      stockQuantity: 25,
      lowStockThreshold: 5,
      taxRateBps: 1800,
      unit: "pcs",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/auditLogs/log_1`).set({
      companyId: COMPANY_ID,
      actorUid: OWNER_UID,
      actorRole: "OWNER",
      action: "COMPANY_CREATED",
      targetType: "COMPANY",
      targetId: COMPANY_ID,
      summary: "Created Alpha Traders",
      createdAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/tasks/task_bob`).set({
      companyId: COMPANY_ID,
      title: "Count aisle 2 stock",
      assigneeEmployeeId: "emp_1",
      assigneeUid: EMP_UID,
      assigneeName: "Bob Employee",
      creatorUid: OWNER_UID,
      priority: "HIGH",
      dueDate: "2026-12-31",
      status: "TODO",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/payslips/slip_bob_paid`).set({
      companyId: COMPANY_ID,
      payrollRunId: "2026-12",
      periodKey: "2026-12",
      employeeId: "emp_1",
      employeeUid: EMP_UID,
      employeeName: "Bob Employee",
      baseSalaryMinor: 5000000,
      allowancesMinor: 500000,
      deductionsMinor: 200000,
      netPayMinor: 5300000,
      currencyCode: "INR",
      status: "PAID",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/payslips/slip_carol_paid`).set({
      companyId: COMPANY_ID,
      payrollRunId: "2026-12",
      periodKey: "2026-12",
      employeeId: "emp_2",
      employeeUid: "carol_uid",
      employeeName: "Carol Other",
      baseSalaryMinor: 9000000,
      allowancesMinor: 0,
      deductionsMinor: 0,
      netPayMinor: 9000000,
      currencyCode: "INR",
      status: "PAID",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${COMPANY_ID}/subscriptions/current`).set({
      companyId: COMPANY_ID,
      planTier: "FREE",
      billingCycle: "MONTHLY",
      maxEmployees: 5,
      maxProducts: 100,
      maxBranches: 1,
      maxMonthlyInvoices: 50,
      maxWorkspaces: 1,
      estimatedPriceMinor: 0,
      currencyCode: "INR",
      paymentGatewayStatus: "NOT_CONFIGURED_DEFERRED",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.doc(`companies/${OTHER_COMPANY_ID}`).set({
      ownerId: OUTSIDER_UID,
      name: "Beta Corp",
      category: "Services",
      operatingMode: "SERVICES",
      currencyCode: "USD",
      currencySymbol: "$",
      taxRegime: "SALES_TAX",
      defaultTaxRateBps: 800,
      fiscalYearStartMonth: 1,
      invoicePrefix: "BET",
      nextInvoiceNumber: 1,
      planTier: "FREE",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any company data", async () => {
  await seedCompanyAndRoles();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.doc(`companies/${COMPANY_ID}`).get());
  await assertFails(unauth.collection(`companies/${COMPANY_ID}/products`).get());
  await assertFails(unauth.collection(`companies/${COMPANY_ID}/tasks`).get());
});

test("Employee Portal Isolation: Employee CANNOT read admin, finance, inventory, audit, or coworkers' data", async () => {
  await seedCompanyAndRoles();
  const empDb = testEnv.authenticatedContext(EMP_UID).firestore();

  // Blocked admin/confidential modules
  await assertFails(empDb.collection(`companies/${COMPANY_ID}/transactions`).get());
  await assertFails(empDb.collection(`companies/${COMPANY_ID}/products`).get());
  await assertFails(empDb.collection(`companies/${COMPANY_ID}/auditLogs`).get());
  await assertFails(empDb.doc(`companies/${COMPANY_ID}/subscriptions/current`).get());
  await assertFails(empDb.doc(`companies/${COMPANY_ID}/employeeCompensation/emp_1`).get());
  await assertFails(empDb.doc(`companies/${COMPANY_ID}/employees/emp_2`).get());
  await assertFails(empDb.doc(`companies/${COMPANY_ID}/payslips/slip_carol_paid`).get());
  await assertFails(empDb.collection(`companies/${COMPANY_ID}/customPlanQuotes`).get());
  await assertFails(empDb.collection(`companies/${COMPANY_ID}/payrollRuns`).get());
  await assertFails(empDb.collection(`companies/${COMPANY_ID}/employees`).get());
});

test("Employee Portal Self-Service: Employee CAN access own tasks, own payslip, attendance, and leave", async () => {
  await seedCompanyAndRoles();
  const empDb = testEnv.authenticatedContext(EMP_UID).firestore();
  const ts = pastTs();

  // Own assigned task list + status update only
  await assertSucceeds(
    empDb.collection(`companies/${COMPANY_ID}/tasks`).where("assigneeUid", "==", EMP_UID).get()
  );
  await assertSucceeds(
    empDb.doc(`companies/${COMPANY_ID}/tasks/task_bob`).update({
      status: "IN_PROGRESS",
      employeeNote: "Halfway done",
      updatedAt: ts,
    })
  );
  // Employee cannot reassign or change task title
  await assertFails(
    empDb.doc(`companies/${COMPANY_ID}/tasks/task_bob`).update({
      title: "Hacked title",
      updatedAt: ts,
    })
  );

  // Own finalized payslip read allowed
  await assertSucceeds(
    empDb.collection(`companies/${COMPANY_ID}/payslips`)
      .where("employeeUid", "==", EMP_UID)
      .where("status", "!=", "DRAFT")
      .get()
  );

  // Own attendance creation allowed
  await assertSucceeds(
    empDb.doc(`companies/${COMPANY_ID}/attendance/emp_1_20261231`).set({
      companyId: COMPANY_ID,
      employeeId: "emp_1",
      employeeUid: EMP_UID,
      employeeName: "Bob Employee",
      dateKey: "2026-12-31",
      status: "PRESENT",
      checkInTime: "09:05",
      totalMinutes: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Own pending leave request allowed
  await assertSucceeds(
    empDb.doc(`companies/${COMPANY_ID}/leaves/leave_1`).set({
      companyId: COMPANY_ID,
      employeeId: "emp_1",
      employeeUid: EMP_UID,
      employeeName: "Bob Employee",
      leaveType: "CASUAL",
      startDate: "2027-01-05",
      endDate: "2027-01-06",
      reason: "Family event",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Employee cannot self-approve leave
  await assertFails(
    empDb.doc(`companies/${COMPANY_ID}/leaves/leave_bad`).set({
      companyId: COMPANY_ID,
      employeeId: "emp_1",
      employeeUid: EMP_UID,
      employeeName: "Bob Employee",
      leaveType: "CASUAL",
      startDate: "2027-01-05",
      endDate: "2027-01-06",
      reason: "Auto approve",
      status: "APPROVED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Cross-company isolation: Owner of Alpha cannot read or write Beta", async () => {
  await seedCompanyAndRoles();
  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  await assertFails(aliceDb.doc(`companies/${OTHER_COMPANY_ID}`).get());
  await assertFails(aliceDb.collection(`companies/${OTHER_COMPANY_ID}/products`).get());
  await assertFails(aliceDb.collection(`companies/${OTHER_COMPANY_ID}/auditLogs`).get());
});

test("Owner can bootstrap custom usage-based plan quote and read audit/financial data; future timestamps and fake gateway status fail", async () => {
  await seedCompanyAndRoles();
  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const ts = pastTs();

  await assertSucceeds(aliceDb.collection(`companies/${COMPANY_ID}/transactions`).get());
  await assertSucceeds(aliceDb.collection(`companies/${COMPANY_ID}/auditLogs`).get());
  await assertSucceeds(
    aliceDb.doc(`companies/${COMPANY_ID}/customPlanQuotes/q_1`).set({
      companyId: COMPANY_ID,
      requestedByUid: OWNER_UID,
      employeeCount: 150,
      skuCapacity: 25000,
      branchCount: 8,
      monthlyInvoiceVolume: 5000,
      workspaceCount: 4,
      extendedAuditRetention: true,
      multiLevelApprovals: true,
      customRoleTemplates: false,
      billingCycle: "ANNUAL",
      currencyCode: "INR",
      estimatedMonthlyMinor: 1450000,
      estimatedAnnualMinor: 14790000,
      discountPercent: 15,
      status: "QUOTE_REQUESTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject fake payment gateway activation
  await assertFails(
    aliceDb.doc(`companies/${COMPANY_ID}/subscriptions/current`).update({
      paymentGatewayStatus: "LIVE_ACTIVE",
      updatedAt: ts,
    })
  );

  // Reject future timestamp spoofing
  await assertFails(
    aliceDb.doc(`companies/${COMPANY_ID}/products/prod_future`).set({
      companyId: COMPANY_ID,
      name: "Future Item",
      sku: "FUT-1",
      category: "Misc",
      purchasePriceMinor: 100,
      sellingPriceMinor: 200,
      stockQuantity: 10,
      lowStockThreshold: 2,
      taxRateBps: 0,
      unit: "pcs",
      status: "ACTIVE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );

  // Reject audit log tampering
  await assertFails(
    aliceDb.doc(`companies/${COMPANY_ID}/auditLogs/log_1`).update({ summary: "Altered" })
  );
  await assertFails(
    aliceDb.doc(`companies/${COMPANY_ID}/auditLogs/log_1`).delete()
  );
});

test("Invoice terminal state lock prevents modifying PAID invoices and owner cannot delete company", async () => {
  await seedCompanyAndRoles();
  const ts = pastTs();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`companies/${COMPANY_ID}/invoices/inv_paid`).set({
      companyId: COMPANY_ID,
      invoiceNumber: "ALP-0001",
      idempotencyKey: "idem_1",
      customerId: "cust_1",
      customerName: "Acme Corp",
      currencyCode: "INR",
      taxRegime: "GST",
      interStateGst: false,
      subtotalMinor: 10000,
      discountMinor: 0,
      cgstMinor: 900,
      sgstMinor: 900,
      igstMinor: 0,
      taxMinor: 1800,
      grandTotalMinor: 11800,
      amountPaidMinor: 11800,
      status: "PAID",
      issueDate: "2026-12-30",
      dueDate: "2027-01-15",
      createdByUid: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  await assertFails(
    aliceDb.doc(`companies/${COMPANY_ID}/invoices/inv_paid`).update({
      grandTotalMinor: 100,
      updatedAt: ts,
    })
  );
  await assertFails(aliceDb.doc(`companies/${COMPANY_ID}`).delete());
});
