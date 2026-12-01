# Finora AI — AI-Powered Personal Finance Management Platform

> **Track Smart. Spend Wisely. Grow Confidently.**

A production-quality full-stack AI personal finance management application built with **Java 21**, **Spring Boot**, **Spring Security (JWT)**, **Neon PostgreSQL**, **React.js**, **Vite**, **Tailwind CSS**, and **Google Gemini AI**.

**Developer:** Ashish Kumar ([2309kumarashish@gmail.com](mailto:2309kumarashish@gmail.com)) • [GitHub](https://github.com/ashish07kumar)

---

## Key Features

- **Authentication & Security**: User registration, `SecureRandom` 6-digit Email OTP verification (10-min expiry, 5-attempt cap, 60s resend cooldown), JWT Bearer authentication, strict per-user ownership checks across expenses, goals, budgets, and AI conversations.
- **Financial Dashboard**: 6 financial overview metrics (Income, Current Month Spent, Remaining Balance, Estimated Savings, Savings Rate, Financial Health Score), Donut category breakdown, Monthly overview chart, 50-30-20 budget utilization, and recent transactions.
- **Gemini-Powered AI Insights**: Anonymized financial analysis (never sending names, emails, passwords, OTPs, or JWTs), structured observations/recommendations/action plans, explicit user consent gate, 15-minute per-user caching, bounded retries with exponential backoff, automatic Flash model fallback (`gemini-2.5-flash` → `gemini-2.0-flash`), and explicitly labeled rule-based fallback.
- **AI Financial Copilot**: Multi-turn conversational assistant with PostgreSQL-backed conversation history, suggested financial prompts, rename/delete/copy/retry actions, prompt-injection defense, and financial advice disclaimer.
- **Transactions, Analytics, Budget Planner & What-If Simulator**: Search, date/category/amount filters, sorting, pagination, CSV export, statistical expense anomaly detection (leave-one-out category baseline), month-end forecasting, interactive What-If simulator, and upgraded PDF monthly reports.
- **Light & Dark Themes**: Persistent light/dark fintech workspace with collapsible desktop sidebar and mobile navigation drawer.

---

## Technology Stack

- **Backend**: Java 21, Spring Boot 3.5.x, Spring Security, JJWT 0.12.7, Spring Data JPA, Hibernate, Spring `RestClient`, Gmail SMTP, Maven
- **Frontend**: React 19, Vite 8, Tailwind CSS 4, React Router 7, Axios, Recharts, jsPDF + jspdf-autotable
- **Database**: Neon PostgreSQL

---

## Database Schema & Pending Migrations

- Core tables: `users`, `expenses`, `budgets`, `goal`
- AI Copilot tables: `ai_conversations`, `ai_messages`
- SQL migration scripts (run manually after review):
  - `backend/moneyhad/src/main/resources/db/migration_reconcile_duplicate_budgets.sql` — Preview, backup (`budgets_backup_20261130`), reconcile duplicate `budgets` rows keeping `MAX(id)`, and add `uk_budgets_email` unique constraint.
  - `backend/moneyhad/src/main/resources/db/migration_ai_conversations.sql` — Non-destructive creation of `ai_conversations` and `ai_messages` tables + indexes.
- `backend/moneyhad/src/main/resources/db/migration_otp_and_token_version.sql` — Non-destructive creation of `otp_verifications` table + `users.token_version` column for PostgreSQL OTP storage and JWT invalidation on password reset.

---

## Environment Variables

Copy `.env.example` to `.env.local` (never commit `.env.local`):

| Variable | Required | Default | Description |
|---|---|---|---|
| `SPRING_DATASOURCE_URL` | Yes | — | Neon PostgreSQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | Yes | — | Database username |
| `SPRING_DATASOURCE_PASSWORD` | Yes | — | Database password |
| `APP_JWT_SECRET` | Recommended | Dev fallback | 256-bit hex secret |
| `APP_FRONTEND_ORIGIN` | No | `http://localhost:5173` | Allowed CORS origin |
| `SPRING_MAIL_USERNAME` | Local SMTP | — | Gmail address (when `EMAIL_PROVIDER=smtp`) |
| `SPRING_MAIL_PASSWORD` | Local SMTP | — | Gmail App Password |
| `EMAIL_PROVIDER` | No | `smtp` | `smtp` (local) or `brevo` (Render HTTPS REST API) |
| `BREVO_API_KEY` | Production | — | Brevo transactional API key (when `EMAIL_PROVIDER=brevo`) |
| `BREVO_SENDER_EMAIL` | Production | — | Verified sender email in Brevo |
| `BREVO_SENDER_NAME` | No | `Finora AI` | Sender display name |
| `GEMINI_API_KEY` | For Gemini AI | `""` (fallback) | Google AI Studio API key |
| `GEMINI_MODEL` | No | `gemini-2.5-flash` | Gemini Flash text model |
| `VITE_API_BASE_URL` | No | `http://localhost:8080` | Backend API base URL |

---

## API Endpoints

- **Auth**: `POST /api/auth/register`, `POST /api/auth/verify-otp`, `POST /api/auth/resend-otp`, `POST /api/auth/login`, `POST /api/auth/forgot-password`, `POST /api/auth/verify-reset-otp`, `POST /api/auth/reset-password`
- **Dashboard & AI Insights**: `GET /api/dashboard`, `GET /api/dashboard/suggestion`, `GET /api/dashboard/insights`, `GET /api/dashboard/ai-insights`
- **AI Copilot**: `POST /api/ai/chat`, `GET /api/ai/conversations`, `POST /api/ai/conversations`, `GET /api/ai/conversations/{id}/messages`, `PATCH /api/ai/conversations/{id}`, `DELETE /api/ai/conversations/{id}`, `POST /api/ai/refresh`
- **Intelligence**: `GET /api/intelligence/overview` (alerts, statistical anomalies, forecasts, health score breakdown)
- **Expenses**: `GET /api/expense/all`, `POST /api/expense/add`, `PUT /api/expense/update/{id}`, `DELETE /api/expense/delete/{id}`, `GET /api/expense/analytics`, `GET /api/expense/monthly-report`
- **Budget & Goals**: `GET /api/budget/plan`, `POST /api/budget/generate`, `GET /api/budget/generate` (idempotent), `GET /api/goal`, `POST /api/goal/save`, `DELETE /api/goal`
- **Profile**: `GET /api/user/profile`, `PUT /api/user/profile`

---

## Windows Startup Instructions

### One-Time Local Credential Setup
1. Open `.env.local` in the project root (created from `.env.example`, excluded from Git via `.gitignore`).
2. Fill in your actual values for:
   - `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` (Neon PostgreSQL)
   - `APP_JWT_SECRET` (strong 32+ character secret)
   - `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` (Gmail App Password for OTP)
   - `GEMINI_API_KEY` (Google AI Studio API key)
   - `GEMINI_MODEL` (`gemini-2.5-flash`)

> **Render Deployment Compatibility:** `application.properties` reads standard `${VAR_NAME}` placeholders, so Render's `render.yaml` environment variables work unchanged without `.env.local`.

### Backend (port `8080`)
After the one-time `.env.local` setup, start the backend from any new PowerShell window with a single command:
```powershell
# Load .env.local, validate config (values hidden), and start Spring Boot
.\start-backend.ps1

# Optional: Also test PostgreSQL DNS & TCP connectivity before starting
.\start-backend.ps1 -CheckDb

# Optional: Validate .env.local and DB connectivity without starting the server
.\start-backend.ps1 -CheckDb -CheckOnly
```

### Frontend (port `5173`)
```powershell
cd frontend\moneyhad-frontend
npm install
npm run dev
```

---

## Testing & Verification

```powershell
# Backend unit & controller tests
cd backend\moneyhad
.\mvnw.cmd test -Dtest="BudgetServiceTest,GeminiServiceTest,AiInsightsServiceTest,DashboardControllerTest,ExpenseServiceTest,AiChatServiceTest,FinancialIntelligenceServiceTest"

# Frontend lint & production build
cd frontend\moneyhad-frontend
npm run lint
npm run build
```

---

## Credits
Developed by **Ashish Kumar** ([2309kumarashish@gmail.com](mailto:2309kumarashish@gmail.com) • [github.com/ashish07kumar](https://github.com/ashish07kumar)) as **Finora AI** (originally created as the Ashish Kumar / MoneyHad Finance Tracker project). Preserves all original open-source dependencies and contributor attributions.
