export const WALK_IN_CUSTOMER_ID = "walk_in";

export const BUSINESS_CATEGORIES = [
  "General Store / Kirana",
  "Medical / Pharmacy",
  "Retail & Wholesale",
  "Services & Agency",
  "Manufacturing & Distribution",
  "Technology & SaaS",
  "Healthcare & Clinic",
  "Hospitality & Food",
  "Construction & Trades",
  "Other",
];

export const OPERATING_MODES = [
  { key: "RETAIL_POS", label: "General Store / Counter POS", summary: "Fast walk-in bills for kirana, medical & retail shops — no customer required" },
  { key: "COMMERCE", label: "Commerce & Inventory", summary: "Prioritizes stock, SKU alerts, sales, and GST/tax billing" },
  { key: "SERVICES", label: "Services & Billing", summary: "Prioritizes clients, invoicing, tasks, and staff time" },
  { key: "BALANCED", label: "Balanced Enterprise", summary: "Full visibility across finance, inventory, HR, and operations" },
  { key: "MANUFACTURING", label: "Production & Distribution", summary: "Multi-stage stock movements, orders, and workforce tracking" },
];

export const TAX_REGIMES = [
  { key: "GST", label: "GST (CGST/SGST/IGST)" },
  { key: "SALES_TAX", label: "Sales Tax" },
  { key: "VAT", label: "VAT" },
  { key: "NONE", label: "No Tax / Exempt" },
];

export const SUPPORTED_CURRENCIES = [
  { code: "INR", symbol: "₹", name: "Indian Rupee" },
  { code: "USD", symbol: "$", name: "US Dollar" },
  { code: "EUR", symbol: "€", name: "Euro" },
  { code: "GBP", symbol: "£", name: "British Pound" },
  { code: "AED", symbol: "AED", name: "UAE Dirham" },
  { code: "SGD", symbol: "S$", name: "Singapore Dollar" },
];

export function recommendOperatingMode(category = "") {
  const c = category.toLowerCase();
  if (c.includes("general store") || c.includes("kirana") || c.includes("medical") || c.includes("pharmacy")) return "RETAIL_POS";
  if (c.includes("retail") || c.includes("hospitality")) return "COMMERCE";
  if (c.includes("manufacturing") || c.includes("construction")) return "MANUFACTURING";
  if (c.includes("services") || c.includes("technology") || c.includes("healthcare")) return "SERVICES";
  return "BALANCED";
}

export function supportsBarcodeScanning(category = "", operatingMode = "") {
  if (["RETAIL_POS", "COMMERCE", "MANUFACTURING"].includes(operatingMode)) return true;
  const c = category.toLowerCase();
  return [
    "general store", "kirana", "medical", "pharmacy", "retail",
    "wholesale", "manufacturing", "distribution", "hospitality",
    "food", "grocery", "supermarket", "hardware",
  ].some((kw) => c.includes(kw));
}

export function normalizeScannedBarcode(raw = "") {
  return String(raw).trim().replace(/\s+/g, "").toUpperCase().slice(0, 60);
}

export function calculateInvoiceTotals(lines, taxRegime = "GST", interStateGst = false) {
  let subtotalMinor = 0;
  let discountMinor = 0;
  let cgstMinor = 0;
  let sgstMinor = 0;
  let igstMinor = 0;
  let taxMinor = 0;
  const lineTotalsMinor = [];

  for (const line of lines || []) {
    const qty = Math.max(0, Math.floor(Number(line.quantity) || 0));
    const unit = Math.max(0, Math.floor(Number(line.unitPriceMinor) || 0));
    const gross = qty * unit;
    const disc = Math.min(gross, Math.max(0, Math.floor(Number(line.discountMinor) || 0)));
    const taxable = gross - disc;
    const rate = taxRegime === "NONE" ? 0 : Math.min(5000, Math.max(0, Math.floor(Number(line.taxRateBps) || 0)));
    const lineTax = Math.floor((taxable * rate) / 10000);

    if (taxRegime === "GST") {
      if (interStateGst) igstMinor += lineTax;
      else {
        const half = Math.floor(lineTax / 2);
        cgstMinor += half;
        sgstMinor += lineTax - half;
      }
    }

    subtotalMinor += gross;
    discountMinor += disc;
    taxMinor += lineTax;
    lineTotalsMinor.push(taxable + lineTax);
  }

  return {
    subtotalMinor,
    discountMinor,
    cgstMinor,
    sgstMinor,
    igstMinor,
    taxMinor,
    grandTotalMinor: subtotalMinor - discountMinor + taxMinor,
    lineTotalsMinor,
  };
}

export const FIXED_PLANS = [
  {
    tier: "FREE",
    label: "Free",
    monthlyPriceMinor: 0,
    annualMonthlyPriceMinor: 0,
    maxEmployees: 5,
    maxProducts: 100,
    maxBranches: 1,
    maxMonthlyInvoices: 50,
    maxWorkspaces: 1,
    highlights: [
      "1 company workspace & Employee Portal",
      "Up to 5 employees & 100 SKUs",
      "50 invoices/month & walk-in bills",
      "Core tasks, attendance & audit log",
    ],
  },
  {
    tier: "PRO",
    label: "Pro",
    monthlyPriceMinor: 2900,
    annualMonthlyPriceMinor: 2400,
    maxEmployees: 25,
    maxProducts: 1500,
    maxBranches: 3,
    maxMonthlyInvoices: 500,
    maxWorkspaces: 3,
    highlights: [
      "Up to 3 companies & 25 employees",
      "1,500 SKUs & low-stock alerts",
      "500 GST/tax invoices per month",
      "Payroll runs, leave & finance ledger",
    ],
  },
  {
    tier: "PREMIUM",
    label: "Premium",
    monthlyPriceMinor: 3900,
    annualMonthlyPriceMinor: 3200,
    maxEmployees: 75,
    maxProducts: 10000,
    maxBranches: 10,
    maxMonthlyInvoices: 3000,
    maxWorkspaces: 10,
    highlights: [
      "Up to 10 companies & 75 employees",
      "10,000 SKUs & 10 branches",
      "3,000 invoices/month & full reports",
      "Configurable RBAC & priority limits",
    ],
  },
];

export function calculateCustomPlan(input) {
  const employees = Math.min(50000, Math.max(1, Math.floor(Number(input.employeeCount) || 1)));
  const skus = Math.min(1000000, Math.max(100, Math.floor(Number(input.skuCapacity) || 100)));
  const branches = Math.min(1000, Math.max(1, Math.floor(Number(input.branchCount) || 1)));
  const invoices = Math.min(500000, Math.max(100, Math.floor(Number(input.monthlyInvoiceVolume) || 100)));
  const workspaces = Math.min(500, Math.max(1, Math.floor(Number(input.workspaceCount) || 1)));

  const baseFee = 4900;
  const empCost =
    Math.min(employees, 200) * 250 +
    Math.max(0, Math.min(employees - 200, 800)) * 200 +
    Math.max(0, employees - 1000) * 160;
  const skuBlocks = Math.floor((skus + 999) / 1000);
  const skuCost = skuBlocks * 600;
  const branchCost = branches * 1200;
  const invBlocks = Math.floor((invoices + 999) / 1000);
  const invCost = invBlocks * 500;
  const extraWorkspaces = Math.max(0, workspaces - 1);
  const wsCost = extraWorkspaces * 800;

  const items = [
    { label: "Enterprise platform base", detail: "Isolated tenants & Employee Portal", monthlyAmountMinor: baseFee },
    { label: "Employee seats", detail: `${employees} active seats (tiered)`, monthlyAmountMinor: empCost },
    { label: "Inventory SKU capacity", detail: `${skus.toLocaleString()} SKUs (${skuBlocks}×1k blocks)`, monthlyAmountMinor: skuCost },
    { label: "Branches / warehouses", detail: `${branches} active locations`, monthlyAmountMinor: branchCost },
    { label: "Invoice throughput", detail: `${invoices.toLocaleString()}/mo (${invBlocks}×1k blocks)`, monthlyAmountMinor: invCost },
  ];
  if (extraWorkspaces > 0) items.push({ label: "Extra company workspaces", detail: `${extraWorkspaces} additional companies`, monthlyAmountMinor: wsCost });
  if (input.extendedAuditRetention) items.push({ label: "Extended audit retention", detail: "Multi-year compliance logs", monthlyAmountMinor: 1900 });
  if (input.multiLevelApprovals) items.push({ label: "Multi-level approvals", detail: "Department & finance gates", monthlyAmountMinor: 2400 });
  if (input.customRoleTemplates) items.push({ label: "Custom role templates", detail: "Tailored presets across entities", monthlyAmountMinor: 1500 });

  const grossMonthlyMinor = items.reduce((s, it) => s + it.monthlyAmountMinor, 0);
  const volumeDiscountPercent = employees >= 1000 || skus >= 100000 ? 15 : employees >= 250 || skus >= 25000 ? 10 : employees >= 100 || skus >= 10000 ? 5 : 0;
  const afterVol = grossMonthlyMinor - Math.floor((grossMonthlyMinor * volumeDiscountPercent) / 100);
  const annualDiscountPercent = input.billingCycle === "ANNUAL" ? 15 : 0;
  const netMonthlyMinor = afterVol - Math.floor((afterVol * annualDiscountPercent) / 100);

  return {
    items,
    grossMonthlyMinor,
    volumeDiscountPercent,
    annualDiscountPercent,
    netMonthlyMinor,
    netAnnualMinor: netMonthlyMinor * 12,
  };
}

export function formatMinor(amountMinor, currencySymbol = "₹", currencyCode = "INR") {
  const val = (Number(amountMinor) || 0) / 100;
  try {
    const loc = currencyCode === "INR" ? "en-IN" : "en-US";
    return `${currencySymbol}${new Intl.NumberFormat(loc, { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(val)}`;
  } catch {
    return `${currencySymbol}${val.toFixed(2)}`;
  }
}

export function formatUsdRef(amountMinor) {
  return formatMinor(amountMinor, "$", "USD");
}

export function parseMajorToMinor(raw) {
  const cleaned = String(raw || "").trim().replace(/,/g, "");
  if (!cleaned) return 0;
  const parsed = Number(cleaned);
  if (!Number.isFinite(parsed) || parsed < 0) return 0;
  return Math.round(parsed * 100);
}

export function todayKey() {
  return new Date().toISOString().slice(0, 10);
}

export function periodKeyNow() {
  return new Date().toISOString().slice(0, 7);
}

export function defaultRoleConfigs(companyId) {
  return [
    {
      companyId, roleKey: "OWNER", label: "Owner",
      financialDataRead: true, financialDataWrite: true,
      employeesRead: true, employeesWrite: true,
      payrollRead: true, payrollWrite: true,
      inventoryRead: true, inventoryWrite: true,
      invoicesRead: true, invoicesWrite: true,
      reportsRead: true, settingsWrite: true,
    },
    {
      companyId, roleKey: "ADMINISTRATOR", label: "Administrator",
      financialDataRead: true, financialDataWrite: true,
      employeesRead: true, employeesWrite: true,
      payrollRead: true, payrollWrite: false,
      inventoryRead: true, inventoryWrite: true,
      invoicesRead: true, invoicesWrite: true,
      reportsRead: true, settingsWrite: true,
    },
    {
      companyId, roleKey: "MANAGER", label: "Manager",
      financialDataRead: false, financialDataWrite: false,
      employeesRead: true, employeesWrite: true,
      payrollRead: false, payrollWrite: false,
      inventoryRead: true, inventoryWrite: true,
      invoicesRead: true, invoicesWrite: true,
      reportsRead: true, settingsWrite: false,
    },
    {
      companyId, roleKey: "EMPLOYEE", label: "Employee",
      financialDataRead: false, financialDataWrite: false,
      employeesRead: false, employeesWrite: false,
      payrollRead: false, payrollWrite: false,
      inventoryRead: false, inventoryWrite: false,
      invoicesRead: false, invoicesWrite: false,
      reportsRead: false, settingsWrite: false,
    },
  ];
}
