import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import AppLayout from "../components/AppLayout";
import api from "../services/api";

const SUGGESTED_QUESTIONS = [
  "Where am I overspending?",
  "How can I save an additional ₹5,000 this month?",
  "Can I achieve my savings goal?",
  "Compare my spending with last month.",
  "Explain my financial health.",
  "What are my biggest spending categories?",
  "What happens if I reduce discretionary expenses by 10%?",
];

/* Safe inline markdown renderer without dangerouslySetInnerHTML */
function SafeMarkdown({ text }) {
  if (!text) return null;
  const lines = text.split("\n");
  return (
    <div className="space-y-1.5 text-sm leading-relaxed">
      {lines.map((line, i) => {
        const trimmed = line.trim();
        if (!trimmed) return <div key={i} className="h-1" />;
        const isBullet = trimmed.startsWith("- ") || trimmed.startsWith("* ");
        const content = isBullet ? trimmed.slice(2) : trimmed;
        const parts = content.split(/(\*\*[^*]+\*\*)/g).map((seg, j) =>
          seg.startsWith("**") && seg.endsWith("**") ? (
            <strong key={j} className="font-semibold">{seg.slice(2, -2)}</strong>
          ) : (
            <span key={j}>{seg}</span>
          )
        );
        return isBullet ? (
          <div key={i} className="flex items-start gap-2 pl-1">
            <span className="text-indigo-500 mt-0.5">•</span>
            <span>{parts}</span>
          </div>
        ) : (
          <p key={i}>{parts}</p>
        );
      })}
    </div>
  );
}

export default function AiCopilot() {
  const navigate = useNavigate();
  const [conversations, setConversations] = useState([]);
  const [activeId, setActiveId] = useState(null);
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState("");
  const [sending, setSending] = useState(false);
  const [loadingMsgs, setLoadingMsgs] = useState(false);
  const [error, setError] = useState("");
  const [renamingId, setRenamingId] = useState(null);
  const [renameText, setRenameText] = useState("");
  const [copiedIdx, setCopiedIdx] = useState(null);
  const endRef = useRef(null);

  const email = localStorage.getItem("email") || "";
  const consentKey = `ai_consent_${email}`;
  const [consent, setConsent] = useState(() => localStorage.getItem(consentKey) === "true");

  const authHeaders = () => ({ Authorization: `Bearer ${localStorage.getItem("token")}` });

  const loadConversations = () => {
    api.get("/api/ai/conversations", { headers: authHeaders() })
      .then((r) => setConversations(r.data || []))
      .catch((err) => {
        if (err.response?.status === 401) navigate("/");
      });
  };

  useEffect(() => {
    loadConversations();
  }, []);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, sending]);

  const selectConversation = (id) => {
    setActiveId(id);
    setLoadingMsgs(true);
    setError("");
    api.get(`/api/ai/conversations/${id}/messages`, { headers: authHeaders() })
      .then((r) => setMessages(r.data || []))
      .catch(() => setError("Unable to load conversation messages."))
      .finally(() => setLoadingMsgs(false));
  };

  const handleNewChat = () => {
    setActiveId(null);
    setMessages([]);
    setError("");
  };

  const handleSend = (overrideText) => {
    const text = (overrideText ?? input).trim();
    if (!text || sending || !consent) return;

    setSending(true);
    setError("");
    if (!overrideText) setInput("");

    const optimisticUser = { role: "user", content: text, createdAt: new Date().toISOString() };
    setMessages((prev) => [...prev, optimisticUser]);

    api.post("/api/ai/chat", { conversationId: activeId, message: text, consent: true }, { headers: authHeaders() })
      .then((r) => {
        const data = r.data;
        if (!activeId && data.conversationId) {
          setActiveId(data.conversationId);
          loadConversations();
        }
        setMessages((prev) => [
          ...prev,
          {
            role: "assistant",
            content: data.reply,
            source: data.source,
            aiGenerated: data.aiGenerated,
            model: data.model,
            createdAt: data.timestamp,
          },
        ]);
      })
      .catch(() => {
        setError("Failed to get a response from AI Copilot. Please try again.");
      })
      .finally(() => setSending(false));
  };

  const handleRetryLast = () => {
    const lastUser = [...messages].reverse().find((m) => m.role === "user");
    if (lastUser) handleSend(lastUser.content);
  };

  const handleRename = (id) => {
    if (!renameText.trim()) return;
    api.patch(`/api/ai/conversations/${id}`, { title: renameText.trim() }, { headers: authHeaders() })
      .then(() => {
        setRenamingId(null);
        setRenameText("");
        loadConversations();
      });
  };

  const handleDelete = (id) => {
    api.delete(`/api/ai/conversations/${id}`, { headers: authHeaders() })
      .then(() => {
        if (activeId === id) handleNewChat();
        loadConversations();
      });
  };

  const handleGrantConsent = () => {
    localStorage.setItem(consentKey, "true");
    setConsent(true);
  };

  return (
    <AppLayout
      title="AI Financial Copilot"
      subtitle="Ask questions about your anonymized financial data"
    >
      <div className="grid lg:grid-cols-12 gap-5 h-[calc(100vh-140px)] min-h-[540px]">
        {/* Conversations Sidebar */}
        <div className="lg:col-span-4 xl:col-span-3 card-surface p-4 flex flex-col overflow-hidden">
          <button
            type="button"
            onClick={handleNewChat}
            className="w-full py-2.5 px-4 rounded-xl text-sm font-semibold text-white mb-4 flex items-center justify-center gap-2 transition-opacity hover:opacity-95"
            style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
          >
            <span>+</span> New Conversation
          </button>

          <p className="text-[11px] font-bold uppercase tracking-wider mb-2 px-1" style={{ color: "var(--text-secondary)" }}>
            Recent Chats ({conversations.length})
          </p>

          <div className="flex-1 overflow-y-auto space-y-1.5">
            {conversations.length === 0 ? (
              <p className="text-xs text-center py-8" style={{ color: "var(--text-secondary)" }}>
                No conversations yet. Start asking questions!
              </p>
            ) : (
              conversations.map((c) => (
                <div
                  key={c.id}
                  className={`group rounded-xl p-2.5 text-xs cursor-pointer transition-colors border ${
                    activeId === c.id ? "border-indigo-400 bg-indigo-500/10" : "border-transparent hover:bg-slate-500/5"
                  }`}
                  onClick={() => selectConversation(c.id)}
                >
                  {renamingId === c.id ? (
                    <div className="flex gap-1" onClick={(e) => e.stopPropagation()}>
                      <input
                        value={renameText}
                        onChange={(e) => setRenameText(e.target.value)}
                        onKeyDown={(e) => e.key === "Enter" && handleRename(c.id)}
                        className="flex-1 px-2 py-1 rounded border text-xs"
                        style={{ background: "var(--bg-app)", borderColor: "var(--border-color)" }}
                        autoFocus
                      />
                      <button onClick={() => handleRename(c.id)} className="px-2 py-1 rounded bg-indigo-600 text-white">Save</button>
                    </div>
                  ) : (
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-medium truncate flex-1">{c.title}</span>
                      <div className="flex items-center gap-1 opacity-70 group-hover:opacity-100" onClick={(e) => e.stopPropagation()}>
                        <button
                          type="button"
                          onClick={() => { setRenamingId(c.id); setRenameText(c.title); }}
                          className="p-1 rounded hover:bg-slate-500/10"
                          title="Rename"
                        >
                          ✎
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDelete(c.id)}
                          className="p-1 rounded text-rose-500 hover:bg-rose-500/10"
                          title="Delete"
                        >
                          ✕
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              ))
            )}
          </div>
        </div>

        {/* Chat Area */}
        <div className="lg:col-span-8 xl:col-span-9 card-surface flex flex-col overflow-hidden">
          {!consent ? (
            <div className="flex-1 flex items-center justify-center p-8">
              <div className="max-w-md text-center space-y-4">
                <div className="w-14 h-14 rounded-2xl mx-auto flex items-center justify-center text-white" style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}>
                  <svg className="w-7 h-7" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                    <path strokeLinecap="round" strokeLinejoin="round" d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z" />
                  </svg>
                </div>
                <h2 className="text-lg font-bold">Enable AI Financial Copilot</h2>
                <p className="text-xs leading-relaxed" style={{ color: "var(--text-secondary)" }}>
                  To answer your questions, an <strong>anonymized financial summary</strong> (income, category totals, budget ratios, and goal progress — never your name, email, or credentials) is sent to Google Gemini AI.
                </p>
                <button
                  type="button"
                  onClick={handleGrantConsent}
                  className="px-6 py-2.5 rounded-xl text-sm font-semibold text-white"
                  style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
                >
                  I Agree &amp; Enable Copilot
                </button>
              </div>
            </div>
          ) : (
            <>
              {/* Messages */}
              <div className="flex-1 overflow-y-auto p-5 space-y-4">
                {loadingMsgs ? (
                  <div className="flex justify-center py-12"><div className="spinner" /></div>
                ) : messages.length === 0 ? (
                  <div className="py-8 max-w-2xl mx-auto text-center space-y-5">
                    <h2 className="text-xl font-bold">How can I help with your finances today?</h2>
                    <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                      Pick a suggested question or type your own below.
                    </p>
                    <div className="flex flex-wrap justify-center gap-2">
                      {SUGGESTED_QUESTIONS.map((q) => (
                        <button
                          key={q}
                          type="button"
                          onClick={() => handleSend(q)}
                          className="text-xs px-3.5 py-2 rounded-xl border transition-colors hover:border-indigo-400"
                          style={{ background: "var(--bg-subtle)", borderColor: "var(--border-color)" }}
                        >
                          {q}
                        </button>
                      ))}
                    </div>
                  </div>
                ) : (
                  messages.map((m, idx) => (
                    <div key={idx} className={`flex ${m.role === "user" ? "justify-end" : "justify-start"}`}>
                      <div
                        className={`max-w-[85%] rounded-2xl px-4 py-3 ${
                          m.role === "user" ? "text-white" : "border"
                        }`}
                        style={
                          m.role === "user"
                            ? { background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }
                            : { background: "var(--bg-subtle)", borderColor: "var(--border-color)" }
                        }
                      >
                        <SafeMarkdown text={m.content} />
                        {m.role === "assistant" && (
                          <div className="flex items-center justify-between gap-3 mt-2 pt-2 border-t text-[10px]" style={{ borderColor: "var(--border-color)", color: "var(--text-secondary)" }}>
                            <span>
                              {m.aiGenerated === false ? "Rule-Based Fallback" : (m.model || "Gemini AI")}
                            </span>
                            <div className="flex items-center gap-2">
                              <button
                                type="button"
                                onClick={() => { navigator.clipboard?.writeText(m.content); setCopiedIdx(idx); setTimeout(() => setCopiedIdx(null), 1500); }}
                                className="hover:underline"
                              >
                                {copiedIdx === idx ? "Copied" : "Copy"}
                              </button>
                              <button type="button" onClick={handleRetryLast} className="hover:underline">Retry</button>
                            </div>
                          </div>
                        )}
                      </div>
                    </div>
                  ))
                )}

                {sending && (
                  <div className="flex justify-start">
                    <div className="rounded-2xl px-4 py-3 text-xs border" style={{ background: "var(--bg-subtle)", borderColor: "var(--border-color)" }}>
                      Analyzing your financial context…
                    </div>
                  </div>
                )}
                {error && (
                  <div className="p-3 rounded-xl bg-red-500/10 border border-red-500/30 text-red-500 text-xs">
                    {error}
                  </div>
                )}
                <div ref={endRef} />
              </div>

              {/* Input Bar */}
              <div className="p-4 border-t space-y-2" style={{ borderColor: "var(--border-color)" }}>
                <div className="flex items-end gap-2">
                  <textarea
                    rows={2}
                    value={input}
                    onChange={(e) => setInput(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === "Enter" && !e.shiftKey) {
                        e.preventDefault();
                        handleSend();
                      }
                    }}
                    placeholder="Ask about your spending, budget, or savings goal..."
                    className="flex-1 px-4 py-2.5 rounded-xl border text-sm resize-none focus:outline-none focus:ring-2 focus:ring-indigo-500"
                    style={{ background: "var(--bg-app)", borderColor: "var(--border-color)", color: "var(--text-primary)" }}
                  />
                  <button
                    type="button"
                    disabled={sending || !input.trim()}
                    onClick={() => handleSend()}
                    className="px-5 py-3 rounded-xl text-sm font-semibold text-white disabled:opacity-50"
                    style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
                  >
                    Send
                  </button>
                </div>
                <p className="text-[11px] text-center" style={{ color: "var(--text-secondary)" }}>
                  AI-generated financial guidance for informational purposes. Not professional financial advice.
                </p>
              </div>
            </>
          )}
        </div>
      </div>
    </AppLayout>
  );
}
