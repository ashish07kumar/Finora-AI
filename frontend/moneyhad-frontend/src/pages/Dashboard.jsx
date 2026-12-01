import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import api from "../services/api";
import AppLayout from "../components/AppLayout";
import { generatePdfReport } from "../services/pdfService";
import {
  PieChart, Pie, Cell, Tooltip, ResponsiveContainer,
  BarChart, Bar, XAxis, YAxis, CartesianGrid
} from "recharts";

const COLORS = ["#6366F1", "#3B82F6", "#10B981", "#F59E0B", "#EF4444", "#EC4899"];
const fmtINR = (v) => `₹${Math.round(Number(v || 0)).toLocaleString("en-IN")}`;

function StatCard({ label, value, sub, accent }) {
  return (
    <div className="card-surface p-5 card-hover">
      <p className="text-[11px] font-bold uppercase tracking-wider" style={{ color: "var(--text-secondary)" }}>{label}</p>
      <p className="text-2xl font-extrabold mt-2" style={{ color: accent || "var(--text-primary)" }}>{value}</p>
      {sub && <p className="text-xs mt-1" style={{ color: "var(--text-secondary)" }}>{sub}</p>}
    </div>
  );
}

export default function Dashboard() {
  const navigate = useNavigate();
  const [dashboard, setDashboard] = useState(null);
  const [insights, setInsights] = useState(null);
  const [insightsLoading, setInsightsLoading] = useState(false);
  const [insightsError, setInsightsError] = useState("");
  const [expandInsights, setExpandInsights] = useState(false);
  const [expenses, setExpenses] = useState([]);
  const [goal, setGoal] = useState(null);
  const [budgetPlan, setBudgetPlan] = useState(null);
  const [intel, setIntel] = useState(null);

  const userEmail = localStorage.getItem("email") || "";
  const consentKey = `ai_consent_${userEmail}`;
  const [aiConsent, setAiConsent] = useState(() => localStorage.getItem(consentKey) === "true");

  const fetchInsights = (refresh = false, consentOverride = aiConsent) => {
    if (insightsLoading) return;
    const token = localStorage.getItem("token");
    setInsightsLoading(true);
    setInsightsError("");
    api
      .get(`/api/dashboard/insights?refresh=${refresh}&consent=${consentOverride}`, {
        headers: { Authorization: `Bearer ${token}` },
      })
      .then((r) => setInsights(r.data))
      .catch((err) => {
        if (err.response?.status === 401) {
          localStorage.removeItem("token");
          navigate("/");
          return;
        }
        setInsightsError("Unable to load financial insights right now.");
      })
      .finally(() => setInsightsLoading(false));
  };

  useEffect(() => {
    const token = localStorage.getItem("token");
    const headers = { Authorization: `Bearer ${token}` };

    api.get("/api/dashboard", { headers }).then((r) => setDashboard(r.data)).catch(() => { localStorage.removeItem("token"); navigate("/"); });
    api.get("/api/expense/all", { headers }).then((r) => setExpenses(r.data || [])).catch(() => { });
    api.get("/api/goal", { headers }).then((r) => setGoal(r.data)).catch(() => { });
    api.get("/api/budget/plan", { headers }).then((r) => setBudgetPlan(r.data)).catch(() => { });
    api.get("/api/intelligence/overview", { headers }).then((r) => setIntel(r.data)).catch(() => { });
    api.get("/api/user/profile", { headers }).then((r) => {
      if (r.data?.name) localStorage.setItem("name", r.data.name);
    }).catch(() => { });

    fetchInsights(false, localStorage.getItem(consentKey) === "true");
  }, []);

  if (!dashboard) {
    return (
      <AppLayout title="Dashboard" subtitle="Loading financial overview">
        <div className="flex justify-center py-24"><div className="spinner" /></div>
      </AppLayout>
    );
  }

  const income = Number(dashboard.monthlyIncome || 0);
  const spent = Number(dashboard.totalSpent || 0);
  const balance = Number(dashboard.remainingBalance || 0);
  const savingsRate = income > 0 ? ((balance / income) * 100).toFixed(1) : "0.0";
  const budgetUsed = income > 0 ? Math.max(0, Math.round((spent * 100) / income)) : 0;
  const healthScore = intel?.healthScore?.totalScore ?? (income > 0 ? Math.min(100, Math.max(0, Math.round((balance * 100) / income))) : null);

  // Aggregate expenses by category for donut chart
  const categoryMap = expenses.reduce((acc, e) => {
    const k = e.category || "Other";
    acc[k] = (acc[k] || 0) + Number(e.amount || 0);
    return acc;
  }, {});
  const chartData = Object.entries(categoryMap).map(([name, value]) => ({ name, value }));

  const overviewBars = [
    { name: "Income", amount: income, color: "#10B981" },
    { name: "Spent", amount: spent, color: "#EF4444" },
    { name: "Balance", amount: Math.max(0, balance), color: "#6366F1" },
  ];

  const handleGrantConsent = () => {
    localStorage.setItem(consentKey, "true");
    setAiConsent(true);
    fetchInsights(false, true);
  };

  return (
    <AppLayout
      title="Financial Dashboard"
      subtitle={`Welcome back, ${localStorage.getItem("name") || "User"}`}
      actions={
        <button
          type="button"
          onClick={() => generatePdfReport(dashboard, expenses, healthScore, { insights, goal, alerts: intel?.alerts || [] })}
          className="px-3.5 py-2 rounded-xl text-xs font-semibold text-white"
          style={{ background: "linear-gradient(135deg, #10B981, #059669)" }}
        >
          Export PDF
        </button>
      }
    >
      <div className="space-y-6">
        {/* 6 Financial Overview Cards */}
        <div className="grid grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-4">
          <StatCard label="Monthly Income" value={fmtINR(income)} sub="Configured income" accent="#10B981" />
          <StatCard label="Current Month Spent" value={fmtINR(spent)} sub={`${budgetUsed}% of income`} accent="#EF4444" />
          <StatCard label="Remaining Balance" value={fmtINR(balance)} sub={dashboard.warning} accent="#6366F1" />
          <StatCard label="Est. Monthly Savings" value={fmtINR(Math.max(0, balance))} sub="Income minus expenses" accent="#14B8A6" />
          <StatCard label="Savings Rate" value={`${savingsRate}%`} sub="Target: 20%+" accent="#8B5CF6" />
          <StatCard
            label="Financial Health"
            value={healthScore != null ? `${healthScore}/100` : "Limited"}
            sub={intel?.healthScore?.rating || "Based on current ratio"}
            accent="#6366F1"
          />
        </div>

        {/* Premium AI Financial Insights Panel */}
        <div className="card-surface p-6 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl flex items-center justify-center text-white" style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}>
                <svg className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                  <path strokeLinecap="round" strokeLinejoin="round" d="M9.813 15.904L9 18.75l-.813-2.846a4.5 4.5 0 00-3.09-3.09L2.25 12l2.846-.813a4.5 4.5 0 003.09-3.09L9 5.25l.813 2.846a4.5 4.5 0 003.09 3.09L15.75 12l-2.846.813a4.5 4.5 0 00-3.09 3.09z" />
                </svg>
              </div>
              <div>
                <div className="flex items-center gap-2 flex-wrap">
                  <h2 className="text-base font-bold">AI Financial Insights</h2>
                  {insights?.aiGenerated && (
                    <span className="text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-indigo-500/15 text-indigo-500">
                      {insights.model || "Gemini AI"}
                    </span>
                  )}
                  {insights && !insights.aiGenerated && insights.source === "RULE_BASED_FALLBACK" && (
                    <span className="text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-amber-500/15 text-amber-500">
                      Rule-Based Fallback
                    </span>
                  )}
                </div>
                <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                  {insights?.generatedAt
                    ? `Updated ${new Date(insights.generatedAt).toLocaleString("en-IN", { dateStyle: "medium", timeStyle: "short" })}${insights.cached ? " • Cached" : ""}`
                    : "Powered by Google Gemini"}
                </p>
              </div>
            </div>

            <div className="flex items-center gap-2">
              <Link
                to="/copilot"
                className="px-3.5 py-2 rounded-xl text-xs font-semibold border transition-colors"
                style={{ borderColor: "var(--border-color)", background: "var(--bg-subtle)" }}
              >
                Ask AI Copilot →
              </Link>
              {aiConsent && (
                <button
                  type="button"
                  onClick={() => fetchInsights(true, true)}
                  disabled={insightsLoading}
                  className="px-3.5 py-2 rounded-xl text-xs font-semibold text-white disabled:opacity-60"
                  style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
                >
                  {insightsLoading ? "Analyzing..." : "Refresh Insights"}
                </button>
              )}
            </div>
          </div>

          {insightsLoading && (
            <div className="space-y-3 animate-pulse">
              <div className="h-16 rounded-xl bg-indigo-500/10" />
              <div className="grid md:grid-cols-2 gap-3">
                <div className="h-20 rounded-xl bg-slate-500/10" />
                <div className="h-20 rounded-xl bg-slate-500/10" />
              </div>
            </div>
          )}

          {!insightsLoading && insightsError && (
            <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-500 text-xs">{insightsError}</div>
          )}

          {!insightsLoading && !insightsError && (!aiConsent || insights?.source === "CONSENT_REQUIRED") && (
            <div className="p-5 rounded-xl border space-y-3" style={{ background: "var(--bg-subtle)", borderColor: "var(--border-color)" }}>
              <p className="text-sm font-bold">AI Privacy &amp; Consent Disclosure</p>
              <p className="text-xs leading-relaxed" style={{ color: "var(--text-secondary)" }}>
                When enabled, an anonymized summary of your financial metrics (monthly income, category totals, budget ratios, and goal progress — never your name, email, or credentials) is sent to Google Gemini AI.
              </p>
              <button
                type="button"
                onClick={handleGrantConsent}
                className="px-4 py-2 rounded-xl text-xs font-semibold text-white"
                style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
              >
                I Agree &amp; Generate AI Insights
              </button>
            </div>
          )}

          {!insightsLoading && !insightsError && aiConsent && insights && insights.source !== "CONSENT_REQUIRED" && (
            <div className="space-y-4">
              {insights.notice && (
                <div className="px-3.5 py-2 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-600 text-xs">
                  {insights.notice}
                </div>
              )}

              <div className="p-4 rounded-xl border text-sm leading-relaxed" style={{ background: "var(--bg-subtle)", borderColor: "var(--border-color)" }}>
                <p className="text-[11px] font-bold uppercase tracking-wider text-indigo-500 mb-1">Executive Summary</p>
                <p>{insights.summary}</p>
              </div>

              <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-4 text-xs">
                {insights.spendingObservations?.length > 0 && (
                  <div className="p-4 rounded-xl border space-y-2" style={{ borderColor: "var(--border-color)" }}>
                    <p className="font-bold uppercase tracking-wider text-indigo-500">Spending Observations</p>
                    <ul className="space-y-1.5" style={{ color: "var(--text-secondary)" }}>
                      {insights.spendingObservations.map((o, i) => <li key={i}>• {o}</li>)}
                    </ul>
                  </div>
                )}
                {insights.savingsRecommendations?.length > 0 && (
                  <div className="p-4 rounded-xl border space-y-2" style={{ borderColor: "var(--border-color)" }}>
                    <p className="font-bold uppercase tracking-wider text-emerald-500">Savings Opportunities</p>
                    <ul className="space-y-1.5" style={{ color: "var(--text-secondary)" }}>
                      {insights.savingsRecommendations.map((r, i) => <li key={i}>✓ {r}</li>)}
                    </ul>
                  </div>
                )}
                {insights.budgetingTips?.length > 0 && (
                  <div className="p-4 rounded-xl border space-y-2" style={{ borderColor: "var(--border-color)" }}>
                    <p className="font-bold uppercase tracking-wider text-purple-500">Budget Recommendations</p>
                    <ul className="space-y-1.5" style={{ color: "var(--text-secondary)" }}>
                      {insights.budgetingTips.map((t, i) => <li key={i}>→ {t}</li>)}
                    </ul>
                  </div>
                )}
              </div>

              {(insights.riskObservations?.length > 0 || insights.actionPlan?.length > 0 || insights.goalAnalysis?.length > 0) && (
                <div>
                  <button
                    type="button"
                    onClick={() => setExpandInsights((v) => !v)}
                    className="text-xs font-semibold text-indigo-500 hover:underline"
                  >
                    {expandInsights ? "Hide Detailed Risk & Action Plan ▲" : "Expand Risk Alerts, Goal Analysis & Action Plan ▼"}
                  </button>
                  {expandInsights && (
                    <div className="grid md:grid-cols-3 gap-4 mt-3 text-xs">
                      {insights.riskObservations?.length > 0 && (
                        <div className="p-4 rounded-xl border space-y-1.5" style={{ borderColor: "var(--border-color)" }}>
                          <p className="font-bold text-amber-500 uppercase">Risk Alerts</p>
                          {insights.riskObservations.map((r, i) => <p key={i} style={{ color: "var(--text-secondary)" }}>• {r}</p>)}
                        </div>
                      )}
                      {insights.goalAnalysis?.length > 0 && (
                        <div className="p-4 rounded-xl border space-y-1.5" style={{ borderColor: "var(--border-color)" }}>
                          <p className="font-bold text-teal-500 uppercase">Goal Progress</p>
                          {insights.goalAnalysis.map((g, i) => <p key={i} style={{ color: "var(--text-secondary)" }}>• {g}</p>)}
                        </div>
                      )}
                      {insights.actionPlan?.length > 0 && (
                        <div className="p-4 rounded-xl border space-y-1.5" style={{ borderColor: "var(--border-color)" }}>
                          <p className="font-bold text-indigo-500 uppercase">Action Plan</p>
                          {insights.actionPlan.map((a, i) => <p key={i} style={{ color: "var(--text-secondary)" }}>{i + 1}. {a}</p>)}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              )}
            </div>
          )}
        </div>

        {/* Charts Row */}
        <div className="grid lg:grid-cols-2 gap-6">
          {/* Donut Chart */}
          <div className="card-surface p-6">
            <h2 className="text-base font-bold mb-4">Expense Breakdown</h2>
            {chartData.length === 0 ? (
              <div className="py-16 text-center text-xs" style={{ color: "var(--text-secondary)" }}>No expenses logged yet.</div>
            ) : (
              <div className="relative">
                <ResponsiveContainer width="100%" height={270}>
                  <PieChart>
                    <Pie data={chartData} cx="50%" cy="50%" innerRadius={65} outerRadius={100} paddingAngle={3} dataKey="value">
                      {chartData.map((_, i) => <Cell key={i} fill={COLORS[i % COLORS.length]} />)}
                    </Pie>
                    <Tooltip formatter={(v) => fmtINR(v)} />
                  </PieChart>
                </ResponsiveContainer>
                <div className="text-center text-xs mt-1" style={{ color: "var(--text-secondary)" }}>
                  Total Tracked: <strong style={{ color: "var(--text-primary)" }}>{fmtINR(chartData.reduce((s, d) => s + d.value, 0))}</strong>
                </div>
              </div>
            )}
          </div>

          {/* Monthly Overview Bar Chart */}
          <div className="card-surface p-6">
            <h2 className="text-base font-bold mb-4">Monthly Financial Overview</h2>
            <ResponsiveContainer width="100%" height={280}>
              <BarChart data={overviewBars} barSize={44}>
                <CartesianGrid strokeDasharray="3 3" stroke="rgba(148,163,184,0.2)" vertical={false} />
                <XAxis dataKey="name" tick={{ fill: "#64748B", fontSize: 12 }} axisLine={false} tickLine={false} />
                <YAxis tick={{ fill: "#64748B", fontSize: 11 }} axisLine={false} tickLine={false} />
                <Tooltip formatter={(v) => fmtINR(v)} />
                <Bar dataKey="amount" radius={[8, 8, 0, 0]}>
                  {overviewBars.map((d, i) => <Cell key={i} fill={d.color} />)}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Budget Utilization + Recent Transactions */}
        <div className="grid lg:grid-cols-2 gap-6">
          <div className="card-surface p-6 space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold">50-30-20 Budget Utilization</h2>
              <Link to="/budget" className="text-xs font-semibold text-indigo-500 hover:underline">Open Planner →</Link>
            </div>
            <div className="w-full h-3 rounded-full overflow-hidden" style={{ background: "var(--bg-subtle)" }}>
              <div
                className="h-full rounded-full transition-all duration-500"
                style={{
                  width: `${Math.min(100, budgetUsed)}%`,
                  background: budgetUsed > 80 ? "#EF4444" : budgetUsed > 50 ? "#F59E0B" : "#10B981",
                }}
              />
            </div>
            {budgetPlan && (
              <div className="grid grid-cols-3 gap-3 text-xs pt-2">
                <div className="p-3 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                  <p style={{ color: "var(--text-secondary)" }}>Needs (50%)</p>
                  <p className="font-bold mt-1">{fmtINR(budgetPlan.needsBudget)}</p>
                </div>
                <div className="p-3 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                  <p style={{ color: "var(--text-secondary)" }}>Wants (30%)</p>
                  <p className="font-bold mt-1">{fmtINR(budgetPlan.wantsBudget)}</p>
                </div>
                <div className="p-3 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                  <p style={{ color: "var(--text-secondary)" }}>Savings (20%)</p>
                  <p className="font-bold text-emerald-500 mt-1">{fmtINR(budgetPlan.savingsTarget)}</p>
                </div>
              </div>
            )}
          </div>

          <div className="card-surface p-6 space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold">Recent Transactions</h2>
              <Link to="/expenses" className="text-xs font-semibold text-indigo-500 hover:underline">View all →</Link>
            </div>
            {expenses.length === 0 ? (
              <p className="text-xs py-8 text-center" style={{ color: "var(--text-secondary)" }}>No transactions recorded yet.</p>
            ) : (
              <div className="space-y-2.5">
                {expenses.slice(0, 5).map((e, i) => (
                  <div key={i} className="flex items-center justify-between p-3 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                    <div className="min-w-0">
                      <p className="text-sm font-semibold capitalize truncate">{e.category}</p>
                      <p className="text-xs truncate" style={{ color: "var(--text-secondary)" }}>{e.description || e.date}</p>
                    </div>
                    <span className="text-sm font-bold text-rose-500 flex-shrink-0">-{fmtINR(e.amount)}</span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </AppLayout>
  );
}
