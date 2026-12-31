// CompanyOS Web — Firebase Web App configuration loader.
//
// TO SKIP THE SETUP SCREEN FOR EVERYONE:
// Replace the placeholder values inside PUBLIC_FIREBASE_WEB_CONFIG below
// with your Web App config from Firebase Console -> Project Settings -> Your apps (</>).
// (Only paste the public Web firebaseConfig — NEVER private service-account keys.)
// Keep your GitHub Pages domain listed in Authentication -> Settings -> Authorized domains.

export const DEFAULT_PROJECT_ID = "gen-lang-client-0531487239";
export const DEFAULT_DATABASE_ID = "ai-studio-android-companyo-58c3727e-a956-4608-8787-d9be958d4460";

export const PUBLIC_FIREBASE_WEB_CONFIG = {
  apiKey: "AIzaSyAkZTZSlUL-L7QF6DB3GeG_UC85L0OqgFI",
  authDomain: "gen-lang-client-0531487239.firebaseapp.com",
  projectId: DEFAULT_PROJECT_ID,
  storageBucket: "gen-lang-client-0531487239.firebasestorage.app",
  messagingSenderId: "375524649992",
  appId: "1:375524649992:web:2f12a0dba6e6256258f5bd",
  databaseId: DEFAULT_DATABASE_ID,
};

const STORAGE_KEY = "companyos_web_firebase_config_v1";

function isValidConfigValue(val) {
  const s = String(val || "").trim();
  return s.length > 0 && !s.startsWith("PASTE_") && s !== "...";
}

export function getBundledFirebaseConfig() {
  const c = PUBLIC_FIREBASE_WEB_CONFIG;
  if (
    isValidConfigValue(c.apiKey) &&
    isValidConfigValue(c.authDomain) &&
    isValidConfigValue(c.projectId)
  ) {
    return {
      apiKey: String(c.apiKey).trim(),
      authDomain: String(c.authDomain).trim(),
      projectId: String(c.projectId).trim(),
      appId: isValidConfigValue(c.appId) ? String(c.appId).trim() : "",
      storageBucket: isValidConfigValue(c.storageBucket) ? String(c.storageBucket).trim() : "",
      messagingSenderId: isValidConfigValue(c.messagingSenderId) ? String(c.messagingSenderId).trim() : "",
      databaseId: isValidConfigValue(c.databaseId) ? String(c.databaseId).trim() : DEFAULT_DATABASE_ID,
    };
  }
  return null;
}

export function hasBundledFirebaseConfig() {
  return getBundledFirebaseConfig() !== null;
}

export function loadSavedFirebaseConfig() {
  const bundled = getBundledFirebaseConfig();
  if (bundled) return bundled;
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!parsed || !isValidConfigValue(parsed.apiKey) || !isValidConfigValue(parsed.projectId) || !isValidConfigValue(parsed.authDomain)) return null;
    return {
      ...parsed,
      databaseId: parsed.databaseId || DEFAULT_DATABASE_ID,
    };
  } catch {
    return null;
  }
}

export function saveFirebaseConfig(config) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify({
    apiKey: String(config.apiKey).trim(),
    authDomain: String(config.authDomain).trim(),
    projectId: String(config.projectId).trim(),
    appId: String(config.appId || "").trim(),
    storageBucket: String(config.storageBucket || "").trim(),
    messagingSenderId: String(config.messagingSenderId || "").trim(),
    databaseId: String(config.databaseId || DEFAULT_DATABASE_ID).trim(),
  }));
}

export function clearFirebaseConfig() {
  localStorage.removeItem(STORAGE_KEY);
}

/**
 * Safely parses either JSON or a copied Firebase console JS config snippet
 * without using eval().
 */
export function parseFirebaseSnippet(rawText) {
  const text = String(rawText || "").trim();
  if (!text) throw new Error("Paste your Firebase Web config first.");
  try {
    const json = JSON.parse(text);
    if (json && json.apiKey && json.authDomain && json.projectId) return json;
  } catch {
    // Fallback: extract quoted key/value pairs from Firebase JS snippet
  }
  const pick = (key) => {
    const m = text.match(new RegExp(`${key}\\s*[:=]\\s*["']([^"']+)["']`));
    return m ? m[1] : "";
  };
  const cfg = {
    apiKey: pick("apiKey"),
    authDomain: pick("authDomain"),
    projectId: pick("projectId"),
    appId: pick("appId"),
    storageBucket: pick("storageBucket"),
    messagingSenderId: pick("messagingSenderId"),
    databaseId: pick("databaseId") || DEFAULT_DATABASE_ID,
  };
  if (!cfg.apiKey || !cfg.authDomain || !cfg.projectId) {
    throw new Error("Could not find apiKey, authDomain, and projectId in the pasted config.");
  }
  return cfg;
}
