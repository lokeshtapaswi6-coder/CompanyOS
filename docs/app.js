import {
  WALK_IN_CUSTOMER_ID,
  BUSINESS_CATEGORIES,
  OPERATING_MODES,
  TAX_REGIMES,
  SUPPORTED_CURRENCIES,
  FIXED_PLANS,
  recommendOperatingMode,
  supportsBarcodeScanning,
  normalizeScannedBarcode,
  calculateInvoiceTotals,
  calculateCustomPlan,
  formatMinor,
  formatUsdRef,
  parseMajorToMinor,
  todayKey,
} from "./calculators.js";
import {
  DEFAULT_PROJECT_ID,
  DEFAULT_DATABASE_ID,
  hasBundledFirebaseConfig,
  loadSavedFirebaseConfig,
  saveFirebaseConfig,
  clearFirebaseConfig,
  parseFirebaseSnippet,
} from "./firebase-config.js";
import {
  initFirebaseClient,
  subscribeAuth,
  signInWithGoogle,
  signOutUser,
  syncUserProfile,
  saveLastActiveCompany,
  observeDoc,
  observeCol,
  qConstraints,
  createCompanyWorkspace,
  saveProduct,
  adjustStockAtomic,
  saveCustomer,
  createQuickSaleAtomic,
  recordInvoicePayment,
  voidInvoice,
  recordExpense,
  saveEmployee,
  createTask,
  updateTaskStatus,
  reviewLeave,
  checkInAttendance,
  checkOutAttendance,
  applyLeave,
  updateRoleConfig,
  updateCompanySettings,
  selectFixedPlan,
  saveCustomPlanQuote,
  markNotificationRead,
} from "./firebase-service.js";

const THEME_KEY = "companyos_web_dark_mode";

const state = {
  darkMode: localStorage.getItem(THEME_KEY) === "1",
  config: loadSavedFirebaseConfig(),
  showConfigEditor: false,
  booting: true,
  authError: "",
  user: null,
  profile: null,
  links: [],
  linksLoaded: false,
  activeCompanyId: "",
  showOnboarding: false,
  wizardStep: 0,
  wizard: {
    name: "",
    legalName: "",
    email: "",
    phone: "",
    address: "",
    taxId: "",
    category: BUSINESS_CATEGORIES[0],
    mode: recommendOperatingMode(BUSINESS_CATEGORIES[0]),
    currencyCode: "INR",
    currencySymbol: "₹",
    taxRegime: "GST",
    taxPercent: "18",
    fyMonth: "4",
    prefix: "INV",
  },
  route: "dashboard",
  empRoute: "tasks",
  sidebarOpen: false,
  company: null,
  roles: [],
  products: [],
  movements: [],
  customers: [],
  invoices: [],
  expenses: [],
  transactions: [],
  employees: [],
  attendance: [],
  leaves: [],
  tasks: [],
  payslips: [],
  notifications: [],
  auditLogs: [],
  subscription: null,
  customQuotes: [],
  productQuery: "",
  invTab: "products",
  salesTab: "bills",
  customPlanInput: {
    employeeCount: 50,
    skuCapacity: 5000,
    branchCount: 3,
    monthlyInvoiceVolume: 1000,
    workspaceCount: 2,
    extendedAuditRetention: false,
    multiLevelApprovals: false,
    customRoleTemplates: false,
    billingCycle: "MONTHLY",
  },
  planCycle: "MONTHLY",
  error: "",
};

let authUnsub = null;
let sessionUnsubs = [];
let tenantUnsubs = [];
let activeTenantKey = "";
let scannerStream = null;

function applyTheme() {
  document.documentElement.setAttribute("data-theme", state.darkMode ? "dark" : "light");
}

function el(tag, attrs = {}, children = []) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v === undefined || v === null || v === false) continue;
    if (k === "class") node.className = v;
    else if (k === "text") node.textContent = String(v);
    else if (k === "checked") node.checked = !!v;
    else if (k === "value") node.value = String(v);
    else if (k.startsWith("on") && typeof v === "function") {
      node.addEventListener(k.slice(2).toLowerCase(), v);
    } else if (v === true) {
      node.setAttribute(k, "");
    } else {
      node.setAttribute(k, String(v));
    }
  }
  const list = Array.isArray(children) ? children : [children];
  for (const c of list) {
    if (c === null || c === undefined || c === false) continue;
    node.appendChild(typeof c === "string" || typeof c === "number" ? document.createTextNode(String(c)) : c);
  }
  return node;
}

function brandLogo(small = false) {
  const box = el("div", { class: small ? "brand-mark brand-mark-sm" : "brand-mark" });
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("width", small ? "22" : "36");
  svg.setAttribute("height", small ? "22" : "36");
  svg.setAttribute("fill", "none");
  svg.setAttribute("stroke", "#FFFFFF");
  svg.setAttribute("stroke-width", "2.4");
  svg.setAttribute("stroke-linecap", "round");
  svg.setAttribute("stroke-linejoin", "round");
  const path = document.createElementNS("http://www.w3.org/2000/svg", "path");
  path.setAttribute("d", "M12 12c-2-2.67-4-4-6-4a4 4 0 1 0 0 8c2 0 4-1.33 6-4Zm0 0c2 2.67 4 4 6 4a4 4 0 0 0 0-8c-2 0-4 1.33-6 4Z");
  svg.appendChild(path);
  box.appendChild(svg);
  return box;
}

const ICON_PATHS = {
  dashboard: ["M3 3h7v7H3z", "M14 3h7v7h-7z", "M14 14h7v7h-7z", "M3 14h7v7H3z"],
  inventory: ["M21 8l-9-5-9 5v8l9 5 9-5V8z", "M3 8l9 5 9-5", "M12 13v9"],
  sales: ["M6 2h12v20l-3-2-3 2-3-2-3 2V2z", "M9 8h6", "M9 12h6", "M9 16h4"],
  finance: ["M21 7H3v12h18V7z", "M3 7l2-3h14l2 3", "M16 13h2"],
  employees: ["M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2", "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z", "M22 21v-2a4 4 0 0 0-3-3.87", "M16 3.13a4 4 0 0 1 0 7.75"],
  tasks: ["M9 11l3 3L22 4", "M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"],
  reports: ["M18 20V10", "M12 20V4", "M6 20v-6"],
  roles: ["M12 2l8 4v6c0 5-3.5 9-8 10-4.5-1-8-5-8-10V6l8-4z", "M9 12l2 2 4-4"],
  plans: ["M2 20h20", "M4 16l2-9 6 5 6-5 2 9H4z"],
  audit: ["M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z", "M14 2v6h6", "M8 13h8", "M8 17h6"],
  settings: ["M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z", "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h.01a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v.01a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"],
  bell: ["M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9", "M13.73 21a2 2 0 0 1-3.46 0"],
  menu: ["M3 6h18", "M3 12h18", "M3 18h18"],
  close: ["M18 6L6 18", "M6 6l12 12"],
  logout: ["M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4", "M16 17l5-5-5-5", "M21 12H9"],
  scan: ["M3 7V5a2 2 0 0 1 2-2h2", "M17 3h2a2 2 0 0 1 2 2v2", "M21 17v2a2 2 0 0 1-2 2h-2", "M7 21H5a2 2 0 0 1-2-2v-2", "M7 12h10"],
  plus: ["M12 5v14", "M5 12h14"],
  download: ["M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "M7 10l5 5 5-5", "M12 15V3"],
  trend: ["M23 6l-9.5 9.5-5-5L1 18", "M17 6h6v6"],
  alert: ["M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z", "M12 9v4", "M12 17h.01"],
  moon: ["M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"],
};

function icon(name, large = false) {
  const wrap = el("span", { class: large ? "ico ico-lg" : "ico", "aria-hidden": "true" });
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("width", large ? "20" : "18");
  svg.setAttribute("height", large ? "20" : "18");
  svg.setAttribute("fill", "none");
  svg.setAttribute("stroke", "currentColor");
  svg.setAttribute("stroke-width", "2");
  svg.setAttribute("stroke-linecap", "round");
  svg.setAttribute("stroke-linejoin", "round");
  for (const d of ICON_PATHS[name] || ICON_PATHS.dashboard) {
    const path = document.createElementNS("http://www.w3.org/2000/svg", "path");
    path.setAttribute("d", d);
    svg.appendChild(path);
  }
  wrap.appendChild(svg);
  return wrap;
}

async function withBusy(btn, busyLabel, fn) {
  if (!btn || btn.disabled) return;
  const origNodes = Array.from(btn.childNodes);
  btn.disabled = true;
  btn.replaceChildren(
    el("span", { class: "spinner spinner-sm", "aria-hidden": "true" }),
    document.createTextNode(busyLabel || "Saving…")
  );
  try {
    await fn();
  } finally {
    if (btn.isConnected) {
      btn.disabled = false;
      btn.replaceChildren(...origNodes);
    }
  }
}

function toast(message) {
  const root = document.getElementById("toast-root");
  if (!root) return;
  const item = el("div", { class: "toast", text: message });
  root.appendChild(item);
  setTimeout(() => item.remove(), 3600);
}

function closeModal() {
  stopScannerCamera();
  const root = document.getElementById("modal-root");
  if (root) root.replaceChildren();
}

function stopScannerCamera() {
  if (scannerStream) {
    scannerStream.getTracks().forEach((t) => t.stop());
    scannerStream = null;
  }
}

function openModal(title, bodyNodes, footerNodes = []) {
  closeModal();
  const root = document.getElementById("modal-root");
  const backdrop = el("div", {
    class: "modal-backdrop",
    onClick: (e) => { if (e.target === backdrop) closeModal(); },
  }, [
    el("div", { class: "modal-panel", role: "dialog", "aria-modal": "true", "aria-label": title }, [
      el("div", { class: "row-between" }, [
        el("h3", { text: title }),
        el("button", { class: "icon-btn", "aria-label": "Close", onClick: closeModal }, [icon("close")]),
      ]),
      el("div", { class: "stack" }, bodyNodes),
      footerNodes.length ? el("div", { class: "row", style: "justify-content:flex-end;margin-top:6px" }, footerNodes) : null,
    ]),
  ]);
  root.appendChild(backdrop);
}

function confirmModal(title, message, confirmLabel, onConfirm, danger = true) {
  openModal(
    title,
    [el("p", { class: "text-sm", style: "margin:0;color:var(--text)", text: message })],
    [
      el("button", { class: "btn btn-outline", onClick: closeModal, text: "Cancel" }),
      el("button", {
        class: danger ? "btn btn-danger" : "btn btn-primary",
        text: confirmLabel,
        onClick: (e) => withBusy(e.currentTarget, "Working…", async () => {
          await onConfirm();
          closeModal();
        }),
      }),
    ]
  );
}

function renderErrorBanner(msg, onRetry = null, onDismiss = null) {
  return el("div", { class: "alert-banner", role: "alert" }, [
    el("div", { class: "row", style: "flex:1;min-width:180px" }, [
      icon("alert"),
      el("span", { text: msg }),
    ]),
    (onRetry || onDismiss)
      ? el("div", { class: "row" }, [
          onRetry ? el("button", { class: "btn btn-outline btn-sm", onClick: onRetry, text: "Retry" }) : null,
          onDismiss ? el("button", { class: "btn btn-ghost btn-sm", onClick: onDismiss, text: "Dismiss" }) : null,
        ])
      : null,
  ]);
}

function barRow(label, valueText, pct, color) {
  const safePct = Math.min(100, Math.max(0, Number(pct) || 0));
  return el("div", { class: "bar-row" }, [
    el("div", { class: "bar-meta" }, [
      el("span", { text: label }),
      el("strong", { class: "mono", text: valueText }),
    ]),
    el("div", { class: "bar-track" }, [
      el("div", { class: "bar-fill", style: `width:${safePct}%;background:${color}` }),
    ]),
  ]);
}

function renderLoadingSkeleton() {
  return el("div", { class: "skeleton-shell", "aria-label": "Loading CompanyOS", "aria-busy": "true" }, [
    el("div", { class: "skeleton skeleton-banner" }),
    el("div", { class: "kpi-grid" }, [
      el("div", { class: "skeleton skeleton-card" }),
      el("div", { class: "skeleton skeleton-card" }),
      el("div", { class: "skeleton skeleton-card" }),
      el("div", { class: "skeleton skeleton-card" }),
    ]),
    el("div", { class: "skeleton skeleton-panel" }),
  ]);
}

// Escape key closes open modal/scanner or mobile sidebar
document.addEventListener("keydown", (e) => {
  if (e.key !== "Escape") return;
  const modalRoot = document.getElementById("modal-root");
  if (modalRoot && modalRoot.lastElementChild) {
    stopScannerCamera();
    modalRoot.lastElementChild.remove();
    return;
  }
  if (state.sidebarOpen) {
    state.sidebarOpen = false;
    render();
  }
});

function badge(text, tone = "slate") {
  return el("span", { class: `badge badge-${tone}`, text });
}

function emptyState(title, desc, actionLabel, onAction) {
  return el("div", { class: "card empty-state" }, [
    el("h3", { text: title }),
    el("p", { text: desc }),
    actionLabel && onAction ? el("button", { class: "btn btn-primary", onClick: onAction, text: actionLabel }) : null,
  ]);
}

function activeLink() {
  if (!state.links.length) return null;
  return state.links.find((l) => l.companyId === state.activeCompanyId)
    || state.links.find((l) => l.companyId === state.profile?.lastActiveCompanyId)
    || state.links[0];
}

function activeRole() {
  return activeLink()?.role || "OWNER";
}

function isAdminOrOwner() {
  const r = activeRole();
  return r === "OWNER" || r === "ADMINISTRATOR";
}

function isBarcodeEnabled() {
  const c = state.company;
  if (!c) return false;
  return supportsBarcodeScanning(c.category || "", c.operatingMode || "");
}

function money(minor) {
  return formatMinor(minor, state.company?.currencySymbol || "₹", state.company?.currencyCode || "INR");
}

function clearUnsubs(list) {
  while (list.length) {
    try { list.pop()(); } catch {}
  }
}

function detachTenantListeners() {
  clearUnsubs(tenantUnsubs);
  activeTenantKey = "";
  state.company = null;
  state.roles = [];
  state.products = [];
  state.movements = [];
  state.customers = [];
  state.invoices = [];
  state.expenses = [];
  state.transactions = [];
  state.employees = [];
  state.attendance = [];
  state.leaves = [];
  state.tasks = [];
  state.payslips = [];
  state.notifications = [];
  state.auditLogs = [];
  state.subscription = null;
  state.customQuotes = [];
}

function attachTenantListeners() {
  const link = activeLink();
  const uid = state.user?.uid;
  if (!link || !uid) {
    detachTenantListeners();
    return;
  }
  const key = `${uid}:${link.companyId}:${link.role}`;
  if (key === activeTenantKey) return;
  detachTenantListeners();
  activeTenantKey = key;
  const cid = link.companyId;
  const role = link.role;
  const onErr = (label) => (err) => {
    console.error(`[CompanyOS] Listener error (${label}):`, err);
    state.error = `${label}: ${err?.message || "Unable to sync company data."}`;
    render();
  };

  tenantUnsubs.push(observeDoc(["companies", cid], (d) => { state.company = d; render(); }, onErr("company")));

  if (role === "EMPLOYEE") {
    // Strictly isolated Employee Portal listeners
    tenantUnsubs.push(observeCol(["companies", cid, "tasks"], [qConstraints.where("assigneeUid", "==", uid)], (d) => { state.tasks = d; render(); }, onErr("tasks")));
    tenantUnsubs.push(observeCol(["companies", cid, "attendance"], [qConstraints.where("employeeUid", "==", uid)], (d) => { state.attendance = d; render(); }, onErr("attendance")));
    tenantUnsubs.push(observeCol(["companies", cid, "leaves"], [qConstraints.where("employeeUid", "==", uid)], (d) => { state.leaves = d; render(); }, onErr("leaves")));
    tenantUnsubs.push(observeCol(["companies", cid, "payslips"], [qConstraints.where("employeeUid", "==", uid), qConstraints.where("status", "in", ["APPROVED", "PAID"])], (d) => { state.payslips = d; render(); }, onErr("payslips")));
    return;
  }

  tenantUnsubs.push(observeCol(["companies", cid, "roles"], [], (d) => { state.roles = d; render(); }, onErr("roles")));
  tenantUnsubs.push(observeCol(["companies", cid, "products"], [], (d) => { state.products = d; render(); }, onErr("products")));
  tenantUnsubs.push(observeCol(["companies", cid, "inventoryMovements"], [qConstraints.orderBy("createdAt", "desc"), qConstraints.limit(60)], (d) => { state.movements = d; render(); }, onErr("inventoryMovements")));
  tenantUnsubs.push(observeCol(["companies", cid, "customers"], [], (d) => { state.customers = d; render(); }, onErr("customers")));
  tenantUnsubs.push(observeCol(["companies", cid, "invoices"], [qConstraints.orderBy("createdAt", "desc"), qConstraints.limit(80)], (d) => { state.invoices = d; render(); }, onErr("invoices")));
  tenantUnsubs.push(observeCol(["companies", cid, "employees"], [], (d) => { state.employees = d; render(); }, onErr("employees")));
  tenantUnsubs.push(observeCol(["companies", cid, "attendance"], [qConstraints.limit(80)], (d) => { state.attendance = d; render(); }, onErr("attendance")));
  tenantUnsubs.push(observeCol(["companies", cid, "leaves"], [qConstraints.limit(80)], (d) => { state.leaves = d; render(); }, onErr("leaves")));
  tenantUnsubs.push(observeCol(["companies", cid, "tasks"], [qConstraints.limit(80)], (d) => { state.tasks = d; render(); }, onErr("tasks")));
  tenantUnsubs.push(observeCol(["companies", cid, "notifications"], [qConstraints.where("recipientUid", "==", uid)], (d) => { state.notifications = d; render(); }, onErr("notifications")));

  if (role === "OWNER" || role === "ADMINISTRATOR") {
    tenantUnsubs.push(observeCol(["companies", cid, "expenses"], [qConstraints.orderBy("createdAt", "desc"), qConstraints.limit(80)], (d) => { state.expenses = d; render(); }, onErr("expenses")));
    tenantUnsubs.push(observeCol(["companies", cid, "transactions"], [qConstraints.orderBy("createdAt", "desc"), qConstraints.limit(80)], (d) => { state.transactions = d; render(); }, onErr("transactions")));
    tenantUnsubs.push(observeCol(["companies", cid, "auditLogs"], [qConstraints.orderBy("createdAt", "desc"), qConstraints.limit(80)], (d) => { state.auditLogs = d; render(); }, onErr("auditLogs")));
    tenantUnsubs.push(observeDoc(["companies", cid, "subscriptions", "current"], (d) => { state.subscription = d; render(); }, onErr("subscription")));
    if (role === "OWNER") {
      tenantUnsubs.push(observeCol(["companies", cid, "customPlanQuotes"], [qConstraints.orderBy("createdAt", "desc"), qConstraints.limit(30)], (d) => { state.customQuotes = d; render(); }, onErr("customPlanQuotes")));
    }
  }
}

async function bootFirebase() {
  if (!state.config) {
    state.booting = false;
    render();
    return;
  }
  state.booting = true;
  render();
  try {
    await initFirebaseClient(state.config);
    if (authUnsub) authUnsub();
    authUnsub = subscribeAuth(async (user) => {
      clearUnsubs(sessionUnsubs);
      detachTenantListeners();
      state.user = user;
      state.links = [];
      state.linksLoaded = false;
      state.error = "";
      state.booting = false;

      if (!user) {
        render();
        return;
      }

      state.wizard.email = user.email || "";
      try { await syncUserProfile(); } catch (e) { state.error = e.message || "Profile sync failed."; }

      sessionUnsubs.push(
        observeDoc(["users", user.uid], (p) => {
          state.profile = p;
          if (!state.activeCompanyId && p?.lastActiveCompanyId) state.activeCompanyId = p.lastActiveCompanyId;
          attachTenantListeners();
          render();
        })
      );
      sessionUnsubs.push(
        observeCol(["users", user.uid, "companyLinks"], [], (rows) => {
          state.links = rows.filter((r) => r.status === "ACTIVE").sort((a, b) => (a.companyName || "").localeCompare(b.companyName || ""));
          state.linksLoaded = true;
          attachTenantListeners();
          render();
        }, (err) => {
          state.linksLoaded = true;
          state.error = err?.message || "Unable to load workspaces.";
          render();
        })
      );
      render();
    });
  } catch (err) {
    state.booting = false;
    state.authError = err?.message || "Failed to initialize Firebase.";
    state.showConfigEditor = true;
    render();
  }
}

// ---------- Modals ----------
function openBarcodeScanner(onCode, stackOnTop = false) {
  const input = el("input", { class: "input mono", placeholder: "EAN / UPC / Code 128 / QR", autofocus: true });
  const status = el("div", { class: "text-xs muted", text: "Starting camera if supported by this browser…" });
  const video = el("video", { class: "scanner-video", autoplay: true, muted: true, playsinline: true });

  let backdrop = null;
  const closeScanner = () => {
    stopScannerCamera();
    if (stackOnTop && backdrop) backdrop.remove();
    else closeModal();
  };

  const submitCode = (raw) => {
    const clean = normalizeScannedBarcode(raw);
    if (!clean) return;
    closeScanner();
    onCode(clean);
  };

  const bodyNodes = [
    video,
    status,
    el("div", { class: "row" }, [
      el("div", { style: "flex:1" }, [input]),
      el("button", { class: "btn btn-primary", onClick: () => submitCode(input.value), text: "Use Code" }),
    ]),
  ];
  const footerNodes = [el("button", { class: "btn btn-outline", onClick: closeScanner, text: "Close" })];

  if (stackOnTop) {
    const root = document.getElementById("modal-root");
    backdrop = el("div", {
      class: "modal-backdrop",
      style: "z-index:1100",
      onClick: (e) => { if (e.target === backdrop) closeScanner(); },
    }, [
      el("div", { class: "modal-panel", role: "dialog", "aria-modal": "true", "aria-label": "Scan Product Barcode" }, [
        el("div", { class: "row-between" }, [
          el("h3", { text: "Scan Product Barcode" }),
          el("button", { class: "icon-btn", "aria-label": "Close", onClick: closeScanner }, [icon("close")]),
        ]),
        el("div", { class: "stack" }, bodyNodes),
        el("div", { class: "row", style: "justify-content:flex-end;margin-top:6px" }, footerNodes),
      ]),
    ]);
    root.appendChild(backdrop);
  } else {
    openModal("Scan Product Barcode", bodyNodes, footerNodes);
  }

  (async () => {
    if (!navigator.mediaDevices?.getUserMedia) {
      status.textContent = "Camera unavailable in this browser. Enter barcode manually above.";
      video.style.display = "none";
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } });
      scannerStream = stream;
      video.srcObject = stream;
      if (!("BarcodeDetector" in window)) {
        status.textContent = "Camera active — auto-detection isn't supported in this browser, so type the barcode below.";
        return;
      }
      const detector = new window.BarcodeDetector({
        formats: ["ean_13", "ean_8", "upc_a", "upc_e", "code_128", "code_39", "qr_code", "data_matrix"],
      });
      status.textContent = "Point camera at a barcode…";
      const tick = async () => {
        if (!scannerStream) return;
        try {
          const found = await detector.detect(video);
          if (found?.length && found[0].rawValue) {
            submitCode(found[0].rawValue);
            return;
          }
        } catch {}
        requestAnimationFrame(() => setTimeout(tick, 220));
      };
      tick();
    } catch {
      status.textContent = "Camera permission denied or unavailable. Enter the barcode manually above.";
      video.style.display = "none";
    }
  })();
}

function openProductModal(existing = null, prefillSku = "") {
  const bEnabled = isBarcodeEnabled();
  const nameIn = el("input", { class: "input", value: existing?.name || "", placeholder: "e.g. Paracetamol 500mg" });
  const skuIn = el("input", { class: "input mono", value: prefillSku || existing?.sku || "", placeholder: bEnabled ? "Barcode / SKU" : "SKU-001" });
  const catIn = el("input", { class: "input", value: existing?.category || "General" });
  const unitIn = el("input", { class: "input", value: existing?.unit || "pcs" });
  const buyIn = el("input", { class: "input", type: "number", step: "0.01", value: existing ? (existing.purchasePriceMinor / 100).toFixed(2) : "" });
  const sellIn = el("input", { class: "input", type: "number", step: "0.01", value: existing ? (existing.sellingPriceMinor / 100).toFixed(2) : "" });
  const stockIn = el("input", { class: "input", type: "number", value: existing ? String(existing.stockQuantity) : "0" });
  const lowIn = el("input", { class: "input", type: "number", value: existing ? String(existing.lowStockThreshold) : "5" });
  const taxIn = el("input", { class: "input", type: "number", step: "0.5", value: existing ? String((existing.taxRateBps || 0) / 100) : String((state.company?.defaultTaxRateBps || 0) / 100) });

  const skuRow = el("div", { class: "row", style: "flex-wrap:nowrap" }, [
    el("div", { style: "flex:1" }, [skuIn]),
    bEnabled
      ? el("button", {
          class: "btn btn-outline btn-sm",
          onClick: () => openBarcodeScanner((code) => {
            skuIn.value = code;
            toast(`Barcode ${code} filled.`);
          }, true),
          text: "Scan",
        })
      : null,
  ]);

  openModal(
    existing ? "Edit Product" : "Add Product",
    [
      el("div", { class: "field" }, [el("label", { text: "Name *" }), nameIn]),
      el("div", { class: "grid-2" }, [
        el("div", { class: "field" }, [el("label", { text: bEnabled ? "SKU / Barcode *" : "SKU / Code *" }), skuRow]),
        el("div", { class: "field" }, [el("label", { text: "Unit" }), unitIn]),
      ]),
      el("div", { class: "field" }, [el("label", { text: "Category" }), catIn]),
      el("div", { class: "grid-2" }, [
        el("div", { class: "field" }, [el("label", { text: "Purchase Price" }), buyIn]),
        el("div", { class: "field" }, [el("label", { text: "Selling Price" }), sellIn]),
      ]),
      el("div", { class: "grid-3" }, [
        !existing ? el("div", { class: "field" }, [el("label", { text: "Opening Stock" }), stockIn]) : null,
        el("div", { class: "field" }, [el("label", { text: "Low Alert" }), lowIn]),
        el("div", { class: "field" }, [el("label", { text: "Tax %" }), taxIn]),
      ]),
    ],
    [
      el("button", { class: "btn btn-outline", onClick: closeModal, text: "Cancel" }),
      el("button", {
        class: "btn btn-primary",
        text: "Save",
        onClick: (e) => withBusy(e.currentTarget, "Saving…", async () => {
          try {
            await saveProduct(state.company.id, existing?.id || null, {
              name: nameIn.value,
              sku: skuIn.value,
              category: catIn.value,
              unit: unitIn.value,
              purchasePriceMinor: parseMajorToMinor(buyIn.value),
              sellingPriceMinor: parseMajorToMinor(sellIn.value),
              stockQuantity: Number(stockIn.value || 0),
              lowStockThreshold: Number(lowIn.value || 5),
              taxRateBps: Math.round((Number(taxIn.value) || 0) * 100),
            }, activeRole());
            closeModal();
            toast(existing ? "Product updated." : "Product saved.");
          } catch (err) { toast(err.message || "Could not save product."); }
        }),
      }),
    ]
  );
}

function openQuickSaleModal() {
  if (!state.company) return toast("Workspace is still loading.");
  const bEnabled = isBarcodeEnabled();
  const lines = [];
  let method = "Cash";
  let paidImmediately = true;
  let deductStock = true;
  const labelIn = el("input", { class: "input", placeholder: "Optional name or phone" });
  const notesIn = el("input", { class: "input", placeholder: "Optional note / Rx ref" });
  const descIn = el("input", { class: "input", placeholder: "Item name" });
  const qtyIn = el("input", { class: "input", type: "number", value: "1" });
  const priceIn = el("input", { class: "input", type: "number", step: "0.01", placeholder: "Price" });
  const taxIn = el("input", { class: "input", type: "number", step: "0.5", value: String((state.company.defaultTaxRateBps || 0) / 100) });
  const linesHost = el("div", { class: "stack" });
  const totalLabel = el("div", { class: "mono", style: "font-weight:800;color:var(--emerald-700)" });

  const redrawLines = () => {
    const totals = calculateInvoiceTotals(lines, state.company.taxRegime, false);
    linesHost.replaceChildren(
      ...lines.map((l, idx) =>
        el("div", { class: "row-between", style: "border-bottom:1px solid var(--border);padding:4px 0" }, [
          el("span", { class: "text-sm mono", text: `${l.description} × ${l.quantity} · ${money(l.unitPriceMinor * l.quantity)}` }),
          el("button", { class: "btn btn-ghost btn-sm", onClick: () => { lines.splice(idx, 1); redrawLines(); }, text: "Remove" }),
        ])
      )
    );
    totalLabel.textContent = `Total Bill: ${money(totals.grandTotalMinor)}`;
  };
  redrawLines();

  const addProductLine = (p) => {
    const found = lines.find((l) => l.productId === p.id);
    if (found) found.quantity += 1;
    else lines.push({
      productId: p.id, description: p.name, sku: p.sku,
      quantity: 1, unitPriceMinor: p.sellingPriceMinor, discountMinor: 0, taxRateBps: p.taxRateBps || 0,
    });
    redrawLines();
  };

  const quickButtons = state.products.filter((p) => p.status === "ACTIVE").slice(0, 6).map((p) =>
    el("button", { class: "btn btn-outline btn-sm", onClick: () => addProductLine(p), text: `${p.name} (${p.stockQuantity})` })
  );

  const methodRow = el("div", { class: "row" });
  const drawMethods = () => {
    methodRow.replaceChildren(
      ...["Cash", "UPI", "Card", "Due"].map((m) =>
        el("button", {
          class: `chip ${method === m ? "selected" : ""}`,
          onClick: () => { method = m; paidImmediately = m !== "Due"; drawMethods(); },
          text: m,
        })
      )
    );
  };
  drawMethods();

  openModal(
    "Quick Sale (Walk-in)",
    [
      el("p", { class: "text-sm muted", style: "margin:0", text: "No customer profile needed — bill retail, grocery, or medical walk-ins immediately." }),
      bEnabled
        ? el("button", {
            class: "btn btn-primary",
            onClick: () => openBarcodeScanner((code) => {
              const p = state.products.find((x) => x.status === "ACTIVE" && (x.sku || "").toUpperCase() === code);
              if (p) {
                addProductLine(p);
                toast(`Added ${p.name} to bill.`);
              } else {
                toast(`Barcode ${code} not found in stock yet.`);
              }
            }, true),
            text: "Scan Barcode",
          })
        : null,
      quickButtons.length ? el("div", { class: "row" }, quickButtons) : null,
      el("div", { class: "grid-2" }, [
        el("div", { class: "field" }, [el("label", { text: "Item Name" }), descIn]),
        el("div", { class: "field" }, [el("label", { text: `Price (${state.company.currencySymbol})` }), priceIn]),
      ]),
      el("div", { class: "grid-2" }, [
        el("div", { class: "field" }, [el("label", { text: "Qty" }), qtyIn]),
        el("div", { class: "field" }, [el("label", { text: "Tax %" }), taxIn]),
      ]),
      el("button", {
        class: "btn btn-outline",
        onClick: () => {
          if (!descIn.value.trim() || !priceIn.value) return;
          lines.push({
            productId: "", description: descIn.value.trim(), sku: "",
            quantity: Math.max(1, Number(qtyIn.value || 1)),
            unitPriceMinor: parseMajorToMinor(priceIn.value),
            discountMinor: 0,
            taxRateBps: Math.round((Number(taxIn.value) || 0) * 100),
          });
          descIn.value = ""; qtyIn.value = "1"; priceIn.value = "";
          redrawLines();
        },
        text: "+ Add Item to Bill",
      }),
      linesHost,
      totalLabel,
      el("div", { class: "field" }, [el("label", { text: "Payment Method" }), methodRow]),
      el("label", { class: "switch" }, [
        el("input", { type: "checkbox", checked: deductStock, onChange: (e) => { deductStock = e.target.checked; } }),
        el("span", { text: "Auto-deduct linked stock" }),
      ]),
      el("div", { class: "field" }, [el("label", { text: "Customer Name / Phone (Optional)" }), labelIn]),
      el("div", { class: "field" }, [el("label", { text: "Note (Optional)" }), notesIn]),
    ],
    [
      el("button", { class: "btn btn-outline", onClick: closeModal, text: "Cancel" }),
      el("button", {
        class: "btn btn-success",
        text: "Save Bill",
        onClick: (e) => withBusy(e.currentTarget, "Saving bill…", async () => {
          try {
            const num = await createQuickSaleAtomic(state.company, lines, {
              walkInLabel: labelIn.value,
              paymentMethod: method,
              paidImmediately,
              deductStock,
              notes: notesIn.value,
            }, activeRole());
            closeModal();
            toast(`Bill ${num} saved.`);
          } catch (err) { toast(err.message || "Could not save quick bill."); }
        }),
      }),
    ]
  );
}

function openCompanySwitcher() {
  openModal(
    "Switch Workspace",
    state.links.map((l) =>
      el("button", {
        class: `option-card ${l.companyId === activeLink()?.companyId ? "selected" : ""}`,
        onClick: async () => {
          state.activeCompanyId = l.companyId;
          state.showOnboarding = false;
          state.route = "dashboard";
          state.error = "";
          closeModal();
          attachTenantListeners();
          saveLastActiveCompany(l.companyId).catch(() => {});
          render();
        },
      }, [
        el("div", {}, [
          el("strong", { text: l.companyName }),
          el("div", { class: "text-xs muted", text: l.category }),
        ]),
        badge(l.role === "EMPLOYEE" ? "Employee Portal" : l.role, l.role === "EMPLOYEE" ? "teal" : "indigo"),
      ])
    ),
    [
      el("button", { class: "btn btn-primary", onClick: () => { closeModal(); state.showOnboarding = true; state.wizardStep = 0; render(); }, text: "+ New Company / Shop" }),
    ]
  );
}

function printInvoiceReceipt(inv) {
  const win = window.open("", "_blank", "width=460,height=640");
  if (!win) return toast("Allow pop-ups to print receipt.");
  const doc = win.document;
  doc.title = inv.invoiceNumber;
  const body = doc.body;
  body.style.fontFamily = "system-ui, sans-serif";
  body.style.padding = "24px";
  body.style.color = "#0f172a";
  const addLine = (tag, text, styles = "") => {
    const n = doc.createElement(tag);
    n.textContent = text;
    if (styles) n.style.cssText = styles;
    body.appendChild(n);
  };
  addLine("h2", state.company?.name || "CompanyOS", "margin:0 0 4px");
  addLine("p", state.company?.address || "", "margin:0 0 12px;color:#475569;font-size:13px");
  addLine("h3", `Invoice: ${inv.invoiceNumber}`, "margin:10px 0 4px");
  addLine("p", `Customer: ${inv.customerName}  |  Date: ${inv.issueDate}`, "margin:0 0 8px;font-size:13px");
  addLine("p", `Subtotal: ${money(inv.subtotalMinor)}`, "margin:4px 0");
  if (inv.taxMinor > 0) addLine("p", `Tax: ${money(inv.taxMinor)}`, "margin:4px 0");
  addLine("h3", `Grand Total: ${money(inv.grandTotalMinor)}`, "margin:12px 0 4px");
  addLine("p", `Paid: ${money(inv.amountPaidMinor)}  |  Status: ${inv.status}`, "margin:4px 0 16px;font-size:13px");
  const btn = doc.createElement("button");
  btn.textContent = "Print / Save PDF";
  btn.onclick = () => win.print();
  body.appendChild(btn);
}

function exportCsvReport() {
  const esc = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
  const rows = [
    ["Type", "Ref", "Name", "Date", "Amount", "Status"],
    ...state.invoices.map((i) => ["Invoice", i.invoiceNumber, i.customerName, i.issueDate, (i.grandTotalMinor / 100).toFixed(2), i.status]),
    ...state.expenses.map((e) => ["Expense", e.category, e.vendor, e.expenseDate, ((e.amountMinor + (e.taxMinor || 0)) / 100).toFixed(2), e.status]),
  ];
  const csv = rows.map((r) => r.map(esc).join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `companyos-report-${todayKey()}.csv`;
  a.click();
  URL.revokeObjectURL(a.href);
  toast("CSV report exported.");
}

// ---------- Screens ----------
function renderConfigScreen() {
  const snippetIn = el("textarea", {
    class: "textarea mono",
    rows: 7,
    placeholder: `{
  "apiKey": "...",
  "authDomain": "${DEFAULT_PROJECT_ID}.firebaseapp.com",
  "projectId": "${DEFAULT_PROJECT_ID}",
  "appId": "..."
}`,
  });
  const dbIn = el("input", { class: "input mono", value: state.config?.databaseId || DEFAULT_DATABASE_ID });
  const errBox = state.authError ? el("div", { class: "alert-banner", text: state.authError }) : null;

  return el("div", { class: "hero-backdrop" }, [
    el("div", { class: "auth-card" }, [
      brandLogo(false),
      el("h1", { class: "auth-title", text: "CompanyOS Web" }),
      el("p", { class: "auth-subtitle", text: "Connect your Firebase Web App config once to share live data with your CompanyOS Android app on the free Spark tier." }),
      el("div", { class: "auth-panel" }, [
        errBox,
        el("div", { class: "alert-banner alert-info" }, [
          el("span", { class: "text-xs", text: `In Firebase Console -> Project Settings (${DEFAULT_PROJECT_ID}) -> Add Web app, copy firebaseConfig, and add your GitHub Pages domain to Authentication -> Authorized domains.` }),
        ]),
        el("div", { class: "field" }, [el("label", { text: "Paste Firebase Web Config (JSON or JS snippet)" }), snippetIn]),
        el("div", { class: "field" }, [el("label", { text: "Firestore Database ID" }), dbIn]),
        el("button", {
          class: "btn btn-primary",
          text: "Connect & Continue",
          onClick: () => {
            try {
              const cfg = parseFirebaseSnippet(snippetIn.value);
              cfg.databaseId = dbIn.value.trim() || DEFAULT_DATABASE_ID;
              saveFirebaseConfig(cfg);
              state.config = cfg;
              state.showConfigEditor = false;
              state.authError = "";
              bootFirebase();
            } catch (e) {
              state.authError = e.message;
              render();
            }
          },
        }),
      ]),
    ]),
  ]);
}

function renderAuthScreen() {
  return el("div", { class: "hero-backdrop" }, [
    el("div", { class: "auth-card" }, [
      brandLogo(false),
      el("h1", { class: "auth-title", text: "CompanyOS" }),
      el("p", { class: "auth-subtitle", text: "Your Business. One Control Centre.\nFor Enterprises, General Stores & Medical Shops." }),
      el("div", { class: "auth-panel" }, [
        el("div", { class: "feature-row" }, [
          el("div", { class: "feature-dot", text: "1" }),
          el("div", {}, [el("h4", { text: "Tenant-Isolated Workspaces" }), el("p", { text: "Manage multiple companies or shops with backend Firestore RBAC." })]),
        ]),
        el("div", { class: "feature-row" }, [
          el("div", { class: "feature-dot", text: "2" }),
          el("div", {}, [el("h4", { text: "Dedicated Employee Portal" }), el("p", { text: "Employees only see their own tasks, attendance, leaves & payslips." })]),
        ]),
        el("div", { class: "feature-row" }, [
          el("div", { class: "feature-dot", text: "3" }),
          el("div", {}, [el("h4", { text: "Walk-in POS & Barcode Ready" }), el("p", { text: "Fast counter billing and barcode lookup for retail & medical shops." })]),
        ]),
        state.authError ? el("div", { class: "alert-banner", text: state.authError }) : null,
        el("button", {
          class: "btn btn-primary",
          text: "Continue with Google",
          onClick: (e) => withBusy(e.currentTarget, "Signing in…", async () => {
            state.authError = "";
            try {
              await signInWithGoogle();
            } catch (err) {
              state.authError = err?.message || "Google Sign-In failed. Ensure this domain is authorized in Firebase Auth.";
              render();
            }
          }),
        }),
        !hasBundledFirebaseConfig()
          ? el("button", {
              class: "btn btn-ghost btn-sm",
              text: "Change Firebase Web Config",
              onClick: () => { state.showConfigEditor = true; render(); },
            })
          : null,
      ]),
    ]),
  ]);
}

function renderOnboarding() {
  const w = state.wizard;
  const recommended = recommendOperatingMode(w.category);
  const stepsCount = 4;

  const content = [];
  if (state.wizardStep === 0) {
    content.push(
      el("h3", { style: "margin:0", text: "Business Information" }),
      el("div", { class: "field" }, [el("label", { text: "Company / Shop Name *" }), el("input", { class: "input", value: w.name, onInput: (e) => { w.name = e.target.value; } })]),
      el("div", { class: "field" }, [el("label", { text: "Legal Name" }), el("input", { class: "input", value: w.legalName, onInput: (e) => { w.legalName = e.target.value; } })]),
      el("div", { class: "grid-2" }, [
        el("div", { class: "field" }, [el("label", { text: "Business Email" }), el("input", { class: "input", value: w.email, onInput: (e) => { w.email = e.target.value; } })]),
        el("div", { class: "field" }, [el("label", { text: "Phone" }), el("input", { class: "input", value: w.phone, onInput: (e) => { w.phone = e.target.value; } })]),
      ]),
      el("div", { class: "field" }, [el("label", { text: "Address" }), el("input", { class: "input", value: w.address, onInput: (e) => { w.address = e.target.value; } })]),
      el("div", { class: "field" }, [el("label", { text: "Tax ID / GSTIN (Optional)" }), el("input", { class: "input", value: w.taxId, onInput: (e) => { w.taxId = e.target.value; } })])
    );
  } else if (state.wizardStep === 1) {
    content.push(el("h3", { style: "margin:0", text: "Business Category" }));
    BUSINESS_CATEGORIES.forEach((cat) => {
      const selected = w.category === cat;
      content.push(el("button", {
        class: `option-card ${selected ? "selected" : ""}`,
        onClick: () => { w.category = cat; w.mode = recommendOperatingMode(cat); render(); },
      }, [
        el("strong", { text: cat }),
        supportsBarcodeScanning(cat, recommendOperatingMode(cat)) ? badge("Barcode Ready", "teal") : null,
      ]));
    });
  } else if (state.wizardStep === 2) {
    content.push(el("h3", { style: "margin:0", text: "Operating Mode" }));
    OPERATING_MODES.forEach((m) => {
      content.push(el("button", {
        class: `option-card ${w.mode === m.key ? "selected" : ""}`,
        onClick: () => { w.mode = m.key; render(); },
      }, [
        el("div", {}, [
          el("div", { class: "row" }, [
            el("strong", { text: m.label }),
            m.key === recommended ? badge("Recommended", "indigo") : null,
            supportsBarcodeScanning("", m.key) ? badge("Barcode", "teal") : null,
          ]),
          el("div", { class: "text-xs muted", text: m.summary }),
        ]),
      ]));
    });
  } else {
    content.push(
      el("h3", { style: "margin:0", text: "Currency & Tax Configuration" }),
      el("div", { class: "grid-2" }, [
        el("div", { class: "field" }, [
          el("label", { text: "Currency" }),
          el("select", {
            class: "select",
            value: w.currencyCode,
            onChange: (e) => {
              const cur = SUPPORTED_CURRENCIES.find((c) => c.code === e.target.value) || SUPPORTED_CURRENCIES[0];
              w.currencyCode = cur.code; w.currencySymbol = cur.symbol;
            },
          }, SUPPORTED_CURRENCIES.map((c) => el("option", { value: c.code, selected: w.currencyCode === c.code, text: `${c.symbol} ${c.code} — ${c.name}` }))),
        ]),
        el("div", { class: "field" }, [
          el("label", { text: "Tax Structure" }),
          el("select", {
            class: "select",
            value: w.taxRegime,
            onChange: (e) => { w.taxRegime = e.target.value; if (w.taxRegime === "NONE") w.taxPercent = "0"; render(); },
          }, TAX_REGIMES.map((r) => el("option", { value: r.key, selected: w.taxRegime === r.key, text: r.label }))),
        ]),
      ]),
      el("div", { class: "grid-3" }, [
        el("div", { class: "field" }, [el("label", { text: "Default Tax %" }), el("input", { class: "input", type: "number", value: w.taxPercent, onInput: (e) => { w.taxPercent = e.target.value; } })]),
        el("div", { class: "field" }, [el("label", { text: "Invoice Prefix" }), el("input", { class: "input", value: w.prefix, onInput: (e) => { w.prefix = e.target.value.toUpperCase(); } })]),
        el("div", { class: "field" }, [el("label", { text: "FY Start Month" }), el("input", { class: "input", type: "number", min: 1, max: 12, value: w.fyMonth, onInput: (e) => { w.fyMonth = e.target.value; } })]),
      ])
    );
  }

  return el("div", { class: "wizard-wrap" }, [
    el("div", { class: "wizard-card" }, [
      el("div", { class: "row-between" }, [
        el("div", {}, [
          el("h2", { style: "margin:0", text: "Set Up Your Company" }),
          el("div", { class: "text-sm muted", text: `Step ${state.wizardStep + 1} of ${stepsCount}` }),
        ]),
        state.links.length
          ? el("button", { class: "btn btn-ghost btn-sm", onClick: () => { state.showOnboarding = false; render(); }, text: "Cancel" })
          : el("button", { class: "btn btn-ghost btn-sm", onClick: () => signOutUser(), text: "Sign out" }),
      ]),
      state.error ? el("div", { class: "alert-banner", text: state.error }) : null,
      el("div", { class: "progress-track" }, [el("div", { class: "progress-fill", style: `width:${((state.wizardStep + 1) / stepsCount) * 100}%` })]),
      el("div", { class: "stack" }, content),
      el("div", { class: "row-between", style: "margin-top:8px" }, [
        state.wizardStep > 0
          ? el("button", { class: "btn btn-outline", onClick: () => { state.wizardStep--; render(); }, text: "Back" })
          : el("div"),
        el("button", {
          class: "btn btn-primary",
          text: state.wizardStep < stepsCount - 1 ? "Continue" : "Create Workspace",
          onClick: (e) => {
            if (state.wizardStep === 0 && !w.name.trim()) {
              toast("Enter a company or shop name first.");
              return;
            }
            if (state.wizardStep < stepsCount - 1) {
              state.wizardStep++;
              render();
              return;
            }
            withBusy(e.currentTarget, "Creating…", async () => {
              try {
                const cid = await createCompanyWorkspace({
                  name: w.name, legalName: w.legalName, category: w.category, operatingMode: w.mode,
                  contactEmail: w.email, contactPhone: w.phone, address: w.address, taxId: w.taxId,
                  currencyCode: w.currencyCode, currencySymbol: w.currencySymbol, taxRegime: w.taxRegime,
                  defaultTaxRateBps: Math.round((Number(w.taxPercent) || 0) * 100),
                  fiscalYearStartMonth: Number(w.fyMonth || 4), invoicePrefix: w.prefix || "INV",
                });
                state.activeCompanyId = cid;
                state.showOnboarding = false;
                state.error = "";
                toast("Workspace created!");
                render();
              } catch (err) {
                state.error = err.message || "Could not create workspace.";
                render();
              }
            });
          },
        }),
      ]),
    ]),
  ]);
}

function renderDashboard() {
  const validInv = state.invoices.filter((i) => i.status !== "VOID");
  const revenue = validInv.reduce((s, i) => s + (i.grandTotalMinor || 0), 0);
  const expenses = state.expenses.reduce((s, e) => s + (e.amountMinor || 0) + (e.taxMinor || 0), 0);
  const pending = validInv.reduce((s, i) => s + Math.max(0, (i.grandTotalMinor || 0) - (i.amountPaidMinor || 0)), 0);
  const lowStock = state.products.filter((p) => p.stockQuantity <= p.lowStockThreshold);
  const maxBar = Math.max(revenue, expenses, pending, 1);

  return [
    el("div", { class: "hero-banner" }, [
      el("div", {}, [
        el("span", { class: "hero-pill", text: `${state.company?.operatingMode || "CONTROL"} · LIVE` }),
        el("h1", { text: `Welcome back, ${(state.user?.displayName || "Owner").split(" ")[0]}` }),
        el("p", { text: `${state.company?.name || activeLink()?.companyName || "Workspace"} · ${state.products.length} SKUs · ${state.employees.length} Staff` }),
      ]),
      el("button", { class: "btn btn-white", onClick: openQuickSaleModal }, [icon("plus"), "Quick Bill"]),
    ]),
    el("div", { class: "kpi-grid" }, [
      kpi("Total Sales", money(revenue), `${validInv.length} invoices`, "var(--blue-600)", () => go("sales"), "sales"),
      kpi("Total Expenses", money(expenses), `${state.expenses.length} entries`, "var(--crimson-700)", () => go("finance"), "finance"),
      kpi("Net Profit", money(revenue - expenses), revenue >= expenses ? "Live surplus" : "Live deficit", "var(--emerald-700)", () => go("reports"), "trend"),
      kpi("Pending Dues", money(pending), "Unpaid balance", "var(--orange-500)", () => go("sales"), "alert"),
    ]),
    el("div", { class: "grid-2" }, [
      el("div", { class: "card stack" }, [
        el("strong", { text: "Quick Actions" }),
        el("div", { class: "grid-3" }, [
          el("button", { class: "quick-tile", onClick: openQuickSaleModal }, [icon("sales", true), "Quick Sale"]),
          el("button", { class: "quick-tile", onClick: () => openProductModal(null) }, [icon("plus", true), "Add Stock"]),
          isBarcodeEnabled()
            ? el("button", { class: "quick-tile", onClick: () => startInventoryScan() }, [icon("scan", true), "Scan Barcode"])
            : el("button", { class: "quick-tile", onClick: () => go("tasks") }, [icon("tasks", true), "Assign Task"]),
          el("button", { class: "quick-tile", onClick: () => go("employees") }, [icon("employees", true), "Employees"]),
          el("button", { class: "quick-tile", onClick: () => go("finance") }, [icon("finance", true), "Expenses"]),
          el("button", { class: "quick-tile", onClick: exportCsvReport }, [icon("download", true), "Export CSV"]),
        ]),
      ]),
      el("div", { class: "card stack" }, [
        el("div", { class: "row-between" }, [
          el("strong", { text: "Cashflow Snapshot" }),
          el("button", { class: "btn btn-ghost btn-sm", onClick: () => go("reports"), text: "Reports" }),
        ]),
        revenue === 0 && expenses === 0 && pending === 0
          ? el("p", { class: "text-sm muted", style: "margin:0", text: "Record your first sale or expense to see your live breakdown." })
          : el("div", { class: "stack" }, [
              barRow("Sales", money(revenue), (revenue / maxBar) * 100, "var(--blue-600)"),
              barRow("Expenses", money(expenses), (expenses / maxBar) * 100, "var(--crimson-500)"),
              barRow("Pending Dues", money(pending), (pending / maxBar) * 100, "var(--orange-500)"),
            ]),
        el("div", { style: "border-top:1px solid var(--border);padding-top:10px" }, [
          el("div", { class: "row-between", style: "margin-bottom:6px" }, [
            el("strong", { text: "Low Stock Alerts" }),
            badge(`${lowStock.length} items`, lowStock.length ? "crimson" : "emerald"),
          ]),
          lowStock.length === 0
            ? el("p", { class: "text-sm muted", style: "margin:0", text: state.products.length ? "All stock levels look healthy." : "Add products to track stock alerts automatically." })
            : el("div", { class: "stack" }, lowStock.slice(0, 3).map((p) =>
                el("div", { class: "row-between" }, [
                  el("span", { class: "text-sm", text: `${p.name} (${p.sku})` }),
                  badge(`${p.stockQuantity} left`, p.stockQuantity <= 0 ? "crimson" : "amber"),
                ])
              )),
        ]),
      ]),
    ]),
    el("div", { class: "card stack" }, [
      el("div", { class: "row-between" }, [
        el("strong", { text: "Recent Transactions" }),
        el("button", { class: "btn btn-ghost btn-sm", onClick: () => go("finance"), text: "View All" }),
      ]),
      state.transactions.length === 0
        ? el("p", { class: "text-sm muted", style: "margin:0", text: "No transactions yet. Sales and expenses appear here in real time." })
        : el("div", { class: "table-wrap" }, [
            el("table", {}, [
              el("thead", {}, [el("tr", {}, [el("th", { text: "Summary" }), el("th", { text: "Type" }), el("th", { text: "Amount" })])]),
              el("tbody", {}, state.transactions.slice(0, 8).map((t) => {
                const inflow = t.transactionType === "INCOME" || t.transactionType === "PAYMENT_RECEIVED";
                return el("tr", {}, [
                  el("td", { text: t.summary }),
                  el("td", {}, [badge(t.transactionType.replace(/_/g, " "), inflow ? "emerald" : "crimson")]),
                  el("td", { class: "mono", style: `font-weight:700;color:${inflow ? "var(--emerald-700)" : "var(--crimson-700)"}`, text: `${inflow ? "+" : "-"}${money(t.amountMinor)}` }),
                ]);
              })),
            ]),
          ]),
    ]),
  ];
}

function kpi(label, value, sub, color, onClick, iconName = "trend") {
  const interactive = typeof onClick === "function";
  return el(interactive ? "button" : "div", {
    class: interactive ? "kpi-card" : "kpi-card is-static",
    type: interactive ? "button" : undefined,
    onClick: interactive ? onClick : undefined,
  }, [
    el("div", { class: "kpi-head" }, [
      el("span", { class: "kpi-label", text: label }),
      el("span", { class: "kpi-icon", style: `background:${color}` }, [icon(iconName)]),
    ]),
    el("span", { class: "kpi-value mono", style: `color:${color}`, text: value }),
    el("span", { class: "kpi-sub muted", text: sub }),
  ]);
}

function startInventoryScan() {
  openBarcodeScanner((code) => {
    const existing = state.products.find((p) => (p.sku || "").toUpperCase() === code);
    if (existing) {
      toast(`Found ${existing.name} (${code})`);
      openProductModal(existing);
    } else {
      toast(`Barcode ${code} scanned — enter name & price.`);
      openProductModal(null, code);
    }
  });
}

function renderInventory() {
  const bEnabled = isBarcodeEnabled();
  const listHost = el("div");

  const drawProductList = () => {
    const q = state.productQuery.trim().toLowerCase();
    const list = state.products.filter((p) => !q || (p.name || "").toLowerCase().includes(q) || (p.sku || "").toLowerCase().includes(q) || (p.category || "").toLowerCase().includes(q));
    if (state.products.length === 0) {
      listHost.replaceChildren(
        emptyState(
          "No products yet",
          bEnabled ? "Scan a product barcode or add items manually." : "Add products or service packages to track billing.",
          bEnabled ? "Scan First Barcode" : "Add First Product",
          bEnabled ? startInventoryScan : () => openProductModal(null)
        )
      );
      return;
    }
    if (list.length === 0) {
      listHost.replaceChildren(
        emptyState(
          "No matching products",
          `No items match "${state.productQuery.trim()}". Try another name, SKU, or category.`,
          "Clear Search",
          () => { state.productQuery = ""; searchIn.value = ""; drawProductList(); searchIn.focus(); }
        )
      );
      return;
    }
    listHost.replaceChildren(
      el("div", { class: "card table-wrap" }, [
        el("table", {}, [
          el("thead", {}, [el("tr", {}, [el("th", { text: "Product" }), el("th", { text: bEnabled ? "SKU / Barcode" : "SKU" }), el("th", { text: "Stock" }), el("th", { text: "Price" }), el("th", { text: "Actions" })])]),
          el("tbody", {}, list.map((p) =>
            el("tr", {}, [
              el("td", {}, [el("strong", { text: p.name }), el("div", { class: "text-xs muted", text: p.category })]),
              el("td", { class: "mono", text: p.sku }),
              el("td", {}, [badge(`${p.stockQuantity} ${p.unit}`, p.stockQuantity <= 0 ? "crimson" : p.stockQuantity <= p.lowStockThreshold ? "amber" : "emerald")]),
              el("td", { class: "mono", text: money(p.sellingPriceMinor) }),
              el("td", {}, [
                el("div", { class: "row" }, [
                  el("button", { class: "btn btn-outline btn-sm", onClick: () => openProductModal(p), text: "Edit" }),
                  el("button", {
                    class: "btn btn-outline btn-sm",
                    onClick: () => {
                      const qtyIn = el("input", { class: "input", type: "number", value: "1", min: "1" });
                      const typeSel = el("select", { class: "select" }, [
                        el("option", { value: "RESTOCK", text: "Restock (+)" }),
                        el("option", { value: "SALE", text: "Sale (-)" }),
                        el("option", { value: "ADJUSTMENT_OUT", text: "Adjust (-)" }),
                      ]);
                      openModal(`Adjust Stock · ${p.sku}`, [
                        el("div", { class: "field" }, [el("label", { text: "Type" }), typeSel]),
                        el("div", { class: "field" }, [el("label", { text: "Quantity" }), qtyIn]),
                      ], [
                        el("button", { class: "btn btn-outline", onClick: closeModal, text: "Cancel" }),
                        el("button", {
                          class: "btn btn-primary",
                          text: "Apply",
                          onClick: (e) => withBusy(e.currentTarget, "Updating…", async () => {
                            try {
                              await adjustStockAtomic(state.company.id, p.id, typeSel.value, Number(qtyIn.value || 0), typeSel.value, activeRole());
                              closeModal(); toast("Stock updated.");
                            } catch (err) { toast(err.message); }
                          }),
                        }),
                      ]);
                    },
                    text: "Adjust",
                  }),
                ]),
              ]),
            ])
          )),
        ]),
      ])
    );
  };

  const searchIn = el("input", {
    class: "input",
    type: "search",
    "aria-label": "Search inventory",
    placeholder: bEnabled ? "Search name, SKU / barcode, or category" : "Search name, SKU, or category",
    value: state.productQuery,
    onInput: (e) => {
      state.productQuery = e.target.value;
      drawProductList();
    },
  });
  drawProductList();

  return [
    el("div", { class: "hero-banner" }, [
      el("div", {}, [
        el("h2", { text: "Inventory & Stock" }),
        el("p", { text: `${state.products.length} products · ${state.products.filter((p) => p.stockQuantity <= p.lowStockThreshold).length} low stock` }),
      ]),
      el("div", { class: "row" }, [
        bEnabled ? el("button", { class: "btn btn-white", onClick: startInventoryScan }, [icon("scan"), "Scan Barcode"]) : null,
        el("button", { class: "btn btn-outline", style: "color:#fff;border-color:rgba(255,255,255,.5);background:transparent", onClick: () => openProductModal(null) }, [icon("plus"), "Add Product"]),
      ]),
    ]),
    el("div", { class: "row" }, [
      el("button", { class: `chip ${state.invTab === "products" ? "selected" : ""}`, onClick: () => { state.invTab = "products"; render(); }, text: `Products (${state.products.length})` }),
      el("button", { class: `chip ${state.invTab === "movements" ? "selected" : ""}`, onClick: () => { state.invTab = "movements"; render(); }, text: `Movements (${state.movements.length})` }),
    ]),
    state.invTab === "products"
      ? el("div", { class: "stack" }, [searchIn, listHost])
      : el("div", { class: "card table-wrap" }, [
          state.movements.length === 0
            ? emptyState("No stock movements yet", "Every restock, sale deduction, and adjustment is logged here.")
            : el("table", {}, [
                el("thead", {}, [el("tr", {}, [el("th", { text: "Product" }), el("th", { text: "Reason" }), el("th", { text: "Change" })])]),
                el("tbody", {}, state.movements.map((m) =>
                  el("tr", {}, [
                    el("td", {}, [el("strong", { text: m.productName }), el("div", { class: "text-xs mono muted", text: m.sku })]),
                    el("td", { text: `${m.reason} (${m.previousQuantity} → ${m.newQuantity})` }),
                    el("td", {}, [badge(m.quantityDelta >= 0 ? `+${m.quantityDelta}` : String(m.quantityDelta), m.quantityDelta >= 0 ? "emerald" : "crimson")]),
                  ])
                )),
              ]),
        ]),
  ];
}

function renderSales() {
  return [
    el("div", { class: "hero-banner" }, [
      el("div", {}, [
        el("h2", { text: "Sales & Quick Billing" }),
        el("p", { text: "Instant walk-in bills for shops — or save regular customers for B2B credit." }),
      ]),
      el("button", { class: "btn btn-white", onClick: openQuickSaleModal, text: "+ Quick Sale (Walk-in)" }),
    ]),
    el("div", { class: "row" }, [
      el("button", { class: `chip ${state.salesTab === "bills" ? "selected" : ""}`, onClick: () => { state.salesTab = "bills"; render(); }, text: `Bills (${state.invoices.length})` }),
      el("button", { class: `chip ${state.salesTab === "customers" ? "selected" : ""}`, onClick: () => { state.salesTab = "customers"; render(); }, text: `Customers (${state.customers.length})` }),
      state.salesTab === "customers"
        ? el("button", {
            class: "btn btn-primary btn-sm",
            text: "+ Add Customer",
            onClick: () => {
              const nameIn = el("input", { class: "input" });
              const bizIn = el("input", { class: "input" });
              const emailIn = el("input", { class: "input" });
              const phoneIn = el("input", { class: "input" });
              openModal("Add Customer", [
                el("div", { class: "field" }, [el("label", { text: "Name *" }), nameIn]),
                el("div", { class: "field" }, [el("label", { text: "Business" }), bizIn]),
                el("div", { class: "grid-2" }, [
                  el("div", { class: "field" }, [el("label", { text: "Email" }), emailIn]),
                  el("div", { class: "field" }, [el("label", { text: "Phone" }), phoneIn]),
                ]),
              ], [
                el("button", { class: "btn btn-outline", onClick: closeModal, text: "Cancel" }),
                el("button", {
                  class: "btn btn-primary",
                  text: "Save",
                  onClick: async () => {
                    try {
                      await saveCustomer(state.company.id, { name: nameIn.value, businessName: bizIn.value, email: emailIn.value, phone: phoneIn.value }, activeRole());
                      closeModal(); toast("Customer saved.");
                    } catch (e) { toast(e.message); }
                  },
                }),
              ]);
            },
          })
        : null,
    ]),
    state.salesTab === "bills"
      ? (state.invoices.length === 0
          ? emptyState("No sales yet", "Tap Quick Sale to bill walk-in customers with zero customer setup.", "Create Quick Sale", openQuickSaleModal)
          : el("div", { class: "card table-wrap" }, [
              el("table", {}, [
                el("thead", {}, [el("tr", {}, [el("th", { text: "Bill #" }), el("th", { text: "Customer" }), el("th", { text: "Total" }), el("th", { text: "Status" }), el("th", { text: "Actions" })])]),
                el("tbody", {}, state.invoices.map((inv) => {
                  const due = Math.max(0, (inv.grandTotalMinor || 0) - (inv.amountPaidMinor || 0));
                  const locked = inv.status === "PAID" || inv.status === "VOID";
                  return el("tr", {}, [
                    el("td", { class: "mono", style: "font-weight:700", text: inv.invoiceNumber }),
                    el("td", {}, [
                      el("span", { text: inv.customerName }),
                      inv.customerId === WALK_IN_CUSTOMER_ID ? el("span", { style: "margin-left:6px" }, [badge("Walk-in", "teal")]) : null,
                    ]),
                    el("td", { class: "mono", text: money(inv.grandTotalMinor) }),
                    el("td", {}, [badge(inv.status, inv.status === "PAID" ? "emerald" : inv.status === "VOID" ? "crimson" : "amber")]),
                    el("td", {}, [
                      el("div", { class: "row" }, [
                        el("button", { class: "btn btn-outline btn-sm", onClick: () => printInvoiceReceipt(inv), text: "Print" }),
                        !locked ? el("button", {
                          class: "btn btn-primary btn-sm",
                          text: "Pay",
                          onClick: (e) => withBusy(e.currentTarget, "Paying…", async () => {
                            try {
                              await recordInvoicePayment(state.company.id, inv, due, activeRole());
                              toast("Payment recorded.");
                            } catch (err) { toast(err.message); }
                          }),
                        }) : null,
                        !locked ? el("button", {
                          class: "btn btn-ghost btn-sm",
                          style: "color:var(--crimson-700)",
                          text: "Void",
                          onClick: () => confirmModal(
                            `Void ${inv.invoiceNumber}?`,
                            `This marks ${inv.invoiceNumber} (${money(inv.grandTotalMinor)}) as VOID and removes any unpaid customer balance. This cannot be undone.`,
                            "Void Invoice",
                            async () => {
                              try { await voidInvoice(state.company.id, inv, activeRole()); toast(`Invoice ${inv.invoiceNumber} voided.`); }
                              catch (err) { toast(err.message); }
                            },
                            true
                          ),
                        }) : null,
                      ]),
                    ]),
                  ]);
                })),
              ]),
            ]))
      : (state.customers.length === 0
          ? emptyState("Customers are optional", "Save regular B2B or credit customers here. Walk-in sales work without adding anyone.")
          : el("div", { class: "card table-wrap" }, [
              el("table", {}, [
                el("thead", {}, [el("tr", {}, [el("th", { text: "Name" }), el("th", { text: "Contact" }), el("th", { text: "Due" })])]),
                el("tbody", {}, state.customers.map((c) =>
                  el("tr", {}, [
                    el("td", {}, [el("strong", { text: c.name }), el("div", { class: "text-xs muted", text: c.businessName || "" })]),
                    el("td", { class: "mono text-xs", text: `${c.email || ""} ${c.phone || ""}` }),
                    el("td", { class: "mono", text: money(c.outstandingMinor || 0) }),
                  ])
                )),
              ]),
            ])),
  ];
}

function renderFinance() {
  const revenue = state.invoices.filter((i) => i.status !== "VOID").reduce((s, i) => s + (i.grandTotalMinor || 0), 0);
  const expTotal = state.expenses.reduce((s, e) => s + (e.amountMinor || 0) + (e.taxMinor || 0), 0);
  return [
    el("div", { class: "hero-banner" }, [
      el("div", {}, [el("h2", { text: "Finance & Expenses" }), el("p", { text: "Live ledger, expenses, and cashflow summary." })]),
      isAdminOrOwner()
        ? el("button", {
            class: "btn btn-white",
            text: "+ Record Expense",
            onClick: () => {
              const cat = el("input", { class: "input", value: "Operations" });
              const vendor = el("input", { class: "input" });
              const amt = el("input", { class: "input", type: "number", step: "0.01" });
              const tax = el("input", { class: "input", type: "number", step: "0.01", value: "0" });
              openModal("Record Expense", [
                el("div", { class: "grid-2" }, [
                  el("div", { class: "field" }, [el("label", { text: "Category" }), cat]),
                  el("div", { class: "field" }, [el("label", { text: "Vendor *" }), vendor]),
                ]),
                el("div", { class: "grid-2" }, [
                  el("div", { class: "field" }, [el("label", { text: "Amount *" }), amt]),
                  el("div", { class: "field" }, [el("label", { text: "Tax" }), tax]),
                ]),
              ], [
                el("button", { class: "btn btn-outline", onClick: closeModal, text: "Cancel" }),
                el("button", {
                  class: "btn btn-primary",
                  text: "Save Expense",
                  onClick: (e) => withBusy(e.currentTarget, "Saving…", async () => {
                    try {
                      await recordExpense(state.company, {
                        category: cat.value, vendor: vendor.value,
                        amountMinor: parseMajorToMinor(amt.value), taxMinor: parseMajorToMinor(tax.value),
                      }, activeRole());
                      closeModal(); toast("Expense recorded.");
                    } catch (err) { toast(err.message); }
                  }),
                }),
              ]);
            },
          })
        : null,
    ]),
    el("div", { class: "kpi-grid" }, [
      kpi("Revenue", money(revenue), "Issued & paid bills", "var(--blue-600)", null, "sales"),
      kpi("Expenses", money(expTotal), `${state.expenses.length} recorded`, "var(--crimson-700)", null, "finance"),
      kpi("Net Profit", money(revenue - expTotal), "Live P&L", "var(--emerald-700)", null, "trend"),
    ]),
    state.expenses.length === 0
      ? emptyState("No expenses recorded yet", "Track rent, stock purchases, utilities, and salaries here.")
      : el("div", { class: "card table-wrap" }, [
          el("table", {}, [
            el("thead", {}, [el("tr", {}, [el("th", { text: "Vendor" }), el("th", { text: "Category" }), el("th", { text: "Date" }), el("th", { text: "Amount" })])]),
            el("tbody", {}, state.expenses.map((e) =>
              el("tr", {}, [
                el("td", { text: e.vendor }),
                el("td", {}, [badge(e.category, "slate")]),
                el("td", { class: "mono text-xs", text: e.expenseDate }),
                el("td", { class: "mono", text: money((e.amountMinor || 0) + (e.taxMinor || 0)) }),
              ])
            )),
          ]),
        ]),
  ];
}

function renderEmployees() {
  return [
    el("div", { class: "hero-banner" }, [
      el("div", {}, [el("h2", { text: "Employee Directory" }), el("p", { text: `${state.employees.length} team members · isolated Employee Portal access` })]),
      el("button", {
        class: "btn btn-white",
        text: "+ Add Employee",
        onClick: () => {
          const code = el("input", { class: "input mono", value: `EMP-${String(state.employees.length + 1).padStart(3, "0")}` });
          const name = el("input", { class: "input" });
          const email = el("input", { class: "input", type: "email" });
          const desig = el("input", { class: "input", value: "Staff" });
          const dept = el("input", { class: "input", value: "Operations" });
          openModal("Add Employee", [
            el("div", { class: "grid-2" }, [
              el("div", { class: "field" }, [el("label", { text: "Code *" }), code]),
              el("div", { class: "field" }, [el("label", { text: "Full Name *" }), name]),
            ]),
            el("div", { class: "field" }, [el("label", { text: "Email *" }), email]),
            el("div", { class: "grid-2" }, [
              el("div", { class: "field" }, [el("label", { text: "Designation" }), desig]),
              el("div", { class: "field" }, [el("label", { text: "Department" }), dept]),
            ]),
          ], [
            el("button", { class: "btn btn-outline", onClick: closeModal, text: "Cancel" }),
            el("button", {
              class: "btn btn-primary",
              text: "Save Employee",
              onClick: (e) => withBusy(e.currentTarget, "Saving…", async () => {
                try {
                  await saveEmployee(state.company, null, {
                    employeeCode: code.value, fullName: name.value, email: email.value,
                    designation: desig.value, department: dept.value,
                  }, activeRole());
                  closeModal(); toast("Employee added.");
                } catch (err) { toast(err.message); }
              }),
            }),
          ]);
        },
      }),
    ]),
    state.employees.length === 0
      ? emptyState("No employees added yet", "Add staff members to assign tasks, track attendance, and manage leave.")
      : el("div", { class: "card table-wrap" }, [
          el("table", {}, [
            el("thead", {}, [el("tr", {}, [el("th", { text: "Employee" }), el("th", { text: "Department" }), el("th", { text: "Status" })])]),
            el("tbody", {}, state.employees.map((e) =>
              el("tr", {}, [
                el("td", {}, [el("strong", { text: e.fullName }), el("div", { class: "text-xs mono muted", text: `${e.employeeCode} · ${e.designation}` })]),
                el("td", { text: e.department }),
                el("td", {}, [badge(e.employmentStatus, e.employmentStatus === "ACTIVE" ? "emerald" : "slate")]),
              ])
            )),
          ]),
        ]),
    el("div", { class: "card stack" }, [
      el("strong", { text: "Leave Requests" }),
      state.leaves.length === 0
        ? el("p", { class: "text-sm muted", style: "margin:0", text: "No leave requests waiting." })
        : el("div", { class: "stack" }, state.leaves.map((lv) =>
            el("div", { class: "row-between", style: "border-bottom:1px solid var(--border);padding:8px 0" }, [
              el("div", {}, [el("strong", { text: `${lv.employeeName} · ${lv.leaveType}` }), el("div", { class: "text-xs muted", text: `${lv.startDate} to ${lv.endDate} — ${lv.reason}` })]),
              lv.status === "PENDING"
                ? el("div", { class: "row" }, [
                    el("button", { class: "btn btn-success btn-sm", onClick: () => reviewLeave(state.company.id, lv.id, "APPROVED").then(() => toast("Approved.")), text: "Approve" }),
                    el("button", { class: "btn btn-danger btn-sm", onClick: () => reviewLeave(state.company.id, lv.id, "REJECTED").then(() => toast("Rejected.")), text: "Reject" }),
                  ])
                : badge(lv.status, lv.status === "APPROVED" ? "emerald" : "crimson"),
            ])
          )),
    ]),
  ];
}

function renderTasks() {
  return [
    el("div", { class: "row-between" }, [
      el("h2", { style: "margin:0", text: "Tasks" }),
      el("button", {
        class: "btn btn-primary",
        text: "+ Assign Task",
        onClick: () => {
          const title = el("input", { class: "input" });
          const desc = el("textarea", { class: "textarea" });
          const prio = el("select", { class: "select" }, ["LOW", "MEDIUM", "HIGH", "URGENT"].map((p) => el("option", { value: p, selected: p === "MEDIUM", text: p })));
          openModal("Assign Task", [
            el("div", { class: "field" }, [el("label", { text: "Title *" }), title]),
            el("div", { class: "field" }, [el("label", { text: "Description" }), desc]),
            el("div", { class: "field" }, [el("label", { text: "Priority" }), prio]),
          ], [
            el("button", { class: "btn btn-outline", onClick: closeModal, text: "Cancel" }),
            el("button", {
              class: "btn btn-primary",
              text: "Create Task",
              onClick: (e) => withBusy(e.currentTarget, "Creating…", async () => {
                try {
                  await createTask(state.company.id, { title: title.value, description: desc.value, priority: prio.value }, activeRole());
                  closeModal(); toast("Task assigned.");
                } catch (err) { toast(err.message); }
              }),
            }),
          ]);
        },
      }),
    ]),
    state.tasks.length === 0
      ? emptyState("No tasks yet", "Create and assign operational tasks across your team.")
      : el("div", { class: "stack" }, state.tasks.map((t) =>
          el("div", { class: "card row-between" }, [
            el("div", {}, [
              el("strong", { text: t.title }),
              el("div", { class: "text-xs muted", text: `${t.assigneeName} · Due ${t.dueDate} · ${t.priority}` }),
            ]),
            el("div", { class: "row" }, [
              badge(t.status, t.status === "DONE" ? "emerald" : "indigo"),
              t.status !== "DONE"
                ? el("button", { class: "btn btn-outline btn-sm", onClick: () => updateTaskStatus(state.company.id, t.id, "DONE").then(() => toast("Marked done.")), text: "Complete" })
                : null,
            ]),
          ])
        )),
  ];
}

function renderReports() {
  const rev = state.invoices.filter((i) => i.status !== "VOID").reduce((s, i) => s + (i.grandTotalMinor || 0), 0);
  const tax = state.invoices.filter((i) => i.status !== "VOID").reduce((s, i) => s + (i.taxMinor || 0), 0);
  const exp = state.expenses.reduce((s, e) => s + (e.amountMinor || 0) + (e.taxMinor || 0), 0);
  const stockVal = state.products.reduce((s, p) => s + (p.stockQuantity || 0) * (p.purchasePriceMinor || 0), 0);
  const maxVal = Math.max(rev, tax, exp, stockVal, 1);
  return [
    el("div", { class: "row-between" }, [
      el("h2", { style: "margin:0", text: "Reports & Analytics" }),
      el("button", { class: "btn btn-primary", onClick: exportCsvReport }, [icon("download"), "Export CSV"]),
    ]),
    el("div", { class: "kpi-grid" }, [
      kpi("Gross Revenue", money(rev), "Excludes void invoices", "var(--blue-600)", null, "sales"),
      kpi("Tax Collected", money(tax), state.company?.taxRegime || "TAX", "var(--violet-500)", null, "reports"),
      kpi("Total Expenses", money(exp), "Recorded spend", "var(--crimson-700)", null, "finance"),
      kpi("Stock Valuation", money(stockVal), "At purchase cost", "var(--emerald-700)", null, "inventory"),
    ]),
    el("div", { class: "card stack" }, [
      el("strong", { text: "Live Financial Breakdown" }),
      rev === 0 && exp === 0 && stockVal === 0
        ? el("p", { class: "text-sm muted", style: "margin:0", text: "Add sales, expenses, or stock to compare totals here." })
        : el("div", { class: "stack" }, [
            barRow("Gross Revenue", money(rev), (rev / maxVal) * 100, "var(--blue-600)"),
            barRow("Total Expenses", money(exp), (exp / maxVal) * 100, "var(--crimson-500)"),
            barRow("Tax Collected", money(tax), (tax / maxVal) * 100, "var(--violet-500)"),
            barRow("Stock Valuation", money(stockVal), (stockVal / maxVal) * 100, "var(--emerald-500)"),
          ]),
    ]),
  ];
}

function renderRoles() {
  const isOwner = activeRole() === "OWNER";
  const perms = [
    ["financialDataRead", "Finance Read"], ["financialDataWrite", "Finance Write"],
    ["employeesRead", "Staff Read"], ["employeesWrite", "Staff Write"],
    ["inventoryRead", "Stock Read"], ["inventoryWrite", "Stock Write"],
    ["invoicesRead", "Billing Read"], ["invoicesWrite", "Billing Write"],
    ["reportsRead", "Reports"], ["settingsWrite", "Settings"],
  ];
  return [
    el("h2", { style: "margin:0", text: "Roles & Permissions" }),
    el("div", { class: "stack" }, state.roles.map((r) =>
      el("div", { class: "card stack" }, [
        el("div", { class: "row-between" }, [el("strong", { text: r.label }), badge(r.roleKey, r.roleKey === "EMPLOYEE" ? "teal" : "indigo")]),
        el("div", { class: "grid-2" }, perms.map(([k, lbl]) =>
          el("label", { class: "switch" }, [
            el("input", {
              type: "checkbox",
              checked: !!r[k],
              disabled: !isOwner || r.roleKey === "OWNER",
              onChange: (e) => {
                const updated = { ...r, [k]: e.target.checked };
                updateRoleConfig(state.company.id, updated, activeRole()).then(() => toast("Permissions updated."));
              },
            }),
            el("span", { text: lbl }),
          ])
        )),
      ])
    )),
  ];
}

function renderPlans() {
  const cp = state.customPlanInput;
  const est = calculateCustomPlan(cp);
  const isOwner = activeRole() === "OWNER";
  return [
    el("div", { class: "hero-banner" }, [
      el("div", {}, [
        el("h2", { text: "Plans & Custom Enterprise Calculator" }),
        el("p", { text: "Fixed tiers or dynamic usage-based pricing by employees, SKUs, branches & invoices. Payment gateway is deferred." }),
      ]),
      badge(`Current: ${state.subscription?.planTier || state.company?.planTier || "FREE"}`, "amber"),
    ]),
    el("div", { class: "row" }, [
      el("button", { class: `chip ${state.planCycle === "MONTHLY" ? "selected" : ""}`, onClick: () => { state.planCycle = "MONTHLY"; cp.billingCycle = "MONTHLY"; render(); }, text: "Monthly" }),
      el("button", { class: `chip ${state.planCycle === "ANNUAL" ? "selected" : ""}`, onClick: () => { state.planCycle = "ANNUAL"; cp.billingCycle = "ANNUAL"; render(); }, text: "Annual (Save 15%)" }),
    ]),
    el("div", { class: "grid-3" }, FIXED_PLANS.map((p) => {
      const price = state.planCycle === "ANNUAL" ? p.annualMonthlyPriceMinor : p.monthlyPriceMinor;
      return el("div", { class: "card stack" }, [
        el("div", { class: "row-between" }, [el("strong", { text: p.label }), state.company?.planTier === p.tier ? badge("Active", "emerald") : null]),
        el("div", { class: "kpi-value mono", text: `${formatUsdRef(price)}/mo` }),
        el("div", { class: "stack" }, p.highlights.map((h) => el("span", { class: "text-xs muted", text: `• ${h}` }))),
        isOwner
          ? el("button", {
              class: "btn btn-outline btn-sm",
              text: `Select ${p.label}`,
              onClick: () => selectFixedPlan(state.company, p.tier, state.planCycle, activeRole()).then(() => toast(`${p.label} selected (payment gateway deferred).`)),
            })
          : null,
      ]);
    })),
    el("div", { class: "card stack" }, [
      el("h3", { style: "margin:0", text: "Custom Enterprise Quote (Usage-Based)" }),
      el("div", { class: "grid-2" }, [
        numField("Employees", cp.employeeCount, (v) => { cp.employeeCount = v; render(); }),
        numField("Inventory SKUs", cp.skuCapacity, (v) => { cp.skuCapacity = v; render(); }),
        numField("Branches / Warehouses", cp.branchCount, (v) => { cp.branchCount = v; render(); }),
        numField("Monthly Invoices", cp.monthlyInvoiceVolume, (v) => { cp.monthlyInvoiceVolume = v; render(); }),
      ]),
      el("div", { class: "row" }, [
        el("label", { class: "switch" }, [el("input", { type: "checkbox", checked: cp.extendedAuditRetention, onChange: (e) => { cp.extendedAuditRetention = e.target.checked; render(); } }), "Extended Audit"]),
        el("label", { class: "switch" }, [el("input", { type: "checkbox", checked: cp.multiLevelApprovals, onChange: (e) => { cp.multiLevelApprovals = e.target.checked; render(); } }), "Multi-Level Approvals"]),
      ]),
      el("div", { class: "row-between", style: "padding-top:8px;border-top:1px solid var(--border)" }, [
        el("div", {}, [
          el("div", { class: "text-xs muted", text: `Volume Discount: ${est.volumeDiscountPercent}% · Annual Discount: ${est.annualDiscountPercent}%` }),
          el("div", { class: "kpi-value mono", style: "color:var(--blue-600)", text: `${formatUsdRef(est.netMonthlyMinor)}/mo` }),
        ]),
        isOwner
          ? el("button", {
              class: "btn btn-primary",
              text: "Request Custom Quote",
              onClick: () => saveCustomPlanQuote(state.company, cp, true, "Submitted via CompanyOS Web", activeRole()).then(() => toast("Custom quote requested.")),
            })
          : null,
      ]),
    ]),
  ];
}

function numField(label, val, onChange) {
  return el("div", { class: "field" }, [
    el("label", { text: label }),
    el("input", { class: "input mono", type: "number", value: String(val), onChange: (e) => onChange(Number(e.target.value || 1)) }),
  ]);
}

function renderAudit() {
  return [
    el("h2", { style: "margin:0", text: "Immutable Audit Logs" }),
    state.auditLogs.length === 0
      ? emptyState("No audit logs yet", "Every workspace mutation is permanently recorded here.")
      : el("div", { class: "stack" }, state.auditLogs.map((l) =>
          el("div", { class: "card stack" }, [
            el("div", { class: "row-between" }, [el("span", { class: "mono text-sm", style: "font-weight:700;color:var(--blue-600)", text: l.action }), badge(l.actorRole, "slate")]),
            el("span", { class: "text-sm", text: l.summary }),
          ])
        )),
  ];
}

function renderSettings() {
  const c = state.company;
  if (!c) return [el("div", { class: "card", text: "Loading company settings…" })];
  const name = el("input", { class: "input", value: c.name });
  const legal = el("input", { class: "input", value: c.legalName || "" });
  const email = el("input", { class: "input", value: c.contactEmail || "" });
  const phone = el("input", { class: "input", value: c.contactPhone || "" });
  const address = el("input", { class: "input", value: c.address || "" });
  const taxId = el("input", { class: "input", value: c.taxId || "" });
  const prefix = el("input", { class: "input mono", value: c.invoicePrefix || "INV" });
  const taxPct = el("input", { class: "input mono", type: "number", value: String((c.defaultTaxRateBps || 0) / 100) });
  const modeSel = el("select", { class: "select" }, OPERATING_MODES.map((m) => el("option", { value: m.key, selected: c.operatingMode === m.key, text: m.label })));
  const bActive = supportsBarcodeScanning(c.category || "", c.operatingMode || "");

  return [
    el("div", { class: "card stack" }, [
      el("h2", { style: "margin:0", text: "Company Profile & Settings" }),
      el("div", { class: "grid-2" }, [
        el("div", { class: "field" }, [el("label", { text: "Company / Shop Name" }), name]),
        el("div", { class: "field" }, [el("label", { text: "Legal Name" }), legal]),
        el("div", { class: "field" }, [el("label", { text: "Email" }), email]),
        el("div", { class: "field" }, [el("label", { text: "Phone" }), phone]),
        el("div", { class: "field" }, [el("label", { text: "Address" }), address]),
        el("div", { class: "field" }, [el("label", { text: "Tax ID / GSTIN" }), taxId]),
        el("div", { class: "field" }, [el("label", { text: "Default Tax %" }), taxPct]),
        el("div", { class: "field" }, [el("label", { text: "Invoice Prefix" }), prefix]),
      ]),
      el("div", { class: "field" }, [el("label", { text: "Operating Mode" }), modeSel]),
      el("div", { class: "row-between" }, [
        el("span", { class: "text-sm muted", text: bActive ? "Barcode scanning is enabled for Inventory & Quick Sale." : "Barcode scanning is hidden for service-only mode." }),
        badge(bActive ? "Barcode On" : "Off", bActive ? "teal" : "slate"),
      ]),
      el("div", { class: "row" }, [
        el("button", {
          class: "btn btn-primary",
          text: "Save Settings",
          onClick: (e) => withBusy(e.currentTarget, "Saving…", async () => {
            try {
              await updateCompanySettings(c.id, {
                name: name.value, legalName: legal.value, category: c.category, operatingMode: modeSel.value,
                contactEmail: email.value, contactPhone: phone.value, address: address.value, taxId: taxId.value,
                currencyCode: c.currencyCode, currencySymbol: c.currencySymbol, taxRegime: c.taxRegime,
                defaultTaxRateBps: Math.round((Number(taxPct.value) || 0) * 100),
                fiscalYearStartMonth: c.fiscalYearStartMonth || 4, invoicePrefix: prefix.value || "INV",
              }, activeRole());
              toast("Settings saved.");
            } catch (err) { toast(err.message); }
          }),
        }),
        !hasBundledFirebaseConfig()
          ? el("button", {
              class: "btn btn-outline",
              text: "Disconnect Firebase Config",
              onClick: () => confirmModal(
                "Disconnect Firebase?",
                "This clears the saved Firebase config from this browser and signs you out. You will need to paste it again to reconnect.",
                "Disconnect",
                async () => {
                  clearFirebaseConfig();
                  state.config = null;
                  await signOutUser().catch(() => {});
                  render();
                },
                true
              ),
            })
          : null,
      ]),
    ]),
  ];
}

function renderEmployeePortal() {
  const todayAtt = state.attendance.find((a) => a.dateKey === todayKey());
  return [
    el("div", { class: "hero-banner" }, [
      el("div", {}, [
        el("span", { class: "hero-pill", text: "EMPLOYEE PORTAL" }),
        el("h1", { text: `Hi, ${(state.user?.displayName || "Team Member").split(" ")[0]}` }),
        el("p", { text: "Isolated access — only your own tasks, attendance, leaves & payslips." }),
      ]),
    ]),
    el("div", { class: "row" }, [
      ["tasks", "My Tasks"], ["attendance", "Attendance"], ["leaves", "Leaves"], ["payslips", "Payslips"],
    ].map(([k, lbl]) => el("button", { class: `chip ${state.empRoute === k ? "selected" : ""}`, onClick: () => { state.empRoute = k; render(); }, text: lbl }))),
    state.empRoute === "tasks"
      ? (state.tasks.length ? el("div", { class: "stack" }, state.tasks.map((t) => el("div", { class: "card row-between" }, [
          el("div", {}, [el("strong", { text: t.title }), el("div", { class: "text-xs muted", text: `Due ${t.dueDate}` })]),
          t.status !== "DONE"
            ? el("button", { class: "btn btn-primary btn-sm", onClick: () => updateTaskStatus(activeLink().companyId, t.id, "DONE").then(() => toast("Task completed.")), text: "Mark Done" })
            : badge("DONE", "emerald"),
        ]))) : emptyState("No assigned tasks", "Tasks assigned to you appear here."))
      : state.empRoute === "attendance"
      ? el("div", { class: "card stack" }, [
          el("strong", { text: `Today · ${todayKey()}` }),
          !todayAtt
            ? el("button", { class: "btn btn-success", onClick: () => checkInAttendance(activeLink().companyId, null).then(() => toast("Checked in!")), text: "Check In Now" })
            : !todayAtt.checkOutTime
            ? el("button", { class: "btn btn-primary", onClick: () => checkOutAttendance(activeLink().companyId, todayAtt.id).then(() => toast("Checked out!")), text: `Check Out (In at ${todayAtt.checkInTime})` })
            : badge(`Completed (${todayAtt.checkInTime} - ${todayAtt.checkOutTime})`, "emerald"),
        ])
      : state.empRoute === "leaves"
      ? el("div", { class: "card stack" }, [
          el("button", {
            class: "btn btn-primary",
            text: "+ Apply Leave",
            onClick: () => {
              const reason = el("input", { class: "input" });
              const type = el("select", { class: "select" }, ["CASUAL", "SICK", "EARNED", "UNPAID"].map((t) => el("option", { value: t, text: t })));
              openModal("Apply Leave", [
                el("div", { class: "field" }, [el("label", { text: "Type" }), type]),
                el("div", { class: "field" }, [el("label", { text: "Reason *" }), reason]),
              ], [
                el("button", { class: "btn btn-outline", onClick: closeModal, text: "Cancel" }),
                el("button", { class: "btn btn-primary", text: "Submit", onClick: () => applyLeave(activeLink().companyId, null, { leaveType: type.value, reason: reason.value }).then(() => { closeModal(); toast("Leave applied."); }) }),
              ]);
            },
          }),
          ...state.leaves.map((l) => el("div", { class: "row-between" }, [el("span", { text: `${l.leaveType} · ${l.startDate}` }), badge(l.status, l.status === "APPROVED" ? "emerald" : "amber")])),
        ])
      : (state.payslips.length
          ? el("div", { class: "stack" }, state.payslips.map((p) => el("div", { class: "card row-between" }, [el("strong", { text: p.periodKey }), el("span", { class: "mono", text: formatMinor(p.netPayMinor, "$", p.currencyCode) })])))
          : emptyState("No payslips yet", "Published monthly payslips appear here.")),
  ];
}

function go(route) {
  state.route = route;
  state.sidebarOpen = false;
  render();
}

function renderShell() {
  const link = activeLink();
  const isEmployee = link?.role === "EMPLOYEE";
  const unread = state.notifications.filter((n) => n.status === "UNREAD").length;

  const navItems = isEmployee
    ? [["tasks", "Employee Portal"]]
    : [
        ["dashboard", "Dashboard"],
        ["inventory", "Inventory"],
        ["sales", "Billing & POS"],
        ["finance", "Finance"],
        ["employees", "Employees & Leave"],
        ["tasks", "Tasks"],
        ["reports", "Reports"],
        ["roles", "Roles & RBAC"],
        ["plans", "Plans & Custom"],
        ["audit", "Audit Logs"],
        ["settings", "Settings"],
      ];

  const mainNodes = isEmployee
    ? renderEmployeePortal()
    : state.route === "inventory" ? renderInventory()
    : state.route === "sales" ? renderSales()
    : state.route === "finance" ? renderFinance()
    : state.route === "employees" ? renderEmployees()
    : state.route === "tasks" ? renderTasks()
    : state.route === "reports" ? renderReports()
    : state.route === "roles" ? renderRoles()
    : state.route === "plans" ? renderPlans()
    : state.route === "audit" ? renderAudit()
    : state.route === "settings" ? renderSettings()
    : renderDashboard();

  return el("div", { class: "shell" }, [
    el("div", {
      class: `sidebar-backdrop ${state.sidebarOpen ? "open" : ""}`,
      "aria-hidden": "true",
      onClick: () => { state.sidebarOpen = false; render(); },
    }),
    el("aside", { class: `sidebar ${state.sidebarOpen ? "open" : ""}`, "aria-label": "Main navigation" }, [
      el("div", { class: "sidebar-brand" }, [
        brandLogo(true),
        el("div", {}, [el("strong", { text: "CompanyOS" }), el("span", { text: "One Control Centre" })]),
      ]),
      el("nav", { class: "sidebar-nav" }, navItems.map(([key, label]) =>
        el("button", {
          class: `nav-item ${!isEmployee && state.route === key ? "active" : ""}`,
          onClick: () => go(key),
          "aria-current": !isEmployee && state.route === key ? "page" : undefined,
        }, [icon(key), label])
      )),
      el("button", { class: "sidebar-card", onClick: openCompanySwitcher }, [
        el("small", { text: "Current Company" }),
        el("strong", { text: state.company?.name || link?.companyName || "Workspace" }),
      ]),
      !isEmployee && isAdminOrOwner()
        ? el("button", { class: "sidebar-plan", onClick: () => go("plans") }, [icon("plans"), "Plans & Custom Quote"])
        : null,
      el("label", { class: "sidebar-footer-row switch" }, [
        el("span", { class: "row", style: "gap:8px" }, [icon("moon"), "Dark Mode"]),
        el("input", {
          type: "checkbox",
          checked: state.darkMode,
          onChange: (e) => {
            state.darkMode = e.target.checked;
            localStorage.setItem(THEME_KEY, state.darkMode ? "1" : "0");
            applyTheme();
          },
        }),
      ]),
      el("button", { class: "nav-item", style: "color:#fda4af", onClick: () => signOutUser() }, [icon("logout"), "Logout"]),
    ]),
    el("div", { class: "main-area" }, [
      el("header", { class: "topbar" }, [
        el("div", { class: "topbar-left" }, [
          el("button", {
            class: "icon-btn mobile-menu-btn",
            "aria-label": "Open menu",
            onClick: () => { state.sidebarOpen = !state.sidebarOpen; render(); },
          }, [icon("menu")]),
          el("div", { class: "topbar-title" }, [
            el("strong", { text: state.company?.name || link?.companyName || "CompanyOS" }),
            el("span", { text: isEmployee ? "Employee Portal" : `${link?.role || "OWNER"} Control Centre` }),
          ]),
        ]),
        el("div", { class: "topbar-actions" }, [
          el("button", { class: "btn btn-outline btn-sm", onClick: openCompanySwitcher, text: "Switch" }),
          !isEmployee
            ? el("button", {
                class: "icon-btn",
                "aria-label": unread > 0 ? `Notifications (${unread} unread)` : "Notifications",
                onClick: () => openModal(
                  "Notifications",
                  state.notifications.length
                    ? state.notifications.map((n) => el("div", {
                        class: "card",
                        style: "cursor:pointer",
                        onClick: () => markNotificationRead(state.company.id, n.id),
                      }, [el("strong", { text: n.title }), el("div", { class: "text-xs muted", text: n.message })]))
                    : [el("p", { class: "muted", text: "No alerts right now." })],
                  [el("button", { class: "btn btn-outline", onClick: closeModal, text: "Close" })]
                ),
              }, [
                icon("bell"),
                unread > 0 ? el("span", { class: "badge-dot", text: String(unread) }) : null,
              ])
            : null,
        ]),
      ]),
      el("main", { class: "content" }, [
        state.error
          ? renderErrorBanner(
              state.error,
              () => { state.error = ""; detachTenantListeners(); attachTenantListeners(); render(); },
              () => { state.error = ""; render(); }
            )
          : null,
        ...mainNodes,
      ]),
    ]),
  ]);
}

function render() {
  applyTheme();
  const root = document.getElementById("app");
  if (!root) return;

  let view;
  if (!state.config || state.showConfigEditor) view = renderConfigScreen();
  else if (state.booting) view = renderLoadingSkeleton();
  else if (!state.user) view = renderAuthScreen();
  else if (!state.linksLoaded) view = renderLoadingSkeleton();
  else if (state.showOnboarding || !activeLink()) view = renderOnboarding();
  else view = renderShell();

  root.replaceChildren(view);
}

applyTheme();
bootFirebase();
