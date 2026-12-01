import { useEffect, useState } from "react";
import api from "../services/api";
import AppLayout from "../components/AppLayout";
import { exportExpensesCsv } from "../services/pdfService";
import { toast } from "react-toastify";

const fmtINR = (v) => `₹${Math.round(Number(v || 0)).toLocaleString("en-IN")}`;
const PAGE_SIZE = 10;

export default function Expenses() {
  const [expenses, setExpenses] = useState([]);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [category, setCategory] = useState("");
  const [amount, setAmount] = useState("");
  const [description, setDescription] = useState("");
  const [saving, setSaving] = useState(false);

  // Filters & sorting
  const [search, setSearch] = useState("");
  const [selectedCategory, setSelectedCategory] = useState("");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");
  const [minAmount, setMinAmount] = useState("");
  const [sortBy, setSortBy] = useState("date_desc");
  const [page, setPage] = useState(1);
  const [deleteConfirm, setDeleteConfirm] = useState(null);

  const headers = () => ({ Authorization: `Bearer ${localStorage.getItem("token")}` });

  const loadExpenses = () => {
    api.get("/api/expense/all", { headers: headers() })
      .then((r) => setExpenses(r.data || []))
      .catch((err) => {
        if (err.response?.status === 401) {
          localStorage.removeItem("token");
          window.location.href = "/";
        }
      });
  };

  useEffect(() => { loadExpenses(); }, []);

  const openAdd = () => {
    setEditingId(null);
    setCategory("");
    setAmount("");
    setDescription("");
    setModalOpen(true);
  };

  const openEdit = (exp) => {
    setEditingId(exp.id);
    setCategory(exp.category || "");
    setAmount(exp.amount || "");
    setDescription(exp.description || "");
    setModalOpen(true);
  };

  const handleSave = (e) => {
    e.preventDefault();
    if (!category.trim() || Number(amount) <= 0) return;
    setSaving(true);
    const payload = { category: category.trim(), amount: Number(amount), description: description.trim() };
    const req = editingId
      ? api.put(`/api/expense/update/${editingId}`, payload, { headers: headers() })
      : api.post("/api/expense/add", payload, { headers: headers() });

    req.then((r) => {
      toast.success(r.data);
      setModalOpen(false);
      loadExpenses();
    }).catch(() => {
      toast.error(editingId ? "Failed to update expense" : "Failed to add expense");
    }).finally(() => setSaving(false));
  };

  const handleDelete = (id) => {
    api.delete(`/api/expense/delete/${id}`, { headers: headers() })
      .then((r) => {
        toast.success(r.data);
        setDeleteConfirm(null);
        loadExpenses();
      })
      .catch(() => toast.error("Failed to delete expense"));
  };

  const categories = [...new Set(expenses.map((e) => e.category).filter(Boolean))];

  const filtered = expenses
    .filter((e) => {
      const q = search.toLowerCase();
      return !q || e.category?.toLowerCase().includes(q) || e.description?.toLowerCase().includes(q);
    })
    .filter((e) => !selectedCategory || e.category?.toLowerCase() === selectedCategory.toLowerCase())
    .filter((e) => !fromDate || (e.date && e.date >= fromDate))
    .filter((e) => !toDate || (e.date && e.date <= toDate))
    .filter((e) => !minAmount || Number(e.amount || 0) >= Number(minAmount))
    .sort((a, b) => {
      if (sortBy === "amount_desc") return (b.amount || 0) - (a.amount || 0);
      if (sortBy === "amount_asc") return (a.amount || 0) - (b.amount || 0);
      if (sortBy === "date_asc") return String(a.date || "").localeCompare(String(b.date || ""));
      return String(b.date || "").localeCompare(String(a.date || ""));
    });

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const paged = filtered.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE);
  const totalAmount = filtered.reduce((s, e) => s + Number(e.amount || 0), 0);

  return (
    <AppLayout
      title="Transactions"
      subtitle={`${filtered.length} transactions • Total ${fmtINR(totalAmount)}`}
      actions={
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => exportExpensesCsv(filtered)}
            className="px-3.5 py-2 rounded-xl text-xs font-semibold border"
            style={{ background: "var(--bg-card)", borderColor: "var(--border-color)" }}
          >
            Export CSV
          </button>
          <button
            type="button"
            onClick={openAdd}
            className="px-4 py-2 rounded-xl text-xs font-semibold text-white"
            style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
          >
            + Add Expense
          </button>
        </div>
      }
    >
      <div className="space-y-5">
        {/* Filter Bar */}
        <div className="card-surface p-4 grid sm:grid-cols-2 lg:grid-cols-6 gap-3">
          <input
            type="text"
            placeholder="Search category or note..."
            value={search}
            onChange={(e) => { setSearch(e.target.value); setPage(1); }}
            className="px-3 py-2 rounded-xl border text-xs lg:col-span-2"
            style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
          />
          <select
            value={selectedCategory}
            onChange={(e) => { setSelectedCategory(e.target.value); setPage(1); }}
            className="px-3 py-2 rounded-xl border text-xs"
            style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
          >
            <option value="">All Categories</option>
            {categories.map((c) => <option key={c} value={c}>{c}</option>)}
          </select>
          <input
            type="date"
            value={fromDate}
            onChange={(e) => { setFromDate(e.target.value); setPage(1); }}
            aria-label="From date"
            className="px-3 py-2 rounded-xl border text-xs"
            style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
          />
          <input
            type="date"
            value={toDate}
            onChange={(e) => { setToDate(e.target.value); setPage(1); }}
            aria-label="To date"
            className="px-3 py-2 rounded-xl border text-xs"
            style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
          />
          <div className="flex gap-2">
            <input
              type="number"
              placeholder="Min ₹"
              value={minAmount}
              onChange={(e) => { setMinAmount(e.target.value); setPage(1); }}
              className="w-24 px-3 py-2 rounded-xl border text-xs"
              style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
            />
            <select
              value={sortBy}
              onChange={(e) => setSortBy(e.target.value)}
              className="flex-1 px-2 py-2 rounded-xl border text-xs"
              style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
            >
              <option value="date_desc">Newest</option>
              <option value="date_asc">Oldest</option>
              <option value="amount_desc">Highest ₹</option>
              <option value="amount_asc">Lowest ₹</option>
            </select>
          </div>
        </div>

        {/* Table */}
        <div className="card-surface overflow-hidden">
          {paged.length === 0 ? (
            <div className="py-16 text-center space-y-2">
              <p className="text-sm font-semibold">No matching transactions</p>
              <p className="text-xs" style={{ color: "var(--text-secondary)" }}>Add an expense or adjust your filters.</p>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="border-b text-left text-xs uppercase" style={{ borderColor: "var(--border-color)", color: "var(--text-secondary)", background: "var(--bg-subtle)" }}>
                    <th className="px-5 py-3.5">Category</th>
                    <th className="px-5 py-3.5">Amount</th>
                    <th className="px-5 py-3.5">Description</th>
                    <th className="px-5 py-3.5">Date</th>
                    <th className="px-5 py-3.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {paged.map((exp) => (
                    <tr key={exp.id} className="border-b transition-colors hover:bg-indigo-500/5" style={{ borderColor: "var(--border-color)" }}>
                      <td className="px-5 py-3.5">
                        <span className="px-2.5 py-1 rounded-full text-xs font-semibold bg-indigo-500/10 text-indigo-500 capitalize">
                          {exp.category}
                        </span>
                      </td>
                      <td className="px-5 py-3.5 font-bold text-rose-500">-{fmtINR(exp.amount)}</td>
                      <td className="px-5 py-3.5 max-w-xs truncate" style={{ color: "var(--text-secondary)" }}>{exp.description || "-"}</td>
                      <td className="px-5 py-3.5 text-xs" style={{ color: "var(--text-secondary)" }}>{exp.date || "-"}</td>
                      <td className="px-5 py-3.5 text-right">
                        <div className="inline-flex items-center gap-2">
                          <button type="button" onClick={() => openEdit(exp)} className="px-2.5 py-1 rounded-lg text-xs font-semibold bg-indigo-500/10 text-indigo-500 hover:bg-indigo-500/20">
                            Edit
                          </button>
                          {deleteConfirm === exp.id ? (
                            <>
                              <button type="button" onClick={() => handleDelete(exp.id)} className="px-2.5 py-1 rounded-lg text-xs font-semibold bg-rose-600 text-white">Confirm</button>
                              <button type="button" onClick={() => setDeleteConfirm(null)} className="px-2.5 py-1 rounded-lg text-xs font-semibold" style={{ background: "var(--bg-subtle)" }}>Cancel</button>
                            </>
                          ) : (
                            <button type="button" onClick={() => setDeleteConfirm(exp.id)} className="px-2.5 py-1 rounded-lg text-xs font-semibold bg-rose-500/10 text-rose-500 hover:bg-rose-500/20">
                              Delete
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {/* Pagination */}
          {totalPages > 1 && (
            <div className="px-5 py-3 border-t flex items-center justify-between text-xs" style={{ borderColor: "var(--border-color)" }}>
              <span style={{ color: "var(--text-secondary)" }}>Page {page} of {totalPages}</span>
              <div className="flex gap-2">
                <button disabled={page <= 1} onClick={() => setPage((p) => p - 1)} className="px-3 py-1.5 rounded-lg border disabled:opacity-40" style={{ borderColor: "var(--border-color)" }}>Previous</button>
                <button disabled={page >= totalPages} onClick={() => setPage((p) => p + 1)} className="px-3 py-1.5 rounded-lg border disabled:opacity-40" style={{ borderColor: "var(--border-color)" }}>Next</button>
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Add / Edit Modal */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/60 backdrop-blur-sm">
          <form onSubmit={handleSave} className="w-full max-w-md card-surface p-6 space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold">{editingId ? "Edit Expense" : "Add Expense"}</h2>
              <button type="button" onClick={() => setModalOpen(false)} className="text-sm" style={{ color: "var(--text-secondary)" }}>✕</button>
            </div>
            <div>
              <label className="text-xs font-semibold uppercase block mb-1" style={{ color: "var(--text-secondary)" }}>Category</label>
              <input
                type="text"
                required
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                placeholder="e.g. Food, Rent, Transport"
                className="w-full px-3.5 py-2.5 rounded-xl border text-sm"
                style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
              />
            </div>
            <div>
              <label className="text-xs font-semibold uppercase block mb-1" style={{ color: "var(--text-secondary)" }}>Amount (₹)</label>
              <input
                type="number"
                min={1}
                step="0.01"
                required
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                placeholder="500"
                className="w-full px-3.5 py-2.5 rounded-xl border text-sm"
                style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
              />
            </div>
            <div>
              <label className="text-xs font-semibold uppercase block mb-1" style={{ color: "var(--text-secondary)" }}>Description</label>
              <input
                type="text"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Optional note"
                className="w-full px-3.5 py-2.5 rounded-xl border text-sm"
                style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
              />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setModalOpen(false)} className="px-4 py-2 rounded-xl text-xs font-semibold border" style={{ borderColor: "var(--border-color)" }}>
                Cancel
              </button>
              <button type="submit" disabled={saving} className="px-5 py-2 rounded-xl text-xs font-semibold text-white" style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}>
                {saving ? "Saving..." : editingId ? "Save Changes" : "Add Expense"}
              </button>
            </div>
          </form>
        </div>
      )}
    </AppLayout>
  );
}
