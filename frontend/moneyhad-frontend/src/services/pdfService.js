import jsPDF from "jspdf";
import autoTable from "jspdf-autotable";

const inr = (v) => `INR ${Math.round(Number(v || 0)).toLocaleString("en-IN")}`;

export function generatePdfReport(dashboard, expenses, healthScore, options = {}) {
  const {
    monthLabel = new Date().toLocaleDateString("en-IN", { month: "long", year: "numeric" }),
    insights = null,
    goal = null,
    alerts = [],
  } = options;

  const doc = new jsPDF();

  // Brand Header
  doc.setFillColor(15, 23, 42);
  doc.rect(0, 0, 210, 32, "F");
  doc.setTextColor(255, 255, 255);
  doc.setFontSize(18);
  doc.text("Finora AI — Monthly Financial Report", 14, 15);
  doc.setFontSize(10);
  doc.setTextColor(165, 180, 252);
  doc.text(`Track Smart. Spend Wisely. Grow Confidently.   |   Period: ${monthLabel}   |   ${new Date().toLocaleDateString("en-IN")}`, 14, 24);

  // Summary Section
  doc.setTextColor(15, 23, 42);
  doc.setFontSize(13);
  doc.text("Financial Summary", 14, 44);

  const income = Number(dashboard?.monthlyIncome || 0);
  const spent = Number(dashboard?.totalSpent || 0);
  const remaining = Number(dashboard?.remainingBalance || 0);
  const savingsRate = income > 0 ? ((remaining / income) * 100).toFixed(1) : "0.0";

  autoTable(doc, {
    startY: 48,
    head: [["Metric", "Value"]],
    body: [
      ["Monthly Income", inr(income)],
      ["Total Expenses", inr(spent)],
      ["Remaining Balance", inr(remaining)],
      ["Savings Rate", `${savingsRate}%`],
      ["Financial Health Score", healthScore != null ? `${healthScore}/100` : "Limited Assessment"],
      ...(goal ? [["Savings Goal", `${goal.goalName} (${inr(goal.currentSavings)} / ${inr(goal.targetAmount)})`]] : []),
    ],
    theme: "striped",
    headStyles: { fillColor: [99, 102, 241] },
  });

  let y = doc.lastAutoTable.finalY + 10;

  // AI / Fallback Summary
  if (insights?.summary) {
    doc.setFontSize(12);
    doc.text(
      insights.aiGenerated
        ? `AI Financial Summary (${insights.model || "Gemini AI"})`
        : "Financial Guidance (Rule-Based Fallback)",
      14,
      y
    );
    y += 6;
    doc.setFontSize(9.5);
    doc.setTextColor(71, 85, 105);
    const wrapped = doc.splitTextToSize(insights.summary, 180);
    doc.text(wrapped, 14, y);
    y += wrapped.length * 5 + 6;
  }

  // Alerts
  if (alerts.length > 0 && y < 240) {
    doc.setTextColor(15, 23, 42);
    doc.setFontSize(12);
    doc.text("Active Spending Alerts", 14, y);
    autoTable(doc, {
      startY: y + 4,
      head: [["Severity", "Alert", "Details"]],
      body: alerts.slice(0, 5).map((a) => [a.severity, a.title, a.description]),
      theme: "grid",
      headStyles: { fillColor: [245, 158, 11] },
    });
    y = doc.lastAutoTable.finalY + 10;
  }

  // Transactions Table
  if (y > 235) {
    doc.addPage();
    y = 20;
  }
  doc.setTextColor(15, 23, 42);
  doc.setFontSize(12);
  doc.text(`Transactions (${expenses.length})`, 14, y);

  autoTable(doc, {
    startY: y + 4,
    head: [["Category", "Amount", "Description", "Date"]],
    body: expenses.map((e) => [e.category || "-", inr(e.amount), e.description || "-", e.date || "-"]),
    headStyles: { fillColor: [15, 23, 42] },
  });

  doc.save(`FinoraAI_Report_${monthLabel.replace(/\s+/g, "_")}.pdf`);
}

export function exportExpensesCsv(expenses, filename = "FinoraAI_Transactions.csv") {
  const escape = (val) => `"${String(val ?? "").replace(/"/g, '""')}"`;
  const rows = [
    ["Category", "Amount (INR)", "Description", "Date"],
    ...expenses.map((e) => [e.category || "", e.amount ?? "", e.description || "", e.date || ""]),
  ];
  const csv = rows.map((r) => r.map(escape).join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}
