import { useState } from "react";
import { useNavigate, Link } from "react-router-dom";
import api from "../services/api";
import { toast } from "react-toastify";
import FinoraLogo from "../components/FinoraLogo";
import Footer from "../components/Footer";

function VerifyOtp() {
  const [email, setEmail] = useState("");
  const [otp, setOtp] = useState("");
  const [loading, setLoading] = useState(false);
  const [resending, setResending] = useState(false);
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const response = await api.post("/api/auth/verify-otp", { email, otp });
      toast.success(response.data);
      setLoading(false);
      if (String(response.data).toLowerCase().includes("verified")) {
        navigate("/");
      }
    } catch (error) {
      toast.error(error.response?.data || error.message);
      setLoading(false);
    }
  };

  const handleResend = async () => {
    if (!email.trim()) {
      toast.error("Please enter your email address first");
      return;
    }
    setResending(true);
    try {
      const response = await api.post("/api/auth/resend-otp", { email: email.trim() });
      toast.info(response.data);
    } catch (error) {
      toast.error(error.response?.data || error.message);
    } finally {
      setResending(false);
    }
  };

  return (
    <div
      className="min-h-screen flex flex-col justify-between"
      style={{ background: "linear-gradient(135deg, #0f0c29 0%, #302b63 50%, #24243e 100%)" }}
    >
      <div className="flex-1 flex items-center justify-center p-6">
        {/* Background blobs */}
        <div style={{ position: "fixed", top: "10%", left: "5%", width: "400px", height: "400px", borderRadius: "50%", background: "radial-gradient(circle, rgba(102,126,234,0.12) 0%, transparent 70%)", pointerEvents: "none" }} />
        <div style={{ position: "fixed", bottom: "5%", right: "5%", width: "350px", height: "350px", borderRadius: "50%", background: "radial-gradient(circle, rgba(240,147,251,0.08) 0%, transparent 70%)", pointerEvents: "none" }} />

        <div
          className="w-full max-w-md fade-in-up"
          style={{
            background: "rgba(255,255,255,0.04)",
            border: "1px solid rgba(255,255,255,0.1)",
            backdropFilter: "blur(20px)",
            borderRadius: "24px",
            padding: "48px",
            boxShadow: "0 40px 80px rgba(0,0,0,0.5)",
          }}
        >
          {/* OTP icon */}
          <div className="text-center mb-8">
            <div className="flex justify-center mb-5">
              <FinoraLogo size={64} />
            </div>
            <h1 className="text-3xl font-bold text-white mb-2">Verify Finora AI Account</h1>
            <p style={{ color: "rgba(203,213,225,0.6)" }}>
              Enter the OTP sent to your email to activate your account
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-5">
            {/* Email */}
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
                  className="w-full pl-12 pr-4 py-4 rounded-xl text-white placeholder-gray-600"
                  style={{ background: "rgba(255,255,255,0.06)", border: "1.5px solid rgba(255,255,255,0.1)", outline: "none" }}
                  onFocus={(e) => { e.target.style.borderColor = "#8b5cf6"; e.target.style.background = "rgba(139,92,246,0.08)"; }}
                  onBlur={(e) => { e.target.style.borderColor = "rgba(255,255,255,0.1)"; e.target.style.background = "rgba(255,255,255,0.06)"; }}
                  onChange={(e) => setEmail(e.target.value)}
                />
              </div>
            </div>

            {/* OTP */}
            <div>
              <label className="text-sm font-medium mb-2 block" style={{ color: "rgba(203,213,225,0.8)" }}>One-Time Password</label>
              <div className="relative">
                <div className="absolute left-4 top-1/2 -translate-y-1/2" style={{ color: "rgba(167,139,250,0.6)" }}>
                  <svg xmlns="http://www.w3.org/2000/svg" className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z" />
                  </svg>
                </div>
                <input
                  type="text"
                  placeholder="Enter 6-digit OTP"
                  maxLength={6}
                  className="w-full pl-12 pr-4 py-4 rounded-xl text-white placeholder-gray-600 text-center tracking-widest text-xl font-bold"
                  style={{ background: "rgba(255,255,255,0.06)", border: "1.5px solid rgba(255,255,255,0.1)", outline: "none", letterSpacing: "0.3em" }}
                  onFocus={(e) => { e.target.style.borderColor = "#8b5cf6"; e.target.style.background = "rgba(139,92,246,0.08)"; }}
                  onBlur={(e) => { e.target.style.borderColor = "rgba(255,255,255,0.1)"; e.target.style.background = "rgba(255,255,255,0.06)"; }}
                  onChange={(e) => setOtp(e.target.value)}
                />
              </div>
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
                  Verifying...
                </span>
              ) : "✓ Verify & Activate"}
            </button>

            <button
              type="button"
              disabled={resending}
              onClick={handleResend}
              className="w-full py-3 rounded-xl text-sm font-medium border transition-colors"
              style={{ borderColor: "rgba(167,139,250,0.3)", color: "#a78bfa", background: "rgba(255,255,255,0.03)" }}
            >
              {resending ? "Resending OTP..." : "Resend OTP"}
            </button>

            <p className="text-center" style={{ color: "rgba(203,213,225,0.5)" }}>
              Already verified?{" "}
              <Link to="/" className="font-semibold" style={{ color: "#a78bfa" }}>
                Sign In
              </Link>
            </p>
          </form>
        </div>
      </div>
      <Footer compact />
    </div>
  );
}

export default VerifyOtp;
