import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import api from "../services/api";
import { toast } from "react-toastify";
import FinoraLogo from "../components/FinoraLogo";
import Footer from "../components/Footer";
import OtpInput from "../components/OtpInput";
import PasswordStrengthMeter, { evaluatePasswordStrength } from "../components/PasswordStrengthMeter";

export default function ForgotPassword() {
  const [step, setStep] = useState(1); // 1: Email, 2: OTP, 3: New Password, 4: Success
  const [email, setEmail] = useState("");
  const [otp, setOtp] = useState("");
  const [resetToken, setResetToken] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPwd, setShowPwd] = useState(false);
  const [loading, setLoading] = useState(false);
  const [cooldown, setCooldown] = useState(0);

  useEffect(() => {
    if (cooldown <= 0) return;
    const t = setTimeout(() => setCooldown((c) => c - 1), 1000);
    return () => clearTimeout(t);
  }, [cooldown]);

  const extractErr = (err) =>
    err.response?.data?.message || err.response?.data || err.message || "Something went wrong";

  const handleRequestOtp = async (e) => {
    e?.preventDefault();
    if (!email.trim()) {
      toast.error("Please enter your registered email address.");
      return;
    }
    setLoading(true);
    try {
      const res = await api.post("/api/auth/forgot-password", { email: email.trim() });
      toast.success(res.data?.message || "If an account exists, a reset code has been sent.");
      setCooldown(60);
      setStep(2);
    } catch (err) {
      toast.error(extractErr(err));
    } finally {
      setLoading(false);
    }
  };

  const handleVerifyOtp = async (e) => {
    e.preventDefault();
    if (otp.length !== 6) {
      toast.error("Please enter the 6-digit verification code.");
      return;
    }
    setLoading(true);
    try {
      const res = await api.post("/api/auth/verify-reset-otp", { email: email.trim(), otp });
      setResetToken(res.data.resetToken);
      toast.success(res.data.message || "OTP verified.");
      setStep(3);
    } catch (err) {
      toast.error(extractErr(err));
    } finally {
      setLoading(false);
    }
  };

  const handleResetPassword = async (e) => {
    e.preventDefault();
    const strength = evaluatePasswordStrength(newPassword);
    if (!strength.valid) {
      toast.error("Password must be at least 8 characters with uppercase, lowercase, and a number.");
      return;
    }
    if (newPassword !== confirmPassword) {
      toast.error("Passwords do not match.");
      return;
    }
    setLoading(true);
    try {
      const res = await api.post("/api/auth/reset-password", {
        email: email.trim(),
        resetToken,
        newPassword,
        confirmPassword,
      });
      toast.success(res.data?.message || "Password reset successfully.");
      setStep(4);
    } catch (err) {
      toast.error(extractErr(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      className="min-h-screen flex flex-col justify-between"
      style={{ background: "linear-gradient(135deg, #0f0c29 0%, #302b63 50%, #24243e 100%)" }}
    >
      <div className="flex-1 flex items-center justify-center p-6">
        <div
          className="w-full max-w-md rounded-3xl p-8 sm:p-10 space-y-6 fade-in-up"
          style={{
            background: "rgba(255,255,255,0.04)",
            border: "1px solid rgba(255,255,255,0.1)",
            backdropFilter: "blur(20px)",
            boxShadow: "0 40px 80px rgba(0,0,0,0.5)",
          }}
        >
          <div className="text-center space-y-2">
            <div className="flex justify-center mb-3">
              <FinoraLogo size={52} />
            </div>
            <h1 className="text-2xl font-bold text-white">
              {step === 1 && "Forgot Password"}
              {step === 2 && "Enter Reset Code"}
              {step === 3 && "Set New Password"}
              {step === 4 && "Password Updated"}
            </h1>
            <p className="text-xs" style={{ color: "rgba(203,213,225,0.65)" }}>
              {step === 1 && "Enter your registered email to receive a 6-digit reset OTP."}
              {step === 2 && `Enter the 6-digit code sent to ${email}.`}
              {step === 3 && "Choose a strong new password for your Finora AI account."}
              {step === 4 && "Your password has been reset and previous sessions were signed out."}
            </p>
          </div>

          {step === 1 && (
            <form onSubmit={handleRequestOtp} className="space-y-4">
              <div>
                <label className="text-xs font-medium block mb-1.5" style={{ color: "rgba(203,213,225,0.8)" }}>
                  Registered Email
                </label>
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="you@example.com"
                  className="w-full px-4 py-3.5 rounded-xl text-white text-sm placeholder-gray-500 focus:outline-none focus:ring-2 focus:ring-indigo-400"
                  style={{ background: "rgba(255,255,255,0.06)", border: "1.5px solid rgba(255,255,255,0.12)" }}
                />
              </div>
              <button
                type="submit"
                disabled={loading}
                className="w-full py-3.5 rounded-xl text-sm font-semibold text-white disabled:opacity-60"
                style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
              >
                {loading ? "Sending Code..." : "Send Reset OTP"}
              </button>
            </form>
          )}

          {step === 2 && (
            <form onSubmit={handleVerifyOtp} className="space-y-5">
              <OtpInput value={otp} onChange={setOtp} disabled={loading} />
              <button
                type="submit"
                disabled={loading || otp.length !== 6}
                className="w-full py-3.5 rounded-xl text-sm font-semibold text-white disabled:opacity-50"
                style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
              >
                {loading ? "Verifying..." : "Verify Reset Code"}
              </button>
              <button
                type="button"
                disabled={loading || cooldown > 0}
                onClick={() => handleRequestOtp()}
                className="w-full py-2.5 rounded-xl text-xs font-medium border disabled:opacity-50"
                style={{ borderColor: "rgba(167,139,250,0.3)", color: "#a78bfa", background: "rgba(255,255,255,0.03)" }}
              >
                {cooldown > 0 ? `Resend OTP in ${cooldown}s` : "Resend Reset OTP"}
              </button>
            </form>
          )}

          {step === 3 && (
            <form onSubmit={handleResetPassword} className="space-y-4">
              <div>
                <label className="text-xs font-medium block mb-1.5" style={{ color: "rgba(203,213,225,0.8)" }}>
                  New Password
                </label>
                <div className="relative">
                  <input
                    type={showPwd ? "text" : "password"}
                    required
                    value={newPassword}
                    onChange={(e) => setNewPassword(e.target.value)}
                    placeholder="Minimum 8 characters"
                    className="w-full px-4 pr-12 py-3.5 rounded-xl text-white text-sm placeholder-gray-500 focus:outline-none focus:ring-2 focus:ring-indigo-400"
                    style={{ background: "rgba(255,255,255,0.06)", border: "1.5px solid rgba(255,255,255,0.12)" }}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPwd((v) => !v)}
                    className="absolute right-3.5 top-1/2 -translate-y-1/2 text-xs text-indigo-300"
                  >
                    {showPwd ? "Hide" : "Show"}
                  </button>
                </div>
                <PasswordStrengthMeter password={newPassword} />
              </div>

              <div>
                <label className="text-xs font-medium block mb-1.5" style={{ color: "rgba(203,213,225,0.8)" }}>
                  Confirm New Password
                </label>
                <input
                  type={showPwd ? "text" : "password"}
                  required
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  placeholder="Re-enter password"
                  className="w-full px-4 py-3.5 rounded-xl text-white text-sm placeholder-gray-500 focus:outline-none focus:ring-2 focus:ring-indigo-400"
                  style={{ background: "rgba(255,255,255,0.06)", border: "1.5px solid rgba(255,255,255,0.12)" }}
                />
              </div>

              <button
                type="submit"
                disabled={loading}
                className="w-full py-3.5 rounded-xl text-sm font-semibold text-white disabled:opacity-60"
                style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
              >
                {loading ? "Updating Password..." : "Reset Password"}
              </button>
            </form>
          )}

          {step === 4 && (
            <div className="space-y-4 text-center">
              <div className="w-12 h-12 rounded-full bg-emerald-500/20 text-emerald-400 flex items-center justify-center mx-auto text-xl font-bold">
                ✓
              </div>
              <Link
                to="/"
                className="block w-full py-3.5 rounded-xl text-sm font-semibold text-white text-center"
                style={{ background: "linear-gradient(135deg, #6366F1, #8B5CF6)" }}
              >
                Return to Sign In
              </Link>
            </div>
          )}

          {step < 4 && (
            <p className="text-center text-xs" style={{ color: "rgba(203,213,225,0.55)" }}>
              Remember your password?{" "}
              <Link to="/" className="font-semibold text-indigo-300 hover:underline">
                Back to Sign In
              </Link>
            </p>
          )}
        </div>
      </div>
      <Footer compact />
    </div>
  );
}
