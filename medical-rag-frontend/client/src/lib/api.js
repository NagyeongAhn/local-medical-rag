const SESSION_KEY = "medicray-backend-session";
export class ApiError extends Error {
  constructor(status, code, message) { super(message); this.status = status; this.code = code; }
}
export function readSession() {
  try {
    const session = JSON.parse(sessionStorage.getItem(SESSION_KEY) || "null");
    return session?.accessToken ? session : null;
  } catch { return null; }
}
export function saveSession(session) {
  if (session) sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
  else sessionStorage.removeItem(SESSION_KEY);
}
export async function request(path, { body, headers, ...options } = {}) {
  const token = readSession()?.accessToken;
  const response = await fetch("/api/backend" + path, {
    ...options,
    credentials: "omit",
    headers: {
      ...(body && !(body instanceof FormData) ? { "Content-Type": "application/json" } : {}),
      ...(token ? { Authorization: "Bearer " + token } : {}),
      ...headers,
    },
    body: body instanceof FormData ? body : body === undefined ? undefined : JSON.stringify(body),
  });
  const data = response.status === 204 ? null : await response.json().catch(() => null);
  if (!response.ok) {
    if (response.status === 401 && token) {
      saveSession(null);
      window.dispatchEvent(new Event("medicray:unauthorized"));
    }
    throw new ApiError(response.status, data?.code ?? "API_ERROR",
      data?.message ?? "요청을 처리하지 못했습니다. 다시 시도해 주세요.");
  }
  return data;
}
export const api = {
  register: credentials => request("/auth/register", { method: "POST", body: credentials }),
  login: credentials => request("/auth/login", { method: "POST", body: credentials }),
  me: () => request("/auth/me"),
  logout: () => request("/auth/logout", { method: "POST" }),
  documents: () => request("/documents"),
  upload: file => { const body = new FormData(); body.append("file", file); return request("/documents", { method: "POST", body }); },
  deleteDocument: id => request("/documents/" + encodeURIComponent(id), { method: "DELETE" }),
  embedDocument: id => request("/documents/" + encodeURIComponent(id) + "/embeddings", { method: "POST" }),
  searchDocument: (id, query, topK = 3) => request("/documents/" + encodeURIComponent(id) + "/search", { method: "POST", body: { query, topK } }),
  askCombined: body => request("/rag/questions", { method: "POST", body }),
  drugs: (itemName, pageNo = 1) => request("/drugs?" + new URLSearchParams({ itemName, pageNo, numOfRows: 10 })),
  storedDrugs: (itemName, pageNo = 1) => request("/drugs/stored?" + new URLSearchParams({ itemName, pageNo, numOfRows: 10 })),
  importDrugs: body => request("/drugs/import", { method: "POST", body }),
  embedDrug: itemSeq => request("/drugs/" + encodeURIComponent(itemSeq) + "/embeddings", { method: "POST" }),
  embedDrugBatch: batchSize => request("/drugs/embeddings/batch", { method: "POST", body: { batchSize } }),
  searchDrugs: (itemSeq, query) => request(itemSeq ? "/drugs/" + encodeURIComponent(itemSeq) + "/search" : "/drugs/search", { method: "POST", body: { query, topK: 5 } }),
};
