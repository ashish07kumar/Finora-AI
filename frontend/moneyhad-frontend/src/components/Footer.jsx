import FinoraLogo from "./FinoraLogo";

export default function Footer({ compact = false }) {
  const year = new Date().getFullYear();

  return (
    <footer
      className={`w-full border-t transition-colors ${compact ? "py-4 px-4 sm:px-8" : "py-5 px-4 sm:px-8"}`}
      style={{
        borderColor: "var(--border-color)",
        background: "var(--bg-card)",
        color: "var(--text-secondary)",
      }}
    >
      <div className="max-w-[1400px] mx-auto space-y-3">
        {/* Top Row */}
        <div className="flex items-center justify-between gap-4">
          <div className="flex items-center gap-3 min-w-0">
            <FinoraLogo size={28} />
            <div className="min-w-0">
              <p className="text-sm font-bold tracking-tight leading-tight" style={{ color: "var(--text-primary)" }}>
                Finora AI
              </p>
              <p className="text-xs leading-tight mt-0.5" style={{ color: "var(--text-secondary)" }}>
                Your money. Your future.
              </p>
            </div>
          </div>

          {/* Minimal Icon Links */}
          <div className="flex items-center gap-4 flex-shrink-0">
            <a
              href="mailto:2309kumarashish@gmail.com"
              title="Email: 2309kumarashish@gmail.com"
              aria-label="Email Ashish Kumar"
              className="p-1.5 transition-all duration-200 hover:text-indigo-500 hover:-translate-y-0.5 focus:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500 rounded"
              style={{ color: "var(--text-secondary)" }}
            >
              <svg className="w-[18px] h-[18px]" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={1.8}>
                <path strokeLinecap="round" strokeLinejoin="round" d="M3 8l7.89 5.26a2 2 0 002.22 0L21 8M5 19h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z" />
              </svg>
            </a>

            <a
              href="https://github.com/ashish07kumar"
              target="_blank"
              rel="noopener noreferrer"
              title="GitHub: github.com/ashish07kumar"
              aria-label="Ashish Kumar GitHub Profile"
              className="p-1.5 transition-all duration-200 hover:text-indigo-500 hover:-translate-y-0.5 focus:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500 rounded"
              style={{ color: "var(--text-secondary)" }}
            >
              <svg className="w-[18px] h-[18px]" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                <path fillRule="evenodd" clipRule="evenodd" d="M12 2C6.477 2 2 6.484 2 12.017c0 4.425 2.865 8.18 6.839 9.504.5.092.682-.217.682-.483 0-.237-.008-.868-.013-1.703-2.782.605-3.369-1.343-3.369-1.343-.454-1.158-1.11-1.466-1.11-1.466-.908-.62.069-.608.069-.608 1.003.07 1.53 1.032 1.53 1.032.892 1.53 2.341 1.088 2.91.832.092-.647.35-1.088.636-1.338-2.22-.253-4.555-1.113-4.555-4.951 0-1.093.39-1.988 1.029-2.688-.103-.253-.446-1.272.098-2.65 0 0 .84-.27 2.75 1.026A9.564 9.564 0 0112 6.844c.85.004 1.705.115 2.504.337 1.909-1.296 2.747-1.027 2.747-1.027.546 1.379.202 2.398.1 2.651.64.7 1.028 1.595 1.028 2.688 0 3.848-2.339 4.695-4.566 4.943.359.309.678.92.678 1.855 0 1.338-.012 2.419-.012 2.747 0 .268.18.58.688.482A10.019 10.019 0 0022 12.017C22 6.484 17.522 2 12 2z" />
              </svg>
            </a>
          </div>
        </div>

        {/* Subtle Section Divider */}
        <div className="border-t" style={{ borderColor: "var(--border-color)" }} />

        {/* Bottom Row */}
        <div className="flex flex-col sm:flex-row items-center justify-between gap-2 text-xs">
          <p>© {year} Finora AI. All rights reserved.</p>
          <p>
            Designed &amp; developed by{" "}
            <span className="font-medium" style={{ color: "var(--text-primary)" }}>
              Ashish Kumar
            </span>
            .
          </p>
        </div>
      </div>
    </footer>
  );
}
