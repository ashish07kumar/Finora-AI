import { Link, useLocation, useNavigate } from "react-router-dom";
import { useState } from "react";
import FinoraLogo from "./FinoraLogo";

const NAV_ITEMS = [
  {
    to: "/dashboard", label: "Dashboard", grad: "#6366F1,#4F46E5",
    icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}><rect x="3" y="3" width="7" height="7" rx="1.5" /><rect x="14" y="3" width="7" height="7" rx="1.5" /><rect x="3" y="14" width="7" height="7" rx="1.5" /><rect x="14" y="14" width="7" height="7" rx="1.5" /></svg>,
  },
  {
    to: "/expenses", label: "Transactions", grad: "#EC4899,#F43F5E",
    icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}><path strokeLinecap="round" strokeLinejoin="round" d="M3 10h18M7 15h1m4 0h1m-7 4h12a3 3 0 003-3V8a3 3 0 00-3-3H6a3 3 0 00-3 3v8a3 3 0 003 3z" /></svg>,
  },
  {
    to: "/analytics", label: "Analytics", grad: "#3B82F6,#06B6D4",
    icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}><path strokeLinecap="round" strokeLinejoin="round" d="M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z" /></svg>,
  },
  {
    to: "/budget", label: "Budget Planner", grad: "#F59E0B,#D97706",
    icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}><path strokeLinecap="round" strokeLinejoin="round" d="M11 3.055A9.001 9.001 0 1020.945 13H11V3.055z" /><path strokeLinecap="round" strokeLinejoin="round" d="M20.488 9H15V3.512A9.025 9.025 0 0120.488 9z" /></svg>,
  },
  {
    to: "/goals", label: "Savings Goals", grad: "#10B981,#059669",
    icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}><circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="5" /><circle cx="12" cy="12" r="1.5" fill="currentColor" /></svg>,
  },
  {
    to: "/copilot", label: "AI Copilot", grad: "#8B5CF6,#6366F1",
    icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}><path strokeLinecap="round" strokeLinejoin="round" d="M9.813 15.904L9 18.75l-.813-2.846a4.5 4.5 0 00-3.09-3.09L2.25 12l2.846-.813a4.5 4.5 0 003.09-3.09L9 5.25l.813 2.846a4.5 4.5 0 003.09 3.09L15.75 12l-2.846.813a4.5 4.5 0 00-3.09 3.09z" /></svg>,
  },
  {
    to: "/reports", label: "Reports", grad: "#14B8A6,#0D9488",
    icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}><path strokeLinecap="round" strokeLinejoin="round" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z" /></svg>,
  },
  {
    to: "/profile", label: "Profile", grad: "#6366F1,#8B5CF6",
    icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}><path strokeLinecap="round" strokeLinejoin="round" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" /></svg>,
  },
  {
    to: "/settings", label: "Settings", grad: "#64748B,#475569",
    icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}><path strokeLinecap="round" strokeLinejoin="round" d="M10.325 4.317c.426-1.756 2.924-1.756 3.35 0a1.724 1.724 0 002.573 1.066c1.543-.94 3.31.826 2.37 2.37a1.724 1.724 0 001.065 2.572c1.756.426 1.756 2.924 0 3.35a1.724 1.724 0 00-1.066 2.573c.94 1.543-.826 3.31-2.37 2.37a1.724 1.724 0 00-2.572 1.065c-.426 1.756-2.924 1.756-3.35 0a1.724 1.724 0 00-2.573-1.066c-1.543.94-3.31-.826-2.37-2.37a1.724 1.724 0 00-1.065-2.572c-1.756-.426-1.756-2.924 0-3.35a1.724 1.724 0 001.066-2.573c-.94-1.543.826-3.31 2.37-2.37.996.608 2.296.07 2.572-1.065z" /><circle cx="12" cy="12" r="3" /></svg>,
  },
];

export default function Sidebar({ mobileOpen = false, onCloseMobile = () => { } }) {
  const location = useLocation();
  const navigate = useNavigate();
  const [collapsed, setCollapsed] = useState(() => localStorage.getItem("sidebar_collapsed") === "true");

  const name = localStorage.getItem("name") || "User";
  const email = localStorage.getItem("email") || "";
  const inits = name.trim().split(/\s+/).map((w) => w[0]).join("").toUpperCase().slice(0, 2) || "U";

  const toggleCollapse = () => {
    setCollapsed((prev) => {
      localStorage.setItem("sidebar_collapsed", String(!prev));
      return !prev;
    });
  };

  const sidebarContent = (
    <aside
      className="h-screen flex flex-col select-none transition-all duration-200"
      style={{
        width: collapsed ? 76 : 248,
        minWidth: collapsed ? 76 : 248,
        background: "#0F172A",
        borderRight: "1px solid rgba(255,255,255,0.07)",
        overflow: "hidden",
      }}
    >
      {/* Brand Header */}
      <div className="px-4 py-5 flex items-center justify-between border-b border-white/10 flex-shrink-0">
        <Link to="/dashboard" className="flex items-center gap-3 min-w-0" onClick={onCloseMobile}>
          <FinoraLogo size={36} />
          {!collapsed && (
            <div className="min-w-0">
              <p className="text-white font-bold text-sm tracking-tight truncate">Finora AI</p>
              <p className="text-[10px] font-medium text-indigo-400 truncate">Smart Finance Platform</p>
            </div>
          )}
        </Link>

        {/* Collapse button (desktop) */}
        <button
          type="button"
          onClick={toggleCollapse}
          aria-label="Toggle sidebar width"
          className="hidden lg:flex p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-white/10 transition-colors"
        >
          <svg className={`w-4 h-4 transition-transform ${collapsed ? "rotate-180" : ""}`} fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
            <path strokeLinecap="round" strokeLinejoin="round" d="M15 19l-7-7 7-7" />
          </svg>
        </button>

        {/* Close button (mobile) */}
        <button
          type="button"
          onClick={onCloseMobile}
          aria-label="Close navigation"
          className="lg:hidden p-1.5 rounded-lg text-slate-400 hover:text-white"
        >
          <svg className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
            <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
          </svg>
        </button>
      </div>

      {/* Navigation Links */}
      <nav className="flex-1 overflow-y-auto px-2.5 py-4 space-y-1">
        {NAV_ITEMS.map((item) => {
          const active = location.pathname === item.to;
          return (
            <Link
              key={item.to}
              to={item.to}
              onClick={onCloseMobile}
              title={collapsed ? item.label : undefined}
              className={`relative flex items-center gap-3 px-3 py-2.5 rounded-xl text-[13px] transition-all ${active
                  ? "text-white font-semibold"
                  : "text-slate-400 hover:text-slate-100 hover:bg-white/5 font-medium"
                }`}
              style={
                active
                  ? {
                    background: "rgba(99,102,241,0.18)",
                    border: "1px solid rgba(99,102,241,0.35)",
                  }
                  : { border: "1px solid transparent" }
              }
            >
              {active && (
                <span
                  className="absolute left-0 top-1/2 -translate-y-1/2 w-[3px] h-5 rounded-r"
                  style={{ background: "linear-gradient(180deg, #6366F1, #8B5CF6)" }}
                />
              )}
              <div
                className="w-7 h-7 rounded-lg flex items-center justify-center flex-shrink-0"
                style={{
                  background: active ? `linear-gradient(135deg, ${item.grad})` : "rgba(255,255,255,0.06)",
                  color: active ? "#FFFFFF" : "#94A3B8",
                }}
              >
                <span className="w-4 h-4 block">{item.icon}</span>
              </div>
              {!collapsed && <span className="truncate flex-1">{item.label}</span>}
              {!collapsed && active && (
                <span className="w-1.5 h-1.5 rounded-full bg-indigo-400 pulse-dot flex-shrink-0" />
              )}
            </Link>
          );
        })}
      </nav>

      {/* User Footer & Sign Out */}
      <div className="p-2.5 border-t border-white/10 space-y-1.5 flex-shrink-0">
        {!collapsed && (
          <div className="flex items-center gap-2.5 px-3 py-2 rounded-xl bg-white/5 border border-white/10">
            <div
              className="w-8 h-8 rounded-lg flex items-center justify-center text-xs font-bold text-white flex-shrink-0"
              style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
            >
              {inits}
            </div>
            <div className="min-w-0">
              <p className="text-xs font-semibold text-white truncate capitalize">{name}</p>
              <p className="text-[10px] text-slate-400 truncate">{email}</p>
            </div>
          </div>
        )}

        <button
          type="button"
          onClick={() => {
            localStorage.removeItem("token");
            localStorage.removeItem("email");
            localStorage.removeItem("name");
            navigate("/");
          }}
          title={collapsed ? "Sign Out" : undefined}
          className="flex items-center gap-3 w-full px-3 py-2.5 rounded-xl text-[13px] font-semibold text-rose-400 hover:bg-rose-500/10 transition-colors"
        >
          <div className="w-7 h-7 rounded-lg bg-rose-500/15 flex items-center justify-center flex-shrink-0">
            <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
              <path strokeLinecap="round" strokeLinejoin="round" d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1" />
            </svg>
          </div>
          {!collapsed && <span>Sign Out</span>}
        </button>
      </div>
    </aside>
  );

  return (
    <>
      {/* Desktop sticky sidebar */}
      <div className="hidden lg:block sticky top-0 h-screen flex-shrink-0 z-30">
        {sidebarContent}
      </div>

      {/* Mobile drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="fixed inset-0 bg-slate-950/60 backdrop-blur-sm" onClick={onCloseMobile} />
          <div className="relative z-10">{sidebarContent}</div>
        </div>
      )}
    </>
  );
}
