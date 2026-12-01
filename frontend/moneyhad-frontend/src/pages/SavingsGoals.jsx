import { useEffect, useState } from "react";
import AppLayout from "../components/AppLayout";
import api from "../services/api";

const fmtINR = (v) => `₹${Math.round(Number(v || 0)).toLocaleString("en-IN")}`;

export default function SavingsGoals() {
  const [goal, setGoal] = useState(null);
  const [forecast, setForecast] = useState(null);
  const [goalName, setGoalName] = useState("");
  const [targetAmount, setTargetAmount] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [msg, setMsg] = useState("");

  const headers = () => ({ Authorization: `Bearer ${localStorage.getItem("token")}` });

  const load = () => {
    setLoading(true);
    Promise.all([
      api.get("/api/goal", { headers: headers() }).catch(() => ({ data: null })),
      api.get("/api/intelligence/overview", { headers: headers() }).catch(() => ({ data: null })),
    ]).then(([g, intel]) => {
      setGoal(g.data || null);
      if (g.data) {
        setGoalName(g.data.goalName || "");
        setTargetAmount(g.data.targetAmount || "");
      }
      setForecast(intel.data?.forecast || null);
    }).finally(() => setLoading(false));
  };

  useEffect(() => { load(); }, []);

  const handleSave = (e) => {
    e.preventDefault();
    if (!goalName.trim() || Number(targetAmount) <= 0) return;
    setSaving(true);
    setMsg("");
    api.post("/api/goal/save", { goalName: goalName.trim(), targetAmount: Number(targetAmount) }, { headers: headers() })
      .then((r) => { setMsg(r.data); load(); })
      .catch(() => setMsg("Failed to save goal"))
      .finally(() => setSaving(false));
  };

  const handleDelete = () => {
    api.delete("/api/goal", { headers: headers() })
      .then((r) => { setMsg(r.data); setGoal(null); setGoalName(""); setTargetAmount(""); })
      .catch(() => setMsg("Failed to delete goal"));
  };

  const pct = goal?.progress ? Math.min(100, Number(goal.progress)) : 0;
  const remaining = goal ? Math.max(0, (goal.targetAmount || 0) - (goal.currentSavings || 0)) : 0;

  return (
    <AppLayout title="Savings Goals" subtitle="Track your milestone and projected completion">
      <div className="grid lg:grid-cols-12 gap-6">
        <div className="lg:col-span-5 card-surface p-6">
          <h2 className="text-base font-bold mb-4">{goal ? "Update Savings Goal" : "Create Savings Goal"}</h2>
          <form onSubmit={handleSave} className="space-y-4">
            <div>
              <label className="text-xs font-semibold uppercase tracking-wider block mb-1.5" style={{ color: "var(--text-secondary)" }}>Goal Name</label>
              <input
                type="text"
                value={goalName}
                onChange={(e) => setGoalName(e.target.value)}
                placeholder="e.g. Emergency Fund"
                required
                className="w-full px-4 py-2.5 rounded-xl border text-sm"
                style={{ background: "var(--bg-app)", borderColor: "var(--border-color)", color: "var(--text-primary)" }}
              />
            </div>
            <div>
              <label className="text-xs font-semibold uppercase tracking-wider block mb-1.5" style={{ color: "var(--text-secondary)" }}>Target Amount (₹)</label>
              <input
                type="number"
                min={1}
                value={targetAmount}
                onChange={(e) => setTargetAmount(e.target.value)}
                placeholder="100000"
                required
                className="w-full px-4 py-2.5 rounded-xl border text-sm"
                style={{ background: "var(--bg-app)", borderColor: "var(--border-color)", color: "var(--text-primary)" }}
              />
            </div>
            <div className="flex gap-3">
              <button
                type="submit"
                disabled={saving}
                className="flex-1 py-2.5 px-4 rounded-xl text-sm font-semibold text-white"
                style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
              >
                {saving ? "Saving..." : goal ? "Update Goal" : "Create Goal"}
              </button>
              {goal && (
                <button
                  type="button"
                  onClick={handleDelete}
                  className="py-2.5 px-4 rounded-xl text-sm font-semibold bg-rose-500/10 text-rose-500 hover:bg-rose-500/20"
                >
                  Delete
                </button>
              )}
            </div>
            {msg && <p className="text-xs font-medium text-indigo-500">{msg}</p>}
          </form>
        </div>

        <div className="lg:col-span-7 card-surface p-6">
          <h2 className="text-base font-bold mb-4">Goal Progress Overview</h2>
          {loading ? (
            <div className="flex justify-center py-12"><div className="spinner" /></div>
          ) : !goal ? (
            <div className="text-center py-12" style={{ color: "var(--text-secondary)" }}>
              <p className="text-sm font-medium">No savings goal configured yet.</p>
              <p className="text-xs mt-1">Create a goal on the left to start tracking progress.</p>
            </div>
          ) : (
            <div className="space-y-5">
              <div className="flex items-center justify-between">
                <div>
                  <p className="text-xl font-extrabold">{goal.goalName}</p>
                  <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                    Estimated monthly surplus vs target
                  </p>
                </div>
                <span className="text-2xl font-extrabold text-indigo-500">{pct.toFixed(1)}%</span>
              </div>

              <div className="w-full h-3 rounded-full overflow-hidden" style={{ background: "var(--bg-subtle)" }}>
                <div className="h-full rounded-full transition-all duration-500" style={{ width: `${pct}%`, background: "linear-gradient(90deg, #6366F1, #14B8A6)" }} />
              </div>

              <div className="grid sm:grid-cols-3 gap-4">
                <div className="p-4 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                  <p className="text-xs" style={{ color: "var(--text-secondary)" }}>Target Amount</p>
                  <p className="text-lg font-bold mt-1">{fmtINR(goal.targetAmount)}</p>
                </div>
                <div className="p-4 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                  <p className="text-xs" style={{ color: "var(--text-secondary)" }}>Estimated Monthly Surplus</p>
                  <p className="text-lg font-bold text-emerald-500 mt-1">{fmtINR(goal.currentSavings)}</p>
                </div>
                <div className="p-4 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                  <p className="text-xs" style={{ color: "var(--text-secondary)" }}>Remaining Target</p>
                  <p className="text-lg font-bold text-indigo-500 mt-1">{fmtINR(remaining)}</p>
                </div>
              </div>

              {forecast?.goalCompletionEstimate && (
                <div className="p-4 rounded-xl border text-xs" style={{ borderColor: "var(--border-color)", background: "var(--bg-subtle)" }}>
                  <p className="font-semibold mb-1">Statistical Completion Estimate</p>
                  <p style={{ color: "var(--text-secondary)" }}>{forecast.goalCompletionEstimate}</p>
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </AppLayout>
  );
}
