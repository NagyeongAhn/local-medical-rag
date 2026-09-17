import { Toaster } from "@/components/ui/sonner";
import { TooltipProvider } from "@/components/ui/tooltip";
import NotFound from "@/pages/NotFound";
import Landing from "@/pages/Landing";
import Login from "./pages/Login";
import { Redirect, Route, Switch } from "wouter";
import ErrorBoundary from "./components/ErrorBoundary";
import { ThemeProvider } from "./contexts/ThemeContext";
import Dashboard from "./pages/Dashboard";
import { useAuth } from "./_core/hooks/useAuth";
import { readSession } from "./lib/api";

function Router() {
  const { isAuthenticated, loading, error, refresh } = useAuth();
  if (loading) return <div className="min-h-screen bg-[#fffaf0]" />;
  if (error && readSession()) return <main className="auth-shell"><section role="alert"><p>로그인 상태를 확인하지 못했습니다.</p><p>{error.message}</p><button onClick={refresh}>다시 확인하기</button></section></main>;
  return (
    <Switch>
      <Route path="/" component={isAuthenticated ? Dashboard : Landing} />
      <Route path="/login">{isAuthenticated ? <Redirect to="/dashboard" /> : <Login />}</Route>
      <Route path="/signup">{isAuthenticated ? <Redirect to="/dashboard" /> : <Login register />}</Route>
      <Route path="/dashboard" component={isAuthenticated ? Dashboard : Landing} />
      <Route path="/404" component={NotFound} />
      <Route component={NotFound} />
    </Switch>
  );
}

export default function App() {
  return (
    <ErrorBoundary>
      <ThemeProvider defaultTheme="light">
        <TooltipProvider>
          <Toaster />
          <Router />
        </TooltipProvider>
      </ThemeProvider>
    </ErrorBoundary>
  );
}
