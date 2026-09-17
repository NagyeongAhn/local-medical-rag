import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api, readSession, saveSession } from "@/lib/api";

const AuthContext = createContext(null);
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const cache = useQueryClient();
  const clear = useCallback(() => { saveSession(null); setUser(null); cache.clear(); }, [cache]);
  const refresh = useCallback(async () => {
    if (!readSession()) { setUser(null); setLoading(false); return null; }
    setError(null);
    try { const current = await api.me(); setUser(current); return current; }
    catch (err) { setUser(null); setError(err); return null; }
    finally { setLoading(false); }
  }, []);
  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => {
    window.addEventListener("medicray:unauthorized", clear);
    return () => window.removeEventListener("medicray:unauthorized", clear);
  }, [clear]);
  async function login(credentials, register = false) {
    if (register) await api.register(credentials);
    const session = await api.login(credentials);
    saveSession(session);
    try { const current = await api.me(); cache.clear(); setError(null); setUser(current); return current; }
    catch (err) { clear(); throw err; }
  }
  async function logout() {
    try { if (readSession()) await api.logout(); }
    finally { clear(); }
  }
  return <AuthContext.Provider value={{ user, loading, error, isAuthenticated: Boolean(user), login, logout, refresh }}>{children}</AuthContext.Provider>;
}
export function useBackendAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("AuthProvider is required");
  return context;
}
