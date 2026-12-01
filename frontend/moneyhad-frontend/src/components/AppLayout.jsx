import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import Sidebar from "./Sidebar";
import Footer from "./Footer";
import { useTheme } from "../context/ThemeContext";
import api from "../services/api";

export default function AppLayout({ title, subtitle, actions, children }) {
  const { dark, toggleTheme } = useTheme();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [alertsOpen, setAlertsOpen] = useState(false);
  const [alerts, setAlerts] = useState([]);

  const name = localStorage.getItem("name") || "User";
  const initials = name.trim().split(/\s+/).map((w) => w[0]).join("").toUpperCase().slice(0, 2) || "U";
  const todayStr = new Date().toLocaleDateString("en-IN", { weekday: "short", day: "numeric", month: "short", year: "numeric" });

  useEffect(() => {
    const token = localStorage.getItem("token");
    if (!token) return;
    api
      .get("/api/intelligence/overview", { headers: { Authorization: `Bearer ${token}` } })
      .then((r) => setAlerts(r.data?.alerts || []))
      .catch(() => {});
  }, []);

  return (
    <div className="min-h-screen flex" style={{ background: "var(--bg-app)", color: "var(--text-primary)" }}>
      <Sidebar mobileOpen={mobileOpen} onCloseMobile={() => setMobileOpen(false)} />

      <div className="flex-1 flex flex-col min-w-0">
        {/* Global Top Navigation Bar */}
        <header
          className="sticky top-0 z-20 px-4 sm:px-8 py-3.5 flex items-center justify-between gap-4"
          style={{
            background: "var(--bg-topbar)",
            backdropFilter: "blur(14px)",
            borderBottom: "1px solid var(--border-color)",
          }}
        >
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              aria-label="Open navigation menu"
              className="lg:hidden p-2 rounded-xl border"
              style={{ borderColor: "var(--border-color)", background: "var(--bg-card)" }}
            >
              <svg className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                <path strokeLinecap="round" strokeLinejoin="round" d="M4 6h16M4 12h16M4 18h16" />
              </svg>
            </button>
            <div className="min-w-0">
              <h1 className="text-lg sm:text-xl font-bold truncate" style={{ color: "var(--text-primary)" }}>{title}</h1>
              {subtitle && <p className="text-xs truncate" style={{ color: "var(--text-secondary)" }}>{subtitle} • {todayStr}</p>}
            </div>
          </div>

          <div className="flex items-center gap-2.5 flex-shrink-0">
            {actions}

            {/* Alerts Bell */}
            <div className="relative">
              <button
                type="button"
                onClick={() => setAlertsOpen((v) => !v)}
                aria-label="Financial alerts"
                className="relative p-2.5 rounded-xl border transition-colors"
                style={{ borderColor: "var(--border-color)", background: "var(--bg-card)", color: "var(--text-primary)" }}
              >
                <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                  <path strokeLinecap="round" strokeLinejoin="round" d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9" />
                </svg>
                {alerts.length > 0 && (
                  <span className="absolute -top-1 -right-1 w-4 h-4 rounded-full bg-red-500 text-white text-[10px] font-bold flex items-center justify-center">
                    {alerts.length}
                  </span>
                )}
              </button>

              {alertsOpen && (
                <div
                  className="absolute right-0 mt-2 w-80 rounded-2xl p-4 shadow-xl z-40"
                  style={{ background: "var(--bg-card)", border: "1px solid var(--border-color)" }}
                >
                  <div className="flex items-center justify-between mb-3">
                    <span className="text-sm font-bold">Financial Alerts</span>
                    <button onClick={() => setAlertsOpen(false)} className="text-xs" style={{ color: "var(--text-secondary)" }}>Close</button>
                  </div>
                  {alerts.length === 0 ? (
                    <p className="text-xs py-4 text-center" style={{ color: "var(--text-secondary)" }}>No active spending alerts.</p>
                  ) : (
                    <div className="space-y-2.5 max-h-64 overflow-y-auto">
                      {alerts.map((a) => (
                        <div key={a.id} className="p-3 rounded-xl text-xs" style={{ background: "var(--bg-subtle)" }}>
                          <div className="flex items-center justify-between gap-2 mb-1">
                            <span className="font-semibold">{a.title}</span>
                            <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                              a.severity === "HIGH" ? "bg-red-100 text-red-700" :
                              a.severity === "MEDIUM" ? "bg-amber-100 text-amber-700" :
                              "bg-indigo-100 text-indigo-700"
                            }`}>{a.severity}</span>
                          </div>
                          <p style={{ color: "var(--text-secondary)" }}>{a.description}</p>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              )}
            </div>

            {/* Theme Toggle */}
            <button
              type="button"
              onClick={toggleTheme}
              aria-label="Toggle dark mode"
              className="p-2.5 rounded-xl border transition-colors"
              style={{ borderColor: "var(--border-color)", background: "var(--bg-card)", color: "var(--text-primary)" }}
            >
              {dark ? (
                <svg className="w-4 h-4 text-amber-400" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                  <path strokeLinecap="round" strokeLinejoin="round" d="M12 3v1m0 16v1m9-9h-1M4 12H3m15.364 6.364l-.707-.707M6.343 6.343l-.707-.707m12.728 0l-.707.707M6.343 17.657l-.707.707M16 12a4 4 0 11-8 0 4 4 0 018 0z" />
                </svg>
              ) : (
                <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                  <path strokeLinecap="round" strokeLinejoin="round" d="M20.354 15.354A9 9 0 018.646 3.646 9.003 9.003 0 0012 21a9.003 9.003 0 008.354-5.646z" />
                </svg>
              )}
            </button>

            {/* User Avatar */}
            <Link
              to="/profile"
              className="w-9 h-9 rounded-xl flex items-center justify-center text-xs font-bold text-white shadow-sm"
              style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
              title={name}
            >
              {initials}
            </Link>
          </div>
        </header>

        {/* Page Content */}
        <main className="flex-1 p-4 sm:p-8 max-w-[1400px] w-full mx-auto">
          {children}
        </main>

        <Footer compact />
      </div>
    </div>
  );
}
