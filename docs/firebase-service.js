import { initializeApp, getApps, deleteApp } from "https://www.gstatic.com/firebasejs/11.6.1/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut as fbSignOut,
  onAuthStateChanged,
} from "https://www.gstatic.com/firebasejs/11.6.1/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  onSnapshot,
  query,
  where,
  orderBy,
  limit,
  writeBatch,
  runTransaction,
  serverTimestamp,
} from "https://www.gstatic.com/firebasejs/11.6.1/firebase-firestore.js";
import {
  WALK_IN_CUSTOMER_ID,
  FIXED_PLANS,
  calculateInvoiceTotals,
  calculateCustomPlan,
  defaultRoleConfigs,
  todayKey,
} from "./calculators.js";

let appInstance = null;
let authInstance = null;
let dbInstance = null;

export async function initFirebaseClient(cfg) {
  if (appInstance) {
    await deleteApp(appInstance).catch(() => {});
    appInstance = null;
  }
  appInstance = getApps().length ? getApps()[0] : initializeApp({
    apiKey: cfg.apiKey,
    authDomain: cfg.authDomain,
    projectId: cfg.projectId,
    appId: cfg.appId || undefined,
    storageBucket: cfg.storageBucket || undefined,
    messagingSenderId: cfg.messagingSenderId || undefined,
  });
  authInstance = getAuth(appInstance);
  dbInstance = cfg.databaseId ? getFirestore(appInstance, cfg.databaseId) : getFirestore(appInstance);
  return { auth: authInstance, db: dbInstance };
}

export function getFirebaseHandles() {
  return { auth: authInstance, db: dbInstance };
}

export function subscribeAuth(cb) {
  return onAuthStateChanged(authInstance, cb);
}

export async function signInWithGoogle() {
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  return signInWithPopup(authInstance, provider);
}

export async function signOutUser() {
  return fbSignOut(authInstance);
}

function reqUser() {
  const u = authInstance?.currentUser;
  if (!u) throw new Error("Please sign in with Google to continue.");
  return u;
}

function userDisplay(u) {
  return (u.displayName || (u.email || "").split("@")[0] || "User").slice(0, 100);
}

function userEmail(u) {
  return (u.email || "user@companyos.app").slice(0, 200);
}

export async function syncUserProfile() {
  const u = reqUser();
  const ref = doc(dbInstance, "users", u.uid);
  const snap = await getDoc(ref);
  if (!snap.exists()) {
    await setDoc(ref, {
      userId: u.uid,
      displayName: userDisplay(u),
      email: userEmail(u),
      photoUrl: (u.photoURL || "").slice(0, 500),
      lastActiveCompanyId: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } else {
    await updateDoc(ref, {
      displayName: userDisplay(u),
      photoUrl: (u.photoURL || "").slice(0, 500),
      updatedAt: serverTimestamp(),
    });
  }
}

export async function saveLastActiveCompany(companyId) {
  const u = reqUser();
  await updateDoc(doc(dbInstance, "users", u.uid), {
    lastActiveCompanyId: String(companyId).slice(0, 128),
    updatedAt: serverTimestamp(),
  });
}

export function observeDoc(pathSegments, onData, onErr) {
  return onSnapshot(
    doc(dbInstance, ...pathSegments),
    (snap) => onData(snap.exists() ? { id: snap.id, ...snap.data() } : null),
    (err) => onErr && onErr(err)
  );
}

export function observeCol(pathSegments, constraints, onData, onErr) {
  const q = constraints?.length
    ? query(collection(dbInstance, ...pathSegments), ...constraints)
    : collection(dbInstance, ...pathSegments);
  return onSnapshot(
    q,
    (snap) => onData(snap.docs.map((d) => ({ id: d.id, ...d.data() }))),
    (err) => onErr && onErr(err)
  );
}

export const qConstraints = { where, orderBy, limit };

async function logAudit(companyId, actorRole, action, targetType, targetId, summary) {
  try {
    const u = authInstance?.currentUser;
    if (!u) return;
    const ref = doc(collection(dbInstance, "companies", companyId, "auditLogs"));
    await setDoc(ref, {
      companyId,
      actorUid: u.uid,
      actorRole,
      action: action.slice(0, 80),
      targetType: targetType.slice(0, 60),
      targetId: String(targetId).slice(0, 128),
      summary: String(summary).slice(0, 400),
      createdAt: serverTimestamp(),
    });
  } catch {
    // Audit logging should never crash primary UX
  }
}

export async function createCompanyWorkspace(payload) {
  const u = reqUser();
  const compRef = doc(collection(dbInstance, "companies"));
  const cid = compRef.id;
  const freePlan = FIXED_PLANS[0];
  const batch = writeBatch(dbInstance);

  batch.set(compRef, {
    ownerId: u.uid,
    name: payload.name.trim().slice(0, 120),
    legalName: (payload.legalName || "").trim().slice(0, 160),
    category: payload.category.slice(0, 60),
    operatingMode: payload.operatingMode,
    contactEmail: (payload.contactEmail || userEmail(u)).trim().slice(0, 200),
    contactPhone: (payload.contactPhone || "").trim().slice(0, 40),
    address: (payload.address || "").trim().slice(0, 300),
    taxId: (payload.taxId || "").trim().slice(0, 60),
    currencyCode: payload.currencyCode.slice(0, 3).toUpperCase(),
    currencySymbol: payload.currencySymbol.slice(0, 5),
    taxRegime: payload.taxRegime,
    defaultTaxRateBps: Math.min(5000, Math.max(0, Math.floor(payload.defaultTaxRateBps || 0))),
    fiscalYearStartMonth: Math.min(12, Math.max(1, Math.floor(payload.fiscalYearStartMonth || 4))),
    invoicePrefix: (payload.invoicePrefix || "INV").trim().toUpperCase().slice(0, 12) || "INV",
    nextInvoiceNumber: 1,
    planTier: "FREE",
    status: "ACTIVE",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  batch.set(doc(dbInstance, "companies", cid, "memberships", u.uid), {
    companyId: cid,
    userId: u.uid,
    email: userEmail(u),
    displayName: userDisplay(u),
    role: "OWNER",
    employeeId: "",
    status: "ACTIVE",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  for (const r of defaultRoleConfigs(cid)) {
    batch.set(doc(dbInstance, "companies", cid, "roles", r.roleKey), {
      ...r,
      updatedAt: serverTimestamp(),
    });
  }

  batch.set(doc(dbInstance, "companies", cid, "subscriptions", "current"), {
    companyId: cid,
    planTier: freePlan.tier,
    billingCycle: "MONTHLY",
    maxEmployees: freePlan.maxEmployees,
    maxProducts: freePlan.maxProducts,
    maxBranches: freePlan.maxBranches,
    maxMonthlyInvoices: freePlan.maxMonthlyInvoices,
    maxWorkspaces: freePlan.maxWorkspaces,
    estimatedPriceMinor: 0,
    currencyCode: "USD",
    paymentGatewayStatus: "NOT_CONFIGURED_DEFERRED",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  batch.set(doc(dbInstance, "users", u.uid, "companyLinks", cid), {
    companyId: cid,
    companyName: payload.name.trim().slice(0, 120),
    category: payload.category.slice(0, 60),
    operatingMode: payload.operatingMode,
    role: "OWNER",
    status: "ACTIVE",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  batch.update(doc(dbInstance, "users", u.uid), {
    lastActiveCompanyId: cid,
    updatedAt: serverTimestamp(),
  });

  await batch.commit();
  await logAudit(cid, "OWNER", "COMPANY_CREATED", "COMPANY", cid, `Created workspace ${payload.name.trim()}`);
  return cid;
}

export async function saveProduct(companyId, existingId, data, actorRole) {
  const u = reqUser();
  const col = collection(dbInstance, "companies", companyId, "products");
  const cleanName = data.name.trim().slice(0, 140);
  const cleanSku = data.sku.trim().toUpperCase().slice(0, 60);
  if (!cleanName || !cleanSku) throw new Error("Product name and SKU/barcode are required.");

  if (!existingId) {
    const ref = doc(col);
    const batch = writeBatch(dbInstance);
    const opening = Math.max(0, Math.floor(data.stockQuantity || 0));
    batch.set(ref, {
      companyId,
      name: cleanName,
      sku: cleanSku,
      category: (data.category || "General").trim().slice(0, 80) || "General",
      purchasePriceMinor: Math.max(0, Math.floor(data.purchasePriceMinor || 0)),
      sellingPriceMinor: Math.max(0, Math.floor(data.sellingPriceMinor || 0)),
      stockQuantity: opening,
      lowStockThreshold: Math.max(0, Math.floor(data.lowStockThreshold || 0)),
      taxRateBps: Math.min(5000, Math.max(0, Math.floor(data.taxRateBps || 0))),
      unit: (data.unit || "pcs").trim().slice(0, 30) || "pcs",
      status: "ACTIVE",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    if (opening > 0) {
      batch.set(doc(collection(dbInstance, "companies", companyId, "inventoryMovements")), {
        companyId,
        productId: ref.id,
        productName: cleanName,
        sku: cleanSku,
        movementType: "RESTOCK",
        quantityDelta: opening,
        previousQuantity: 0,
        newQuantity: opening,
        reason: "Opening stock",
        actorUid: u.uid,
        createdAt: serverTimestamp(),
      });
    }
    await batch.commit();
    await logAudit(companyId, actorRole, "PRODUCT_CREATED", "PRODUCT", ref.id, `Added product ${cleanName} (${cleanSku})`);
  } else {
    await updateDoc(doc(col, existingId), {
      name: cleanName,
      sku: cleanSku,
      category: (data.category || "General").trim().slice(0, 80) || "General",
      purchasePriceMinor: Math.max(0, Math.floor(data.purchasePriceMinor || 0)),
      sellingPriceMinor: Math.max(0, Math.floor(data.sellingPriceMinor || 0)),
      lowStockThreshold: Math.max(0, Math.floor(data.lowStockThreshold || 0)),
      taxRateBps: Math.min(5000, Math.max(0, Math.floor(data.taxRateBps || 0))),
      unit: (data.unit || "pcs").trim().slice(0, 30) || "pcs",
      updatedAt: serverTimestamp(),
    });
    await logAudit(companyId, actorRole, "PRODUCT_UPDATED", "PRODUCT", existingId, `Updated product ${cleanName}`);
  }
}

export async function adjustStockAtomic(companyId, productId, movementType, qty, reason, actorRole) {
  const u = reqUser();
  const adds = ["RESTOCK", "ADJUSTMENT_IN", "RETURN"].includes(movementType);
  const amount = Math.floor(qty);
  if (amount <= 0) throw new Error("Quantity must be greater than zero.");

  await runTransaction(dbInstance, async (tx) => {
    const pRef = doc(dbInstance, "companies", companyId, "products", productId);
    const snap = await tx.get(pRef);
    if (!snap.exists()) throw new Error("Product not found.");
    const prev = snap.data().stockQuantity || 0;
    const delta = adds ? amount : -amount;
    const next = prev + delta;
    if (next < 0) throw new Error(`Insufficient stock (${prev} available).`);
    tx.update(pRef, { stockQuantity: next, updatedAt: serverTimestamp() });
    tx.set(doc(collection(dbInstance, "companies", companyId, "inventoryMovements")), {
      companyId,
      productId,
      productName: (snap.data().name || "Item").slice(0, 140),
      sku: (snap.data().sku || "SKU").slice(0, 60),
      movementType,
      quantityDelta: delta,
      previousQuantity: prev,
      newQuantity: next,
      reason: (reason || movementType).trim().slice(0, 300),
      actorUid: u.uid,
      createdAt: serverTimestamp(),
    });
  });
  await logAudit(companyId, actorRole, "STOCK_ADJUSTED", "PRODUCT", productId, `${movementType} ${amount}`);
}

export async function saveCustomer(companyId, data, actorRole) {
  const ref = doc(collection(dbInstance, "companies", companyId, "customers"));
  await setDoc(ref, {
    companyId,
    name: data.name.trim().slice(0, 120),
    businessName: (data.businessName || "").trim().slice(0, 140),
    email: (data.email || "").trim().slice(0, 200),
    phone: (data.phone || "").trim().slice(0, 40),
    billingAddress: (data.address || "").trim().slice(0, 300),
    taxId: (data.taxId || "").trim().slice(0, 60),
    totalBilledMinor: 0,
    outstandingMinor: 0,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await logAudit(companyId, actorRole, "CUSTOMER_CREATED", "CUSTOMER", ref.id, `Added customer ${data.name.trim()}`);
}

export async function createQuickSaleAtomic(company, lines, opts, actorRole) {
  const u = reqUser();
  if (!lines.length) throw new Error("Add at least one item to the bill.");
  const totals = calculateInvoiceTotals(lines, company.taxRegime, false);
  const invRef = doc(collection(dbInstance, "companies", company.id, "invoices"));
  const txRef = doc(collection(dbInstance, "companies", company.id, "transactions"));
  const compRef = doc(dbInstance, "companies", company.id);
  const paidMinor = opts.paidImmediately ? totals.grandTotalMinor : 0;
  const status = opts.paidImmediately ? "PAID" : "ISSUED";
  const label = (opts.walkInLabel || "").trim().slice(0, 140) || "Walk-in Customer";
  const issueDate = todayKey();
  const idemKey = `pos_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;

  const invoiceNumber = await runTransaction(dbInstance, async (tx) => {
    const cSnap = await tx.get(compRef);
    const seq = cSnap.data()?.nextInvoiceNumber || 1;
    const prefix = cSnap.data()?.invoicePrefix || "INV";
    const number = `${prefix}-${String(seq).padStart(4, "0")}`;

    const stockUpdates = [];
    const prodSnaps = {};
    if (opts.deductStock) {
      const grouped = {};
      for (const l of lines) {
        if (l.productId) grouped[l.productId] = (grouped[l.productId] || 0) + Math.max(1, Math.floor(l.quantity));
      }
      for (const [pid, qty] of Object.entries(grouped)) {
        const pSnap = await tx.get(doc(dbInstance, "companies", company.id, "products", pid));
        if (pSnap.exists()) {
          prodSnaps[pid] = pSnap.data();
          const prev = pSnap.data().stockQuantity || 0;
          stockUpdates.push({ pid, prev, next: Math.max(0, prev - qty) });
        }
      }
    }

    tx.update(compRef, { nextInvoiceNumber: seq + 1, updatedAt: serverTimestamp() });
    tx.set(invRef, {
      companyId: company.id,
      invoiceNumber: number,
      idempotencyKey: idemKey,
      customerId: WALK_IN_CUSTOMER_ID,
      customerName: label,
      customerTaxId: "",
      customerAddress: "",
      currencyCode: company.currencyCode,
      taxRegime: company.taxRegime,
      interStateGst: false,
      subtotalMinor: totals.subtotalMinor,
      discountMinor: totals.discountMinor,
      cgstMinor: totals.cgstMinor,
      sgstMinor: totals.sgstMinor,
      igstMinor: totals.igstMinor,
      taxMinor: totals.taxMinor,
      grandTotalMinor: totals.grandTotalMinor,
      amountPaidMinor: paidMinor,
      status,
      issueDate,
      dueDate: issueDate,
      notes: [`Walk-in POS · ${opts.paymentMethod}`, (opts.notes || "").trim()].filter(Boolean).join(" · ").slice(0, 600),
      createdByUid: u.uid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });

    lines.forEach((l, idx) => {
      tx.set(doc(invRef, "items", `item_${idx + 1}`), {
        companyId: company.id,
        productId: String(l.productId || "").slice(0, 128),
        description: (l.description || "Item").trim().slice(0, 200) || "Item",
        sku: (l.sku || "").trim().slice(0, 60),
        quantity: Math.max(1, Math.floor(l.quantity)),
        unitPriceMinor: Math.max(0, Math.floor(l.unitPriceMinor)),
        discountMinor: Math.max(0, Math.floor(l.discountMinor || 0)),
        taxRateBps: Math.min(5000, Math.max(0, Math.floor(l.taxRateBps || 0))),
        lineTotalMinor: totals.lineTotalsMinor[idx],
      });
    });

    for (const upd of stockUpdates) {
      const p = prodSnaps[upd.pid];
      tx.update(doc(dbInstance, "companies", company.id, "products", upd.pid), {
        stockQuantity: upd.next,
        updatedAt: serverTimestamp(),
      });
      tx.set(doc(collection(dbInstance, "companies", company.id, "inventoryMovements")), {
        companyId: company.id,
        productId: upd.pid,
        productName: (p.name || "Item").trim().slice(0, 140) || "Item",
        sku: (p.sku || "SKU").trim().slice(0, 60) || "SKU",
        movementType: "SALE",
        quantityDelta: upd.next - upd.prev,
        previousQuantity: upd.prev,
        newQuantity: upd.next,
        reason: `Counter sale ${number}`,
        actorUid: u.uid,
        createdAt: serverTimestamp(),
      });
    }

    if (opts.paidImmediately) {
      tx.set(txRef, {
        companyId: company.id,
        transactionType: "PAYMENT_RECEIVED",
        referenceType: "INVOICE",
        referenceId: invRef.id,
        summary: `Counter sale ${number} (${opts.paymentMethod} · ${label})`.slice(0, 240),
        amountMinor: totals.grandTotalMinor,
        currencyCode: company.currencyCode,
        actorUid: u.uid,
        createdAt: serverTimestamp(),
      });
    }
    return number;
  });

  await logAudit(company.id, actorRole, "QUICK_SALE_CREATED", "INVOICE", invRef.id, `Walk-in bill ${invoiceNumber}`);
  return invoiceNumber;
}

export async function recordInvoicePayment(companyId, invoice, paymentMinor, actorRole) {
  const u = reqUser();
  const amt = Math.floor(paymentMinor);
  if (amt <= 0) throw new Error("Payment amount must be greater than zero.");

  await runTransaction(dbInstance, async (tx) => {
    const invRef = doc(dbInstance, "companies", companyId, "invoices", invoice.id);
    const invSnap = await tx.get(invRef);
    if (!invSnap.exists()) throw new Error("Invoice not found.");
    const d = invSnap.data();
    const prevPaid = d.amountPaidMinor || 0;
    const total = d.grandTotalMinor || 0;
    const remaining = Math.max(0, total - prevPaid);
    if (remaining === 0) throw new Error("Invoice is already fully paid.");
    const applied = Math.min(amt, remaining);
    const newPaid = prevPaid + applied;
    const nextStatus = newPaid >= total ? "PAID" : "PARTIALLY_PAID";

    let custRef = null;
    let custOutstanding = null;
    if (d.customerId && d.customerId !== WALK_IN_CUSTOMER_ID) {
      custRef = doc(dbInstance, "companies", companyId, "customers", d.customerId);
      const custSnap = await tx.get(custRef);
      if (custSnap.exists()) custOutstanding = Math.max(0, (custSnap.data().outstandingMinor || 0) - applied);
    }

    tx.update(invRef, { amountPaidMinor: newPaid, status: nextStatus, updatedAt: serverTimestamp() });
    if (custRef && custOutstanding !== null) {
      tx.update(custRef, { outstandingMinor: custOutstanding, updatedAt: serverTimestamp() });
    }
    tx.set(doc(collection(dbInstance, "companies", companyId, "transactions")), {
      companyId,
      transactionType: "PAYMENT_RECEIVED",
      referenceType: "INVOICE",
      referenceId: invoice.id,
      summary: `Payment for ${d.invoiceNumber}`.slice(0, 240),
      amountMinor: applied,
      currencyCode: d.currencyCode || "INR",
      actorUid: u.uid,
      createdAt: serverTimestamp(),
    });
  });

  await logAudit(companyId, actorRole, "PAYMENT_RECORDED", "INVOICE", invoice.id, `Recorded payment on ${invoice.invoiceNumber}`);
}

export async function voidInvoice(companyId, invoice, actorRole) {
  await runTransaction(dbInstance, async (tx) => {
    const invRef = doc(dbInstance, "companies", companyId, "invoices", invoice.id);
    const snap = await tx.get(invRef);
    if (!snap.exists()) return;
    const d = snap.data();
    if (d.status === "PAID" || d.status === "VOID") return;
    const unpaid = Math.max(0, (d.grandTotalMinor || 0) - (d.amountPaidMinor || 0));
    let custRef = null;
    let newOut = null;
    if (d.customerId && d.customerId !== WALK_IN_CUSTOMER_ID && unpaid > 0) {
      custRef = doc(dbInstance, "companies", companyId, "customers", d.customerId);
      const cSnap = await tx.get(custRef);
      if (cSnap.exists()) newOut = Math.max(0, (cSnap.data().outstandingMinor || 0) - unpaid);
    }
    tx.update(invRef, { status: "VOID", updatedAt: serverTimestamp() });
    if (custRef && newOut !== null) tx.update(custRef, { outstandingMinor: newOut, updatedAt: serverTimestamp() });
  });
  await logAudit(companyId, actorRole, "INVOICE_VOIDED", "INVOICE", invoice.id, `Voided ${invoice.invoiceNumber}`);
}

export async function recordExpense(company, data, actorRole) {
  const u = reqUser();
  const ref = doc(collection(dbInstance, "companies", company.id, "expenses"));
  const amount = Math.max(0, Math.floor(data.amountMinor || 0));
  const tax = Math.max(0, Math.floor(data.taxMinor || 0));
  const batch = writeBatch(dbInstance);
  batch.set(ref, {
    companyId: company.id,
    category: (data.category || "Operations").trim().slice(0, 80),
    vendor: (data.vendor || "Vendor").trim().slice(0, 120),
    amountMinor: amount,
    taxMinor: tax,
    currencyCode: company.currencyCode,
    paymentMethod: (data.paymentMethod || "Bank Transfer").trim().slice(0, 40),
    expenseDate: data.expenseDate || todayKey(),
    status: "PAID",
    notes: (data.notes || "").trim().slice(0, 500),
    createdByUid: u.uid,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  batch.set(doc(collection(dbInstance, "companies", company.id, "transactions")), {
    companyId: company.id,
    transactionType: "EXPENSE",
    referenceType: "EXPENSE",
    referenceId: ref.id,
    summary: `${data.category} · ${data.vendor}`.slice(0, 240),
    amountMinor: amount + tax,
    currencyCode: company.currencyCode,
    actorUid: u.uid,
    createdAt: serverTimestamp(),
  });
  await batch.commit();
  await logAudit(company.id, actorRole, "EXPENSE_RECORDED", "EXPENSE", ref.id, `Recorded expense ${data.vendor}`);
}

export async function saveEmployee(company, existingId, data, actorRole) {
  const col = collection(dbInstance, "companies", company.id, "employees");
  const payload = {
    companyId: company.id,
    employeeCode: data.employeeCode.trim().toUpperCase().slice(0, 40),
    fullName: data.fullName.trim().slice(0, 120),
    email: data.email.trim().slice(0, 200),
    phone: (data.phone || "").trim().slice(0, 40),
    designation: (data.designation || "Staff").trim().slice(0, 100),
    department: (data.department || "General").trim().slice(0, 100),
    joiningDate: data.joiningDate || todayKey(),
    employmentStatus: data.employmentStatus || "ACTIVE",
    linkedUid: (data.linkedUid || "").trim().slice(0, 128),
    updatedAt: serverTimestamp(),
  };
  if (!existingId) {
    const ref = doc(col);
    await setDoc(ref, { ...payload, createdAt: serverTimestamp() });
    await logAudit(company.id, actorRole, "EMPLOYEE_ADDED", "EMPLOYEE", ref.id, `Added ${payload.fullName}`);
  } else {
    await updateDoc(doc(col, existingId), payload);
    await logAudit(company.id, actorRole, "EMPLOYEE_UPDATED", "EMPLOYEE", existingId, `Updated ${payload.fullName}`);
  }
}

export async function createTask(companyId, data, actorRole) {
  const u = reqUser();
  const ref = doc(collection(dbInstance, "companies", companyId, "tasks"));
  await setDoc(ref, {
    companyId,
    title: data.title.trim().slice(0, 160),
    description: (data.description || "").trim().slice(0, 1000),
    assigneeEmployeeId: (data.assigneeEmployeeId || "").slice(0, 128),
    assigneeUid: (data.assigneeUid || u.uid).slice(0, 128),
    assigneeName: (data.assigneeName || userDisplay(u)).slice(0, 120),
    creatorUid: u.uid,
    priority: data.priority || "MEDIUM",
    dueDate: data.dueDate || todayKey(),
    status: "TODO",
    employeeNote: "",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await logAudit(companyId, actorRole, "TASK_CREATED", "TASK", ref.id, `Assigned ${data.title.trim()}`);
}

export async function updateTaskStatus(companyId, taskId, status, employeeNote = "") {
  await updateDoc(doc(dbInstance, "companies", companyId, "tasks", taskId), {
    status,
    employeeNote: String(employeeNote || "").slice(0, 500),
    updatedAt: serverTimestamp(),
  });
}

export async function reviewLeave(companyId, leaveId, status, note = "") {
  const u = reqUser();
  await updateDoc(doc(dbInstance, "companies", companyId, "leaveRequests", leaveId), {
    status,
    reviewerUid: u.uid,
    reviewNote: String(note).slice(0, 400),
    updatedAt: serverTimestamp(),
  });
}

export async function checkInAttendance(companyId, emp, status = "PRESENT", note = "") {
  const u = reqUser();
  const dateKey = todayKey();
  const ref = doc(dbInstance, "companies", companyId, "attendance", `${u.uid}_${dateKey}`);
  await setDoc(ref, {
    companyId,
    employeeId: emp?.id || u.uid,
    employeeUid: u.uid,
    employeeName: emp?.fullName || userDisplay(u),
    dateKey,
    status,
    checkInTime: new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }),
    checkOutTime: "",
    totalMinutes: 0,
    notes: String(note || "").slice(0, 300),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
}

export async function checkOutAttendance(companyId, attId) {
  await updateDoc(doc(dbInstance, "companies", companyId, "attendance", attId), {
    checkOutTime: new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }),
    totalMinutes: 480,
    notes: "Checked out via web",
    updatedAt: serverTimestamp(),
  });
}

export async function applyLeave(companyId, emp, data) {
  const u = reqUser();
  await setDoc(doc(collection(dbInstance, "companies", companyId, "leaveRequests")), {
    companyId,
    employeeId: emp?.id || u.uid,
    employeeUid: u.uid,
    employeeName: emp?.fullName || userDisplay(u),
    leaveType: data.leaveType || "CASUAL",
    startDate: data.startDate || todayKey(),
    endDate: data.endDate || todayKey(),
    reason: data.reason.trim().slice(0, 500),
    status: "PENDING",
    reviewerUid: "",
    reviewNote: "",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
}

export async function updateRoleConfig(companyId, roleCfg, actorRole) {
  await updateDoc(doc(dbInstance, "companies", companyId, "roles", roleCfg.roleKey), {
    financialDataRead: !!roleCfg.financialDataRead,
    financialDataWrite: !!roleCfg.financialDataWrite,
    employeesRead: !!roleCfg.employeesRead,
    employeesWrite: !!roleCfg.employeesWrite,
    payrollRead: !!roleCfg.payrollRead,
    payrollWrite: !!roleCfg.payrollWrite,
    inventoryRead: !!roleCfg.inventoryRead,
    inventoryWrite: !!roleCfg.inventoryWrite,
    invoicesRead: !!roleCfg.invoicesRead,
    invoicesWrite: !!roleCfg.invoicesWrite,
    reportsRead: !!roleCfg.reportsRead,
    settingsWrite: !!roleCfg.settingsWrite,
    updatedAt: serverTimestamp(),
  });
  await logAudit(companyId, actorRole, "ROLE_UPDATED", "ROLE", roleCfg.roleKey, `Updated ${roleCfg.label} permissions`);
}

export async function updateCompanySettings(companyId, data, actorRole) {
  const u = reqUser();
  const batch = writeBatch(dbInstance);
  batch.update(doc(dbInstance, "companies", companyId), {
    name: data.name.trim().slice(0, 120),
    legalName: (data.legalName || "").trim().slice(0, 160),
    category: data.category.slice(0, 60),
    operatingMode: data.operatingMode,
    contactEmail: (data.contactEmail || "").trim().slice(0, 200),
    contactPhone: (data.contactPhone || "").trim().slice(0, 40),
    address: (data.address || "").trim().slice(0, 300),
    taxId: (data.taxId || "").trim().slice(0, 60),
    currencyCode: data.currencyCode.trim().toUpperCase().slice(0, 3),
    currencySymbol: data.currencySymbol.trim().slice(0, 5),
    taxRegime: data.taxRegime,
    defaultTaxRateBps: Math.min(5000, Math.max(0, Math.floor(data.defaultTaxRateBps || 0))),
    fiscalYearStartMonth: Math.min(12, Math.max(1, Math.floor(data.fiscalYearStartMonth || 4))),
    invoicePrefix: data.invoicePrefix.trim().toUpperCase().slice(0, 12) || "INV",
    status: "ACTIVE",
    updatedAt: serverTimestamp(),
  });
  batch.update(doc(dbInstance, "users", u.uid, "companyLinks", companyId), {
    companyName: data.name.trim().slice(0, 120),
    category: data.category.slice(0, 60),
    operatingMode: data.operatingMode,
    updatedAt: serverTimestamp(),
  });
  await batch.commit();
  await logAudit(companyId, actorRole, "SETTINGS_UPDATED", "COMPANY", companyId, `Updated settings for ${data.name.trim()}`);
}

export async function selectFixedPlan(company, tier, cycle, actorRole) {
  const spec = FIXED_PLANS.find((p) => p.tier === tier) || FIXED_PLANS[0];
  const price = cycle === "ANNUAL" ? spec.annualMonthlyPriceMinor : spec.monthlyPriceMinor;
  const batch = writeBatch(dbInstance);
  batch.set(doc(dbInstance, "companies", company.id, "subscriptions", "current"), {
    companyId: company.id,
    planTier: spec.tier,
    billingCycle: cycle,
    maxEmployees: spec.maxEmployees,
    maxProducts: spec.maxProducts,
    maxBranches: spec.maxBranches,
    maxMonthlyInvoices: spec.maxMonthlyInvoices,
    maxWorkspaces: spec.maxWorkspaces,
    estimatedPriceMinor: price,
    currencyCode: "USD",
    paymentGatewayStatus: "NOT_CONFIGURED_DEFERRED",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  batch.update(doc(dbInstance, "companies", company.id), {
    planTier: spec.tier,
    updatedAt: serverTimestamp(),
  });
  await batch.commit();
  await logAudit(company.id, actorRole, "PLAN_SELECTED", "SUBSCRIPTION", "current", `Selected ${spec.label} (${cycle})`);
}

export async function saveCustomPlanQuote(company, input, submitRequest, notes, actorRole) {
  const u = reqUser();
  const est = calculateCustomPlan(input);
  const ref = doc(collection(dbInstance, "companies", company.id, "customPlanQuotes"));
  await setDoc(ref, {
    companyId: company.id,
    requestedByUid: u.uid,
    employeeCount: Math.floor(input.employeeCount),
    skuCapacity: Math.floor(input.skuCapacity),
    branchCount: Math.floor(input.branchCount),
    monthlyInvoiceVolume: Math.floor(input.monthlyInvoiceVolume),
    workspaceCount: Math.floor(input.workspaceCount),
    extendedAuditRetention: !!input.extendedAuditRetention,
    multiLevelApprovals: !!input.multiLevelApprovals,
    customRoleTemplates: !!input.customRoleTemplates,
    billingCycle: input.billingCycle,
    currencyCode: "USD",
    estimatedMonthlyMinor: est.netMonthlyMinor,
    estimatedAnnualMinor: est.netAnnualMinor,
    discountPercent: est.volumeDiscountPercent,
    status: submitRequest ? "QUOTE_REQUESTED" : "DRAFT",
    notes: String(notes || "").slice(0, 600),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await logAudit(company.id, actorRole, "CUSTOM_QUOTE_SAVED", "QUOTE", ref.id, submitRequest ? "Submitted custom enterprise quote" : "Saved custom quote draft");
}

export async function markNotificationRead(companyId, notifId) {
  await updateDoc(doc(dbInstance, "companies", companyId, "notifications", notifId), {
    status: "READ",
    updatedAt: serverTimestamp(),
  });
}
