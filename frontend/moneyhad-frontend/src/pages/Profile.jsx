import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import AppLayout from "../components/AppLayout";
import api from "../services/api";
import { toast } from "react-toastify";

const inr = (v) => {
  const n = Number(v);
  if (v === null || v === undefined || v === "") return "—";
  if (isNaN(n)) return String(v);
  return `₹${Math.round(n).toLocaleString("en-IN")}`;
};

export default function Profile() {
  const navigate = useNavigate();
  const [profile, setProfile] = useState(null);
  const [editOpen, setEditOpen] = useState(false);
  const [form, setForm] = useState({ name: "", monthlyIncome: "", financialGoal: "", riskAppetite: "" });
  const [saving, setSaving] = useState(false);

  const headers = () => ({ Authorization: `Bearer ${localStorage.getItem("token")}` });

  const loadProfile = () => {
    api.get("/api/user/profile", { headers: headers() })
      .then((r) => {
        setProfile(r.data);
        if (r.data?.name) localStorage.setItem("name", r.data.name);
        setForm({
          name: r.data?.name || "",
          monthlyIncome: r.data?.monthlyIncome ?? "",
          financialGoal: r.data?.financialGoal || "",
          riskAppetite: r.data?.riskAppetite || "",
        });
      })
      .catch(() => { });
  };

  useEffect(() => { loadProfile(); }, []);

  const handleSave = (e) => {
    e.preventDefault();
    if (!form.name.trim() || Number(form.monthlyIncome) < 0) {
      toast.error("Please enter a valid name and non-negative income.");
      return;
    }
    setSaving(true);
    api.put(
      "/api/user/profile",
      {
        name: form.name.trim(),
        monthlyIncome: Number(form.monthlyIncome || 0),
        financialGoal: form.financialGoal.trim(),
        riskAppetite: form.riskAppetite.trim(),
      },
      { headers: headers() }
    )
      .then((r) => {
        setProfile(r.data);
        if (r.data?.name) localStorage.setItem("name", r.data.name);
        toast.success("Profile updated successfully");
        setEditOpen(false);
      })
      .catch(() => toast.error("Failed to update profile"))
      .finally(() => setSaving(false));
  };

  const initials = (profile?.name || "U").trim().split(/\s+/).map((w) => w[0]).join("").toUpperCase().slice(0, 2);

  return (
    <AppLayout
      title="My Profile"
      subtitle="Personal information, preferences, and session security"
      actions={
        profile && (
          <button
            type="button"
            onClick={() => setEditOpen(true)}
            className="px-4 py-2 rounded-xl text-xs font-semibold text-white"
            style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
          >
            Edit Profile
          </button>
        )
      }
    >
      {!profile ? (
        <div className="flex justify-center py-20"><div className="spinner" /></div>
      ) : (
        <div className="space-y-6">
          {/* Hero Card */}
          <div className="card-surface overflow-hidden">
            <div className="h-28" style={{ background: "linear-gradient(135deg, #4F46E5 0%, #7C3AED 50%, #EC4899 100%)" }} />
            <div className="px-6 pb-6">
              <div className="flex flex-wrap items-end gap-4 -mt-10">
                <div
                  className="w-20 h-20 rounded-2xl flex items-center justify-center text-2xl font-extrabold text-white shadow-lg flex-shrink-0"
                  style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)", border: "4px solid var(--bg-card)" }}
                >
                  {initials}
                </div>
                <div className="pb-1 min-w-0 flex-1">
                  <h2 className="text-xl font-extrabold capitalize truncate">{profile.name || "—"}</h2>
                  <p className="text-xs break-all" style={{ color: "var(--text-secondary)" }}>{profile.email}</p>
                </div>
                <span className="px-3 py-1 rounded-full text-xs font-semibold bg-emerald-500/15 text-emerald-500">
                  Verified Account
                </span>
              </div>
            </div>
          </div>

          {/* Two-column detail grid */}
          <div className="grid lg:grid-cols-12 gap-6">
            <div className="lg:col-span-7 card-surface p-6 space-y-4">
              <h3 className="text-base font-bold">Personal &amp; Financial Details</h3>
              <div className="grid sm:grid-cols-2 gap-4">
                {[
                  { label: "Full Name", value: profile.name || "—" },
                  { label: "Email Address", value: profile.email || "—" },
                  { label: "Monthly Income", value: inr(profile.monthlyIncome) },
                  { label: "Financial Goal", value: inr(profile.financialGoal) },
                  { label: "Risk Preference", value: inr(profile.riskAppetite) },
                ].map((f) => (
                  <div key={f.label} className="p-4 rounded-xl" style={{ background: "var(--bg-subtle)" }}>
                    <p className="text-[11px] font-bold uppercase tracking-wider" style={{ color: "var(--text-secondary)" }}>{f.label}</p>
                    <p className="text-sm font-semibold mt-1 break-all">{f.value}</p>
                  </div>
                ))}
              </div>
            </div>

            <div className="lg:col-span-5 card-surface p-6 flex flex-col justify-between space-y-4">
              <div className="space-y-3">
                <h3 className="text-base font-bold">Account &amp; Security</h3>
                <div className="flex justify-between py-2 border-b text-xs" style={{ borderColor: "var(--border-color)" }}>
                  <span style={{ color: "var(--text-secondary)" }}>Email Verification</span>
                  <span className="font-semibold text-emerald-500">Verified via OTP</span>
                </div>
                <div className="flex justify-between py-2 border-b text-xs" style={{ borderColor: "var(--border-color)" }}>
                  <span style={{ color: "var(--text-secondary)" }}>Authentication</span>
                  <span className="font-semibold text-indigo-500">JWT Bearer Token</span>
                </div>
                <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                  Signing out clears your active browser session while keeping all financial records safe.
                </p>
              </div>
              <button
                type="button"
                onClick={() => { localStorage.clear(); navigate("/"); }}
                className="w-full py-2.5 rounded-xl text-xs font-semibold bg-rose-500/15 text-rose-500 hover:bg-rose-500/25"
              >
                Sign Out
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Edit Profile Modal */}
      {editOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/60 backdrop-blur-sm">
          <form onSubmit={handleSave} className="w-full max-w-md card-surface p-6 space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold">Edit Profile</h2>
              <button type="button" onClick={() => setEditOpen(false)} style={{ color: "var(--text-secondary)" }}>✕</button>
            </div>
            <div>
              <label className="text-xs font-semibold uppercase block mb-1" style={{ color: "var(--text-secondary)" }}>Full Name</label>
              <input
                type="text"
                required
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                className="w-full px-3.5 py-2.5 rounded-xl border text-sm"
                style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
              />
            </div>
            <div>
              <label className="text-xs font-semibold uppercase block mb-1" style={{ color: "var(--text-secondary)" }}>Monthly Income (₹)</label>
              <input
                type="number"
                min={0}
                required
                value={form.monthlyIncome}
                onChange={(e) => setForm({ ...form, monthlyIncome: e.target.value })}
                className="w-full px-3.5 py-2.5 rounded-xl border text-sm"
                style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
              />
            </div>
            <div>
              <label className="text-xs font-semibold uppercase block mb-1" style={{ color: "var(--text-secondary)" }}>Financial Goal</label>
              <input
                type="text"
                value={form.financialGoal}
                onChange={(e) => setForm({ ...form, financialGoal: e.target.value })}
                className="w-full px-3.5 py-2.5 rounded-xl border text-sm"
                style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
              />
            </div>
            <div>
              <label className="text-xs font-semibold uppercase block mb-1" style={{ color: "var(--text-secondary)" }}>Risk Preference</label>
              <input
                type="text"
                value={form.riskAppetite}
                onChange={(e) => setForm({ ...form, riskAppetite: e.target.value })}
                placeholder="Low / Moderate / High"
                className="w-full px-3.5 py-2.5 rounded-xl border text-sm"
                style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
              />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setEditOpen(false)} className="px-4 py-2 rounded-xl text-xs font-semibold border" style={{ borderColor: "var(--border-color)" }}>
                Cancel
              </button>
              <button type="submit" disabled={saving} className="px-5 py-2 rounded-xl text-xs font-semibold text-white" style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}>
                {saving ? "Saving..." : "Save Changes"}
              </button>
            </div>
          </form>
        </div>
      )}
    </AppLayout>
  );
}
