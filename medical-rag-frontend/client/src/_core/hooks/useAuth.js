import { useEffect } from "react";
import { startLogin } from "@/const";
import { useBackendAuth } from "@/contexts/AuthContext";
export function useAuth(options = {}) {
  const state = useBackendAuth();
  useEffect(() => {
    if (!options.redirectOnUnauthenticated || state.loading || state.isAuthenticated) return;
    if (options.redirectPath && window.location.pathname !== options.redirectPath)
      window.location.href = options.redirectPath;
    else if (!options.redirectPath) startLogin();
  }, [options.redirectOnUnauthenticated, options.redirectPath, state.loading, state.isAuthenticated]);
  return state;
}
