import { useEffect, useState } from "react";
import { useNavigate, Link, useSearchParams } from "react-router-dom";
import api from "../services/api";
import { toast } from "react-toastify";
import FinoraLogo from "../components/FinoraLogo";
import Footer from "../components/Footer";
import OtpInput from "../components/OtpInput";

function VerifyOtp() {
  const [searchParams] = useSearchParams();
  const [email, setEmail] = useState(() => searchParams.get("email") || "");
  const deliveryFailed = searchParams.get("deliveryFailed") === "1";
  const [otp, setOtp] = useState("");
  const [loading, setLoading] = useState(false);
  const [resending, setResending] = useState(false);
  const [cooldown, setCooldown] = useState(() => (searchParams.get("email") && !deliveryFailed ? 60 : 0));
  const navigate = useNavigate();

  useEffect(() => {
    if (cooldown <= 0) return;
    const t = setTimeout(() => setCooldown((c) => c - 1), 1000);
    return () => clearTimeout(t);
  }, [cooldown]);

  const extractErr = (error) =>
    error.response?.data?.message || error.response?.data || error.message || "Request failed";

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!email.trim() || otp.length !== 6) {
      toast.error("Please enter your email and the 6-digit OTP.");
      return;
    }
    setLoading(true);
    try {
      const response = await api.post("/api/auth/verify-otp", { email: email.trim(), otp });
      const msg = String(response.data);
      if (msg.toLowerCase().includes("verified")) {
        toast.success(msg);
        navigate("/");
      } else {
        toast.error(msg);
      }
    } catch (error) {
      toast.error(extractErr(error));
    } finally {
      setLoading(false);
    }
  };

  const handleResend = async () => {
    if (!email.trim()) {
      toast.error("Please enter your email address first.");
      return;
    }
    setResending(true);
    try {
      const response = await api.post("/api/auth/resend-otp", { email: email.trim() });
      toast.success(response.data);
      setCooldown(60);
    } catch (error) {
      toast.error(extractErr(error));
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
        <div
          className="w-full max-w-md fade-in-up"
          style={{
            background: "rgba(255,255,255,0.04)",
            border: "1px solid rgba(255,255,255,0.1)",
            backdropFilter: "blur(20px)",
            borderRadius: "24px",
            padding: "40px",
            boxShadow: "0 40px 80px rgba(0,0,0,0.5)",
          }}
        >
          <div className="text-center mb-8">
            <div className="flex justify-center mb-4">
              <FinoraLogo size={56} />
            </div>
            <h1 className="text-2xl font-bold text-white mb-2">Verify Finora AI Account</h1>
            <p className="text-xs" style={{ color: "rgba(203,213,225,0.65)" }}>
              Enter the 6-digit OTP sent to your email (expires in 5 minutes)
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-5">
            {deliveryFailed && (
              <div className="px-4 py-3 rounded-xl text-xs bg-amber-500/15 border border-amber-400/30 text-amber-200">
                Your account was saved, but the initial OTP email could not be delivered. Tap <strong>Resend OTP</strong> below.
              </div>
            )}
            <div>
              <label className="text-xs font-medium mb-1.5 block" style={{ color: "rgba(203,213,225,0.8)" }}>
                Email Address
              </label>
              <input
                type="email"
                value={email}
                placeholder="you@example.com"
                className="w-full px-4 py-3.5 rounded-xl text-white text-sm placeholder-gray-500 focus:outline-none focus:ring-2 focus:ring-indigo-400"
                style={{ background: "rgba(255,255,255,0.06)", border: "1.5px solid rgba(255,255,255,0.1)" }}
                onChange={(e) => setEmail(e.target.value)}
              />
            </div>

            <div>
              <label className="text-xs font-medium mb-2 block" style={{ color: "rgba(203,213,225,0.8)" }}>
                6-Digit Verification Code
              </label>
              <OtpInput value={otp} onChange={setOtp} disabled={loading} />
            </div>

            <button
              disabled={loading || otp.length !== 6}
              className="w-full py-3.5 rounded-xl font-semibold text-sm text-white transition-all disabled:opacity-50"
              style={{ background: "linear-gradient(135deg, #667eea 0%, #764ba2 100%)" }}
            >
              {loading ? "Verifying..." : "Verify & Activate"}
            </button>

            <button
              type="button"
              disabled={resending || cooldown > 0}
              onClick={handleResend}
              className="w-full py-3 rounded-xl text-xs font-medium border transition-colors disabled:opacity-50"
              style={{ borderColor: "rgba(167,139,250,0.3)", color: "#a78bfa", background: "rgba(255,255,255,0.03)" }}
            >
              {resending
                ? "Resending OTP..."
                : cooldown > 0
                  ? `Resend OTP in ${cooldown}s`
                  : "Resend OTP"}
            </button>

            <p className="text-center text-xs" style={{ color: "rgba(203,213,225,0.55)" }}>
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
