export function evaluatePasswordStrength(password = "") {
  let score = 0;
  if (password.length >= 8) score++;
  if (/[A-Z]/.test(password)) score++;
  if (/[a-z]/.test(password)) score++;
  if (/[0-9]/.test(password)) score++;
  if (/[^A-Za-z0-9]/.test(password)) score++;

  if (!password) return { score: 0, label: "", color: "#64748B", valid: false };
  if (score <= 2) return { score, label: "Weak", color: "#EF4444", valid: false };
  if (score === 3) return { score, label: "Fair", color: "#F59E0B", valid: password.length >= 8 && /[A-Z]/.test(password) && /[a-z]/.test(password) && /[0-9]/.test(password) };
  if (score === 4) return { score, label: "Good", color: "#10B981", valid: true };
  return { score, label: "Strong", color: "#14B8A6", valid: true };
}

export default function PasswordStrengthMeter({ password }) {
  const { score, label, color } = evaluatePasswordStrength(password);
  if (!password) return null;

  return (
    <div className="space-y-1.5 mt-1.5">
      <div className="grid grid-cols-5 gap-1">
        {[1, 2, 3, 4, 5].map((lvl) => (
          <div
            key={lvl}
            className="h-1.5 rounded-full transition-colors"
            style={{ background: score >= lvl ? color : "rgba(255,255,255,0.12)" }}
          />
        ))}
      </div>
      <div className="flex items-center justify-between text-[11px]">
        <span style={{ color: "rgba(203,213,225,0.7)" }}>
          Use 8+ chars with uppercase, lowercase &amp; number
        </span>
        <span className="font-semibold" style={{ color }}>{label}</span>
      </div>
    </div>
  );
}
