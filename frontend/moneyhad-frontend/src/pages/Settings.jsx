import { useState } from "react";
import { useNavigate } from "react-router-dom";
import AppLayout from "../components/AppLayout";
import { useTheme } from "../context/ThemeContext";

export default function Settings() {
  const { dark, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const email = localStorage.getItem("email") || "";
  const consentKey = `ai_consent_${email}`;
  const [aiConsent, setAiConsent] = useState(() => localStorage.getItem(consentKey) === "true");

  const handleToggleConsent = () => {
    const next = !aiConsent;
    localStorage.setItem(consentKey, String(next));
    setAiConsent(next);
  };

  return (
    <AppLayout title="Settings" subtitle="Appearance, AI privacy preferences, and session controls">
      <div className="max-w-3xl space-y-5">
        {/* Theme */}
        <div className="card-surface p-6 flex items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-bold">Theme Appearance</h2>
            <p className="text-xs mt-1" style={{ color: "var(--text-secondary)" }}>
              Switch between Light and Dark fintech workspace themes.
            </p>
          </div>
          <button
            type="button"
            onClick={toggleTheme}
            className="px-4 py-2 rounded-xl text-xs font-semibold border"
            style={{ background: "var(--bg-subtle)", borderColor: "var(--border-color)" }}
          >
            {dark ? "Switch to Light Mode" : "Switch to Dark Mode"}
          </button>
        </div>

        {/* AI Consent */}
        <div className="card-surface p-6 flex items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-bold">Google Gemini AI Processing</h2>
            <p className="text-xs mt-1 max-w-lg" style={{ color: "var(--text-secondary)" }}>
              When enabled, anonymized financial summaries (never your name, email, or credentials) are sent to Google Gemini to generate budgeting insights and Copilot answers. When disabled, only local rule-based guidance is shown.
            </p>
          </div>
          <button
            type="button"
            onClick={handleToggleConsent}
            className={`px-4 py-2 rounded-xl text-xs font-semibold text-white flex-shrink-0 ${
              aiConsent ? "bg-emerald-600" : "bg-slate-600"
            }`}
          >
            {aiConsent ? "Enabled" : "Disabled"}
          </button>
        </div>

        {/* Session */}
        <div className="card-surface p-6 flex items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-bold">Session Management</h2>
            <p className="text-xs mt-1" style={{ color: "var(--text-secondary)" }}>
              Signed in as <span className="font-semibold">{email || "Authenticated User"}</span>.
            </p>
          </div>
          <button
            type="button"
            onClick={() => {
              localStorage.removeItem("token");
              localStorage.removeItem("email");
              localStorage.removeItem("name");
              navigate("/");
            }}
            className="px-4 py-2 rounded-xl text-xs font-semibold bg-rose-500/15 text-rose-500 hover:bg-rose-500/25"
          >
            Sign Out
          </button>
        </div>
      </div>
    </AppLayout>
  );
}
