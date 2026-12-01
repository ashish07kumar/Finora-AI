import { useEffect, useState } from "react";
import AppLayout from "../components/AppLayout";
import api from "../services/api";
import { exportExpensesCsv, generatePdfReport } from "../services/pdfService";

const fmtINR = (v) => `₹${Math.round(Number(v || 0)).toLocaleString("en-IN")}`;

export default function Reports() {
  const [dashboard, setDashboard] = useState(null);
  const [expenses, setExpenses] = useState([]);
  const [goal, setGoal] = useState(null);
  const [intel, setIntel] = useState(null);
  const [insights, setInsights] = useState(null);
  const [selectedMonth, setSelectedMonth] = useState(() => new Date().toISOString().slice(0, 7));

  const email = localStorage.getItem("email") || "";
  const consent = localStorage.getItem(`ai_consent_${email}`) === "true";

  useEffect(() => {
    const headers = { Authorization: `Bearer ${localStorage.getItem("token")}` };
    Promise.all([
      api.get("/api/dashboard", { headers }).catch(() => ({ data: null })),
      api.get("/api/expense/all", { headers }).catch(() => ({ data: [] })),
      api.get("/api/goal", { headers }).catch(() => ({ data: null })),
      api.get("/api/intelligence/overview", { headers }).catch(() => ({ data: null })),
      api.get(`/api/dashboard/insights?refresh=false&consent=${consent}`, { headers }).catch(() => ({ data: null })),
    ]).then(([d, e, g, i, ins]) => {
      setDashboard(d.data);
      setExpenses(e.data || []);
      setGoal(g.data);
      setIntel(i.data);
      setInsights(ins.data);
    });
  }, []);

  const filteredExpenses = expenses.filter((e) => !selectedMonth || (e.date && e.date.startsWith(selectedMonth)));
  const monthTotal = filteredExpenses.reduce((sum, e) => sum + Number(e.amount || 0), 0);
  const monthLabel = selectedMonth
    ? new Date(`${selectedMonth}-01`).toLocaleDateString("en-IN", { month: "long", year: "numeric" })
    : "All Time";

  return (
    <AppLayout
      title="Financial Reports"
      subtitle="Monthly statement preview, PDF export, and CSV download"
      actions={
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => exportExpensesCsv(filteredExpenses, `FinoraAI_${selectedMonth || "all"}.csv`)}
            className="px-3.5 py-2 rounded-xl text-xs font-semibold border"
            style={{ background: "var(--bg-card)", borderColor: "var(--border-color)" }}
          >
            Export CSV
          </button>
          <button
            type="button"
            onClick={() =>
              generatePdfReport(
                { ...(dashboard || {}), totalSpent: monthTotal, remainingBalance: (dashboard?.monthlyIncome || 0) - monthTotal },
                filteredExpenses,
                intel?.healthScore?.totalScore,
                { monthLabel, insights, goal, alerts: intel?.alerts || [] }
              )
            }
            className="px-4 py-2 rounded-xl text-xs font-semibold text-white"
            style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
          >
            Download PDF
          </button>
        </div>
      }
    >
      <div className="space-y-6">
        <div className="card-surface p-5 flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-bold">Report Month</h2>
            <p className="text-xs" style={{ color: "var(--text-secondary)" }}>Filter transactions and PDF export by month</p>
          </div>
          <input
            type="month"
            value={selectedMonth}
            onChange={(e) => setSelectedMonth(e.target.value)}
            className="px-3.5 py-2 rounded-xl border text-sm"
            style={{ background: "var(--bg-app)", borderColor: "var(--border-color)", color: "var(--text-primary)" }}
          />
        </div>

        {/* Report Preview */}
        <div className="card-surface p-6 space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b pb-4" style={{ borderColor: "var(--border-color)" }}>
            <div>
              <p className="text-xs font-bold uppercase tracking-wider text-indigo-500">Monthly Statement Preview</p>
              <h3 className="text-xl font-extrabold mt-0.5">{monthLabel}</h3>
            </div>
            {insights && (
              <span className={`text-xs font-semibold px-3 py-1 rounded-full ${
                insights.aiGenerated ? "bg-indigo-500/10 text-indigo-500" : "bg-amber-500/10 text-amber-500"
              }`}>
                {insights.aiGenerated ? `Summary by ${insights.model || "Gemini AI"}` : "Rule-Based Fallback Summary"}
              </span>
            )}
          </div>

          <div className="grid sm:grid-cols-3 gap-4">
            <div className="p-4 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
              <p className="text-xs" style={{ color: "var(--text-secondary)" }}>Monthly Income</p>
              <p className="text-xl font-bold text-emerald-500 mt-1">{fmtINR(dashboard?.monthlyIncome)}</p>
            </div>
            <div className="p-4 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
              <p className="text-xs" style={{ color: "var(--text-secondary)" }}>Month Expenses</p>
              <p className="text-xl font-bold text-rose-500 mt-1">{fmtINR(monthTotal)}</p>
            </div>
            <div className="p-4 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
              <p className="text-xs" style={{ color: "var(--text-secondary)" }}>Transactions Included</p>
              <p className="text-xl font-bold mt-1">{filteredExpenses.length}</p>
            </div>
          </div>

          {insights?.summary && (
            <div className="p-4 rounded-xl border text-sm leading-relaxed" style={{ borderColor: "var(--border-color)", background: "var(--bg-subtle)" }}>
              <p className="text-xs font-bold uppercase tracking-wider mb-1 text-indigo-500">Executive Summary</p>
              <p>{insights.summary}</p>
            </div>
          )}

          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b text-left text-xs uppercase" style={{ borderColor: "var(--border-color)", color: "var(--text-secondary)" }}>
                  <th className="py-2.5 px-3">Category</th>
                  <th className="py-2.5 px-3">Amount</th>
                  <th className="py-2.5 px-3">Description</th>
                  <th className="py-2.5 px-3">Date</th>
                </tr>
              </thead>
              <tbody>
                {filteredExpenses.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="py-8 text-center text-xs" style={{ color: "var(--text-secondary)" }}>
                      No transactions found for {monthLabel}.
                    </td>
                  </tr>
                ) : (
                  filteredExpenses.map((e, i) => (
                    <tr key={i} className="border-b" style={{ borderColor: "var(--border-color)" }}>
                      <td className="py-2.5 px-3 font-medium capitalize">{e.category}</td>
                      <td className="py-2.5 px-3 font-semibold text-rose-500">{fmtINR(e.amount)}</td>
                      <td className="py-2.5 px-3" style={{ color: "var(--text-secondary)" }}>{e.description || "-"}</td>
                      <td className="py-2.5 px-3" style={{ color: "var(--text-secondary)" }}>{e.date || "-"}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </AppLayout>
  );
}
