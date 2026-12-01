import { useEffect, useState } from "react";
import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, Cell } from "recharts";
import AppLayout from "../components/AppLayout";
import api from "../services/api";

const fmtINR = (v) => `₹${Math.round(Number(v || 0)).toLocaleString("en-IN")}`;

export default function BudgetPlanner() {
  const [plan, setPlan] = useState(null);
  const [dashboard, setDashboard] = useState(null);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState("");

  // What-If Simulator state (deterministic)
  const [simIncome, setSimIncome] = useState(50000);
  const [simExpenses, setSimExpenses] = useState(30000);
  const [reductionPct, setReductionPct] = useState(10);
  const [goalAmount, setGoalAmount] = useState(100000);

  const headers = () => ({ Authorization: `Bearer ${localStorage.getItem("token")}` });

  const load = () => {
    Promise.all([
      api.get("/api/budget/plan", { headers: headers() }),
      api.get("/api/dashboard", { headers: headers() }),
    ]).then(([p, d]) => {
      setPlan(p.data);
      setDashboard(d.data);
      if (d.data?.monthlyIncome > 0) setSimIncome(Math.round(d.data.monthlyIncome));
      if (d.data?.totalSpent >= 0) setSimExpenses(Math.round(d.data.totalSpent));
    }).catch(() => {});
  };

  useEffect(() => { load(); }, []);

  const handleSavePlan = () => {
    setSaving(true);
    setMessage("");
    api.post("/api/budget/generate", {}, { headers: headers() })
      .then((r) => {
        setPlan(r.data);
        setMessage("50-30-20 budget plan updated for your current monthly income.");
      })
      .catch(() => setMessage("Failed to update budget plan."))
      .finally(() => setSaving(false));
  };

  const adjustedExpenses = Math.max(0, Math.round(simExpenses * (1 - reductionPct / 100)));
  const simBalance = simIncome - adjustedExpenses;
  const simSavingsRate = simIncome > 0 ? Math.round((simBalance / simIncome) * 100) : 0;
  const monthsToGoal = simBalance > 0 ? Math.ceil(goalAmount / simBalance) : null;

  const chartData = plan
    ? [
        { name: "Needs (50%)", amount: plan.needsBudget, color: "#6366F1" },
        { name: "Wants (30%)", amount: plan.wantsBudget, color: "#F59E0B" },
        { name: "Savings (20%)", amount: plan.savingsTarget, color: "#10B981" },
        { name: "Current Spent", amount: dashboard?.totalSpent || 0, color: "#EF4444" },
      ]
    : [];

  return (
    <AppLayout
      title="Budget Planner & What-If Simulator"
      subtitle="50-30-20 strategy and deterministic scenario modeling"
      actions={
        <button
          type="button"
          onClick={handleSavePlan}
          disabled={saving}
          className="px-4 py-2 rounded-xl text-xs font-semibold text-white disabled:opacity-60"
          style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
        >
          {saving ? "Saving..." : "Recalculate & Save 50-30-20"}
        </button>
      }
    >
      <div className="space-y-6">
        {message && (
          <div className="p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-emerald-600 text-sm font-medium">
            {message}
          </div>
        )}

        {/* 50-30-20 Cards */}
        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {[
            { label: "Monthly Income", value: fmtINR(plan?.monthlyIncome), desc: "Baseline income", color: "#6366F1" },
            { label: "Needs (50%)", value: fmtINR(plan?.needsBudget), desc: "Essentials & housing", color: "#3B82F6" },
            { label: "Wants (30%)", value: fmtINR(plan?.wantsBudget), desc: "Discretionary spending", color: "#F59E0B" },
            { label: "Savings Target (20%)", value: fmtINR(plan?.savingsTarget), desc: "Recommended monthly savings", color: "#10B981" },
          ].map((c) => (
            <div key={c.label} className="card-surface p-5 card-hover">
              <p className="text-xs font-semibold uppercase tracking-wider" style={{ color: "var(--text-secondary)" }}>{c.label}</p>
              <p className="text-2xl font-extrabold mt-2" style={{ color: c.color }}>{c.value}</p>
              <p className="text-xs mt-1" style={{ color: "var(--text-secondary)" }}>{c.desc}</p>
            </div>
          ))}
        </div>

        {/* Chart + What-If Simulator */}
        <div className="grid lg:grid-cols-2 gap-6">
          <div className="card-surface p-6">
            <h2 className="text-base font-bold mb-4">Planned Allocation vs Current Spending</h2>
            <ResponsiveContainer width="100%" height={280}>
              <BarChart data={chartData} barSize={42}>
                <CartesianGrid strokeDasharray="3 3" stroke="rgba(148,163,184,0.2)" vertical={false} />
                <XAxis dataKey="name" tick={{ fontSize: 11, fill: "#64748B" }} axisLine={false} tickLine={false} />
                <YAxis tick={{ fontSize: 11, fill: "#64748B" }} axisLine={false} tickLine={false} />
                <Tooltip formatter={(v) => fmtINR(v)} />
                <Bar dataKey="amount" radius={[8, 8, 0, 0]}>
                  {chartData.map((d, i) => <Cell key={i} fill={d.color} />)}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>

          {/* Interactive What-If Simulator */}
          <div className="card-surface p-6 space-y-5">
            <div>
              <h2 className="text-base font-bold">What-If Financial Simulator</h2>
              <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                Adjust sliders to simulate changes without modifying your actual records.
              </p>
            </div>

            <div className="space-y-4 text-xs">
              <div>
                <div className="flex justify-between mb-1 font-semibold">
                  <span>Simulated Monthly Income</span><span>{fmtINR(simIncome)}</span>
                </div>
                <input type="range" min={10000} max={300000} step={2500} value={simIncome} onChange={(e) => setSimIncome(Number(e.target.value))} className="w-full accent-indigo-600" />
              </div>

              <div>
                <div className="flex justify-between mb-1 font-semibold">
                  <span>Baseline Monthly Expenses</span><span>{fmtINR(simExpenses)}</span>
                </div>
                <input type="range" min={0} max={250000} step={1000} value={simExpenses} onChange={(e) => setSimExpenses(Number(e.target.value))} className="w-full accent-rose-500" />
              </div>

              <div>
                <div className="flex justify-between mb-1 font-semibold">
                  <span>Expense Reduction (%)</span><span>{reductionPct}%</span>
                </div>
                <input type="range" min={0} max={50} step={5} value={reductionPct} onChange={(e) => setReductionPct(Number(e.target.value))} className="w-full accent-emerald-500" />
              </div>

              <div>
                <div className="flex justify-between mb-1 font-semibold">
                  <span>Savings Goal Target</span><span>{fmtINR(goalAmount)}</span>
                </div>
                <input type="range" min={10000} max={1000000} step={10000} value={goalAmount} onChange={(e) => setGoalAmount(Number(e.target.value))} className="w-full accent-purple-500" />
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3 pt-2">
              <div className="p-3.5 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>Estimated Expenses</p>
                <p className="text-lg font-bold text-rose-500">{fmtINR(adjustedExpenses)}</p>
              </div>
              <div className="p-3.5 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>Projected Surplus</p>
                <p className={`text-lg font-bold ${simBalance >= 0 ? "text-emerald-500" : "text-rose-500"}`}>{fmtINR(simBalance)}</p>
              </div>
              <div className="p-3.5 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>Simulated Savings Rate</p>
                <p className="text-lg font-bold text-indigo-500">{simSavingsRate}%</p>
              </div>
              <div className="p-3.5 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>Est. Goal Completion</p>
                <p className="text-lg font-bold">{monthsToGoal ? `${monthsToGoal} mo` : "N/A"}</p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </AppLayout>
  );
}
