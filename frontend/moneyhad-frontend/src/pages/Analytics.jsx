import { useEffect, useState } from "react";
import api from "../services/api";
import AppLayout from "../components/AppLayout";
import {
  PieChart, Pie, Cell, Tooltip, Legend, ResponsiveContainer,
  BarChart, Bar, XAxis, YAxis, CartesianGrid, AreaChart, Area
} from "recharts";

const COLORS = ["#6366F1", "#3B82F6", "#10B981", "#F59E0B", "#EF4444", "#EC4899"];
const fmtINR = (v) => `₹${Math.round(Number(v || 0)).toLocaleString("en-IN")}`;

export default function Analytics() {
  const [categoryData, setCategoryData] = useState([]);
  const [monthlyData, setMonthlyData] = useState([]);
  const [intel, setIntel] = useState(null);

  useEffect(() => {
    const headers = { Authorization: `Bearer ${localStorage.getItem("token")}` };
    api.get("/api/expense/analytics", { headers }).then((r) => setCategoryData(r.data || []));
    api.get("/api/expense/monthly-report", { headers }).then((r) => setMonthlyData(r.data || []));
    api.get("/api/intelligence/overview", { headers }).then((r) => setIntel(r.data)).catch(() => { });
  }, []);

  const totalSpent = categoryData.reduce((sum, d) => sum + (d.totalAmount || 0), 0);

  return (
    <AppLayout title="Analytics" subtitle="Category trends, statistical anomalies, and spending forecasts">
      <div className="space-y-6">
        {/* Summary Row */}
        <div className="grid sm:grid-cols-3 gap-4">
          <div className="card-surface p-5">
            <p className="text-xs font-semibold uppercase" style={{ color: "var(--text-secondary)" }}>Categories Tracked</p>
            <p className="text-2xl font-extrabold text-indigo-500 mt-1">{categoryData.length}</p>
          </div>
          <div className="card-surface p-5">
            <p className="text-xs font-semibold uppercase" style={{ color: "var(--text-secondary)" }}>Total Tracked Spending</p>
            <p className="text-2xl font-extrabold text-rose-500 mt-1">{fmtINR(totalSpent)}</p>
          </div>
          <div className="card-surface p-5">
            <p className="text-xs font-semibold uppercase" style={{ color: "var(--text-secondary)" }}>Daily Average (Current Month)</p>
            <p className="text-2xl font-extrabold text-teal-500 mt-1">{fmtINR(intel?.forecast?.dailyAverageSpending)}</p>
          </div>
        </div>

        {/* Charts */}
        <div className="grid lg:grid-cols-2 gap-6">
          <div className="card-surface p-6">
            <h2 className="text-base font-bold mb-4">Spending by Category</h2>
            {categoryData.length === 0 ? (
              <p className="text-xs py-16 text-center" style={{ color: "var(--text-secondary)" }}>No expense data yet.</p>
            ) : (
              <ResponsiveContainer width="100%" height={300}>
                <PieChart>
                  <Pie data={categoryData} dataKey="totalAmount" nameKey="category" outerRadius={105} innerRadius={50} paddingAngle={3}>
                    {categoryData.map((_, i) => <Cell key={i} fill={COLORS[i % COLORS.length]} />)}
                  </Pie>
                  <Tooltip formatter={(v) => fmtINR(v)} />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            )}
          </div>

          <div className="card-surface p-6">
            <h2 className="text-base font-bold mb-4">Monthly Spending Trend</h2>
            {monthlyData.length === 0 ? (
              <p className="text-xs py-16 text-center" style={{ color: "var(--text-secondary)" }}>No monthly data yet.</p>
            ) : (
              <ResponsiveContainer width="100%" height={300}>
                <BarChart data={monthlyData} barSize={36}>
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(148,163,184,0.2)" vertical={false} />
                  <XAxis dataKey="month" tick={{ fill: "#64748B", fontSize: 12 }} axisLine={false} tickLine={false} />
                  <YAxis tick={{ fill: "#64748B", fontSize: 11 }} axisLine={false} tickLine={false} />
                  <Tooltip formatter={(v) => fmtINR(v)} />
                  <Bar dataKey="totalSpent" fill="#6366F1" radius={[8, 8, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

        {/* Forecast & Statistical Anomalies */}
        <div className="grid lg:grid-cols-2 gap-6">
          <div className="card-surface p-6 space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold">Month-End Statistical Forecast</h2>
              <span className="text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-indigo-500/10 text-indigo-500">Estimate</span>
            </div>
            {intel?.forecast?.sufficientData ? (
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="p-3.5 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                  <p style={{ color: "var(--text-secondary)" }}>Est. Month-End Spend</p>
                  <p className="text-lg font-bold text-rose-500 mt-1">{fmtINR(intel.forecast.estimatedMonthEndSpending)}</p>
                </div>
                <div className="p-3.5 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                  <p style={{ color: "var(--text-secondary)" }}>Est. Month-End Balance</p>
                  <p className="text-lg font-bold text-emerald-500 mt-1">{fmtINR(intel.forecast.estimatedMonthEndBalance)}</p>
                </div>
                <p className="col-span-2 text-[11px]" style={{ color: "var(--text-secondary)" }}>{intel.forecast.methodology}</p>
              </div>
            ) : (
              <p className="text-xs py-6" style={{ color: "var(--text-secondary)" }}>
                {intel?.forecast?.methodology || "Insufficient data for statistical forecasting."}
              </p>
            )}
          </div>

          <div className="card-surface p-6 space-y-3">
            <h2 className="text-base font-bold">Unusual Expense Detection</h2>
            {!intel?.anomalies?.length ? (
              <p className="text-xs py-6" style={{ color: "var(--text-secondary)" }}>
                No statistical outliers detected (requires at least 4 transactions per category to establish a baseline).
              </p>
            ) : (
              <div className="space-y-2.5">
                {intel.anomalies.map((a, idx) => (
                  <div key={idx} className="p-3.5 rounded-xl border text-xs" style={{ background: "var(--bg-subtle)", borderColor: "var(--border-color)" }}>
                    <div className="flex justify-between font-bold mb-1">
                      <span className="capitalize">{a.category}</span>
                      <span className="text-amber-500">{fmtINR(a.amount)}</span>
                    </div>
                    <p style={{ color: "var(--text-secondary)" }}>{a.reason}</p>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        {monthlyData.length > 1 && (
          <div className="card-surface p-6">
            <h2 className="text-base font-bold mb-4">Cumulative Monthly Trajectory</h2>
            <ResponsiveContainer width="100%" height={200}>
              <AreaChart data={monthlyData}>
                <CartesianGrid strokeDasharray="3 3" stroke="rgba(148,163,184,0.2)" vertical={false} />
                <XAxis dataKey="month" tick={{ fill: "#64748B", fontSize: 12 }} axisLine={false} tickLine={false} />
                <YAxis tick={{ fill: "#64748B", fontSize: 11 }} axisLine={false} tickLine={false} />
                <Tooltip formatter={(v) => fmtINR(v)} />
                <Area type="monotone" dataKey="totalSpent" stroke="#6366F1" fill="rgba(99,102,241,0.18)" strokeWidth={2.5} />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        )}
      </div>
    </AppLayout>
  );
}
