export default function FinoraLogo({ size = 38 }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 64 64"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
      className="flex-shrink-0"
    >
      <defs>
        <linearGradient id="finoraLogoGrad" x1="0" y1="0" x2="64" y2="64" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#6366F1" />
          <stop offset="55%" stopColor="#8B5CF6" />
          <stop offset="100%" stopColor="#14B8A6" />
        </linearGradient>
      </defs>
      <rect width="64" height="64" rx="16" fill="url(#finoraLogoGrad)" />
      <rect x="14" y="36" width="7" height="14" rx="2.5" fill="white" fillOpacity="0.7" />
      <rect x="25" y="28" width="7" height="22" rx="2.5" fill="white" fillOpacity="0.88" />
      <rect x="36" y="19" width="7" height="31" rx="2.5" fill="white" />
      <path d="M15 31L26 23L35 26L48 14" stroke="#A7F3D0" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" />
      <path d="M49 9L50.8 13.2L55 15L50.8 16.8L49 21L47.2 16.8L43 15L47.2 13.2L49 9Z" fill="#FFFFFF" />
    </svg>
  );
}
