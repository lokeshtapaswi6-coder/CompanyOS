// CompanyOS Web — git-safe Firebase Web App configuration loader.
// No API keys or secrets are hardcoded in this repository.
// Users connect their Firebase Web App config once via the Setup screen (stored in browser localStorage).

export const DEFAULT_PROJECT_ID = "gen-lang-client-0531487239";
export const DEFAULT_DATABASE_ID = "ai-studio-android-companyo-58c3727e-a956-4608-8787-d9be958d4460";

const STORAGE_KEY = "companyos_web_firebase_config_v1";

export function loadSavedFirebaseConfig() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!parsed || !parsed.apiKey || !parsed.projectId || !parsed.authDomain) return null;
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
