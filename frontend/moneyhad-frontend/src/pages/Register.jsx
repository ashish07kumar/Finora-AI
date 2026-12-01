import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import api from "../services/api";
import { toast } from "react-toastify";
import FinoraLogo from "../components/FinoraLogo";
import Footer from "../components/Footer";
import PasswordStrengthMeter, { evaluatePasswordStrength } from "../components/PasswordStrengthMeter";

const fields = [
  {
    name: "name", placeholder: "Full Name", type: "text", icon: (
      <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
      </svg>
    )
  },
  {
    name: "email", placeholder: "Email Address", type: "email", icon: (
      <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M3 8l7.89 5.26a2 2 0 002.22 0L21 8M5 19h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z" />
      </svg>
    )
  },
  {
    name: "password", placeholder: "Password", type: "password", icon: (
      <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z" />
      </svg>
    )
  },
  {
    name: "monthlyIncome", placeholder: "Monthly Income (₹)", type: "number", icon: (
      <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 8c-1.657 0-3 .895-3 2s1.343 2 3 2 3 .895 3 2-1.343 2-3 2m0-8c1.11 0 2.08.402 2.599 1M12 8V7m0 1v8m0 0v1m0-1c-1.11 0-2.08-.402-2.599-1M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
      </svg>
    )
  },
  {
    name: "financialGoal", placeholder: "Financial Goal (e.g. Buy a house)", type: "text", icon: (
      <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M9 12l2 2 4-4M7.835 4.697a3.42 3.42 0 001.946-.806 3.42 3.42 0 014.438 0 3.42 3.42 0 001.946.806 3.42 3.42 0 013.138 3.138 3.42 3.42 0 00.806 1.946 3.42 3.42 0 010 4.438 3.42 3.42 0 00-.806 1.946 3.42 3.42 0 01-3.138 3.138 3.42 3.42 0 00-1.946.806 3.42 3.42 0 01-4.438 0 3.42 3.42 0 00-1.946-.806 3.42 3.42 0 01-3.138-3.138 3.42 3.42 0 00-.806-1.946 3.42 3.42 0 010-4.438 3.42 3.42 0 00.806-1.946 3.42 3.42 0 013.138-3.138z" />
      </svg>
    )
  },
  {
    name: "riskAppetite", placeholder: "Risk Appetite (Low/Medium/High)", type: "text", icon: (
      <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M13 10V3L4 14h7v7l9-11h-7z" />
      </svg>
    )
  },
];

function Register() {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [focusedField, setFocusedField] = useState(null);
  const [formData, setFormData] = useState({
    name: "", email: "", password: "", monthlyIncome: "", riskAppetite: "", financialGoal: ""
  });

  const handleChange = (e) => setFormData({ ...formData, [e.target.name]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    const strength = evaluatePasswordStrength(formData.password);
    if (!strength.valid) {
      toast.error("Password must be at least 8 characters with uppercase, lowercase, and a number.");
      return;
    }
    setLoading(true);
    try {
      const response = await api.post("/api/auth/register", formData);
      const msg = String(response.data);
      if (msg.toLowerCase().includes("already registered")) {
        toast.error(msg);
        setLoading(false);
        return;
      }
      toast.success(msg);
      setLoading(false);
      navigate(`/verify-otp?email=${encodeURIComponent(formData.email.trim())}`);
    } catch (error) {
      toast.error(error.response?.data?.message || error.response?.data || error.message);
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
        <div style={{ position: "fixed", top: "-20%", right: "-10%", width: "500px", height: "500px", borderRadius: "50%", background: "radial-gradient(circle, rgba(102,126,234,0.12) 0%, transparent 70%)", pointerEvents: "none" }} />
        <div style={{ position: "fixed", bottom: "-10%", left: "-10%", width: "400px", height: "400px", borderRadius: "50%", background: "radial-gradient(circle, rgba(240,147,251,0.08) 0%, transparent 70%)", pointerEvents: "none" }} />

        <div
          className="w-full max-w-6xl rounded-3xl overflow-hidden grid md:grid-cols-5 fade-in-up"
          style={{
            background: "rgba(255,255,255,0.03)",
            border: "1px solid rgba(255,255,255,0.1)",
            backdropFilter: "blur(20px)",
            boxShadow: "0 40px 80px rgba(0,0,0,0.5)",
          }}
        >
          {/* Left Panel (2/5) */}
          <div
            className="hidden md:flex md:col-span-2 flex-col justify-between p-12"
            style={{ background: "linear-gradient(135deg, rgba(102,126,234,0.2) 0%, rgba(118,75,162,0.2) 100%)", borderRight: "1px solid rgba(255,255,255,0.08)" }}
          >
            <div>
              <div className="flex items-center gap-3 mb-12">
                <FinoraLogo size={48} />
                <div>
                  <p className="text-white font-bold text-lg">Finora AI</p>
                  <p className="text-xs" style={{ color: "rgba(167,139,250,0.8)" }}>AI-Powered Personal Finance Platform</p>
                </div>
              </div>

              <h1 className="text-3xl font-bold text-white mb-4 leading-tight">
                Start your<br />
                <span style={{ background: "linear-gradient(135deg, #667eea, #f093fb)", WebkitBackgroundClip: "text", WebkitTextFillColor: "transparent" }}>
                  financial journey
                </span>
              </h1>
              <p className="leading-relaxed mb-8" style={{ color: "rgba(203,213,225,0.7)" }}>
                Join thousands tracking smarter with AI-powered insights.
              </p>
            </div>

            <div className="space-y-3">
              {["Free to use forever", "AI-powered suggestions", "Bank-grade security", "Real-time analytics"].map((item) => (
                <div key={item} className="flex items-center gap-3">
                  <div className="w-5 h-5 rounded-full flex items-center justify-center flex-shrink-0" style={{ background: "rgba(167,139,250,0.2)" }}>
                    <svg xmlns="http://www.w3.org/2000/svg" className="w-3 h-3" fill="none" viewBox="0 0 24 24" stroke="#a78bfa">
                      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={3} d="M5 13l4 4L19 7" />
                    </svg>
                  </div>
                  <span className="text-sm" style={{ color: "rgba(203,213,225,0.7)" }}>{item}</span>
                </div>
              ))}
            </div>
          </div>

          {/* Right Panel (3/5) */}
          <div className="md:col-span-3 p-10 md:p-12" style={{ background: "rgba(255,255,255,0.02)" }}>
            <div className="mb-8">
              <h2 className="text-3xl font-bold text-white mb-2">Create Account ✨</h2>
              <p style={{ color: "rgba(203,213,225,0.6)" }}>Fill in the details to get started</p>
            </div>

            <form onSubmit={handleSubmit} className="space-y-4">
              <div className="grid grid-cols-2 gap-4">
                {fields.map((field, i) => (
                  <div key={field.name} className={i >= 4 ? "col-span-2" : ""}>
                    <label className="text-xs font-semibold uppercase tracking-wide mb-1.5 block" style={{ color: "rgba(167,139,250,0.7)" }}>
                      {field.placeholder}
                    </label>
                    <div className="relative">
                      <div className="absolute left-3.5 top-1/2 -translate-y-1/2" style={{ color: focusedField === field.name ? "#a78bfa" : "rgba(167,139,250,0.4)" }}>
                        {field.icon}
                      </div>
                      <input
                        name={field.name}
                        type={field.type}
                        placeholder={field.placeholder}
                        onChange={handleChange}
                        onFocus={(e) => { setFocusedField(field.name); e.target.style.borderColor = "#8b5cf6"; e.target.style.background = "rgba(139,92,246,0.08)"; }}
                        onBlur={(e) => { setFocusedField(null); e.target.style.borderColor = "rgba(255,255,255,0.1)"; e.target.style.background = "rgba(255,255,255,0.06)"; }}
                        className="w-full pl-11 pr-4 py-3.5 rounded-xl text-white text-sm placeholder-gray-600 transition-all duration-200"
                        style={{ background: "rgba(255,255,255,0.06)", border: "1.5px solid rgba(255,255,255,0.1)", outline: "none" }}
                      />
                    </div>
                    {field.name === "password" && <PasswordStrengthMeter password={formData.password} />}
                  </div>
                ))}
              </div>

              <button
                disabled={loading}
                className="w-full py-4 rounded-xl font-semibold text-white transition-all duration-300 mt-2"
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
                    Creating Account...
                  </span>
                ) : "Create Account →"}
              </button>

              <p className="text-center pt-2" style={{ color: "rgba(203,213,225,0.5)" }}>
                Already have an account?{" "}
                <Link to="/" className="font-semibold" style={{ color: "#a78bfa" }}>
                  Sign In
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

export default Register;
