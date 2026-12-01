import { useState } from "react";
import { useNavigate, Link } from "react-router-dom";
import api from "../services/api";
import { toast } from "react-toastify";
import FinoraLogo from "../components/FinoraLogo";
import Footer from "../components/Footer";

function Login() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const response = await api.post("/api/auth/login", { email, password });
      localStorage.setItem("token", response.data.token);
      localStorage.setItem("email", email);
      localStorage.setItem("name", email.split("@")[0]);
      toast.success(response.data.message);
      navigate("/dashboard");
      setLoading(false);
    } catch (error) {
      toast.error(error.response?.data || error.message);
      setLoading(false);
    }
  };

  return (
    <div
      className="min-h-screen flex flex-col justify-between"
      style={{ background: "linear-gradient(135deg, #0f0c29 0%, #302b63 50%, #24243e 100%)" }}
    >
      <div className="flex-1 flex items-center justify-center p-6">
        {/* Background blobs */}
        <div
          style={{
            position: "fixed", top: "-20%", left: "-10%", width: "500px", height: "500px",
            borderRadius: "50%", background: "radial-gradient(circle, rgba(102,126,234,0.15) 0%, transparent 70%)",
            pointerEvents: "none",
          }}
        />
        <div
          style={{
            position: "fixed", bottom: "-10%", right: "-10%", width: "400px", height: "400px",
            borderRadius: "50%", background: "radial-gradient(circle, rgba(240,147,251,0.1) 0%, transparent 70%)",
            pointerEvents: "none",
          }}
        />

        <div
          className="w-full max-w-5xl rounded-3xl overflow-hidden grid md:grid-cols-2 fade-in-up"
          style={{
            background: "rgba(255,255,255,0.03)",
            border: "1px solid rgba(255,255,255,0.1)",
            backdropFilter: "blur(20px)",
            boxShadow: "0 40px 80px rgba(0,0,0,0.5)",
          }}
        >
          {/* Left Panel */}
          <div
            className="hidden md:flex flex-col justify-between p-12"
            style={{
              background: "linear-gradient(135deg, rgba(102,126,234,0.2) 0%, rgba(118,75,162,0.2) 100%)",
              borderRight: "1px solid rgba(255,255,255,0.08)",
            }}
          >
            <div>
              {/* Logo */}
              <div className="flex items-center gap-3 mb-12">
                <FinoraLogo size={48} />
                <div>
                  <p className="text-white font-bold text-lg">Finora AI</p>
                  <p className="text-xs" style={{ color: "rgba(167,139,250,0.8)" }}>AI-Powered Personal Finance Platform</p>
                </div>
              </div>

              <h1 className="text-4xl font-bold text-white mb-4 leading-tight">
                Track Smart.<br />
                <span style={{ background: "linear-gradient(135deg, #667eea, #f093fb)", WebkitBackgroundClip: "text", WebkitTextFillColor: "transparent" }}>
                  Grow Confidently.
                </span>
              </h1>
              <p className="leading-relaxed" style={{ color: "rgba(203,213,225,0.7)" }}>
                Track Smart. Spend Wisely. Grow Confidently. AI-powered financial insights to help you make smarter money decisions every day.
              </p>
            </div>

            {/* Features */}
            <div className="space-y-4">
              {[
                { icon: "🤖", title: "AI-Powered Insights", desc: "Smart suggestions tailored to your spending" },
                { icon: "📊", title: "Visual Analytics", desc: "Beautiful charts for your expenses" },
                { icon: "🎯", title: "Goal Tracking", desc: "Stay on track with savings goals" },
              ].map((f) => (
                <div
                  key={f.title}
                  className="flex items-start gap-3 p-4 rounded-2xl"
                  style={{ background: "rgba(255,255,255,0.05)", border: "1px solid rgba(255,255,255,0.08)" }}
                >
                  <span className="text-2xl">{f.icon}</span>
                  <div>
                    <p className="text-white font-semibold text-sm">{f.title}</p>
                    <p className="text-xs" style={{ color: "rgba(203,213,225,0.6)" }}>{f.desc}</p>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* Right Panel */}
          <div className="p-10 md:p-14 flex items-center" style={{ background: "rgba(255,255,255,0.02)" }}>
            <form onSubmit={handleSubmit} className="w-full space-y-6">
              <div className="mb-8">
                <h2 className="text-3xl font-bold text-white mb-2">Welcome back 👋</h2>
                <p style={{ color: "rgba(203,213,225,0.6)" }}>Sign in to your account</p>
              </div>

              {/* Email field */}
              <div>
                <label className="text-sm font-medium mb-2 block" style={{ color: "rgba(203,213,225,0.8)" }}>Email Address</label>
                <div className="relative">
                  <div className="absolute left-4 top-1/2 -translate-y-1/2" style={{ color: "rgba(167,139,250,0.6)" }}>
                    <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M3 8l7.89 5.26a2 2 0 002.22 0L21 8M5 19h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z" />
                    </svg>
                  </div>
                  <input
                    type="email"
                    placeholder="you@example.com"
                    className="w-full pl-12 pr-4 py-4 rounded-xl text-white placeholder-gray-500 transition-all duration-200"
                    style={{
                      background: "rgba(255,255,255,0.06)",
                      border: "1.5px solid rgba(255,255,255,0.1)",
                      outline: "none",
                    }}
                    onFocus={(e) => { e.target.style.borderColor = "#8b5cf6"; e.target.style.background = "rgba(139,92,246,0.08)"; }}
                    onBlur={(e) => { e.target.style.borderColor = "rgba(255,255,255,0.1)"; e.target.style.background = "rgba(255,255,255,0.06)"; }}
                    onChange={(e) => setEmail(e.target.value)}
                  />
                </div>
              </div>

              {/* Password field */}
              <div>
                <label className="text-sm font-medium mb-2 block" style={{ color: "rgba(203,213,225,0.8)" }}>Password</label>
                <div className="relative">
                  <div className="absolute left-4 top-1/2 -translate-y-1/2" style={{ color: "rgba(167,139,250,0.6)" }}>
                    <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z" />
                    </svg>
                  </div>
                  <input
                    type={showPassword ? "text" : "password"}
                    placeholder="••••••••"
                    className="w-full pl-12 pr-14 py-4 rounded-xl text-white placeholder-gray-500 transition-all duration-200"
                    style={{
                      background: "rgba(255,255,255,0.06)",
                      border: "1.5px solid rgba(255,255,255,0.1)",
                      outline: "none",
                    }}
                    onFocus={(e) => { e.target.style.borderColor = "#8b5cf6"; e.target.style.background = "rgba(139,92,246,0.08)"; }}
                    onBlur={(e) => { e.target.style.borderColor = "rgba(255,255,255,0.1)"; e.target.style.background = "rgba(255,255,255,0.06)"; }}
                    onChange={(e) => setPassword(e.target.value)}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword(!showPassword)}
                    className="absolute right-4 top-1/2 -translate-y-1/2"
                    style={{ color: "rgba(167,139,250,0.6)" }}
                  >
                    {showPassword ? (
                      <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M9.88 9.88l-3.29-3.29m7.532 7.532l3.29 3.29M3 3l3.59 3.59m0 0A9.953 9.953 0 0112 5c4.478 0 8.268 2.943 9.543 7a10.025 10.025 0 01-4.132 5.411m0 0L21 21" />
                      </svg>
                    ) : (
                      <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M15 12a3 3 0 11-6 0 3 3 0 016 0z" />
                        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z" />
                      </svg>
                    )}
                  </button>
                </div>
              </div>

              <div className="flex items-center justify-end">
                <Link to="/forgot-password" className="text-xs font-semibold text-indigo-300 hover:underline">
                  Forgot Password?
                </Link>
              </div>

              <button
                disabled={loading}
                className="w-full py-4 rounded-xl font-semibold text-white transition-all duration-300 relative overflow-hidden"
                style={{
                  background: loading ? "rgba(107,114,128,0.3)" : "linear-gradient(135deg, #667eea 0%, #764ba2 100%)",
                  boxShadow: loading ? "none" : "0 4px 20px rgba(102,126,234,0.4)",
                  cursor: loading ? "not-allowed" : "pointer",
                }}
              >
                {loading ? (
                  <span className="flex items-center justify-center gap-2">
                    <svg className="w-4 h-4 animate-spin" xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24">
                      <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4"></circle>
                      <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"></path>
                    </svg>
                    Signing in...
                  </span>
                ) : "Sign In →"}
              </button>

              <p className="text-center" style={{ color: "rgba(203,213,225,0.5)" }}>
                Don't have an account?{" "}
                <Link to="/register" className="font-semibold" style={{ color: "#a78bfa" }}>
                  Create one
                </Link>
              </p>
            </form>
          </div>
        </div>
      </div>
      <Footer compact />
    </div>
  );
}

export default Login;
