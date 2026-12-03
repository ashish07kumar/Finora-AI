import axios from "axios";

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080",
  timeout: 25000, // 25s timeout prevents infinite loading spinners
});

/**
 * Lightweight single-check (plus one retry on 502/503) for Render Free cold starts.
 * Does NOT run continuous background pings.
 */
export async function checkBackendHealth() {
  try {
    const res = await api.get("/api/health", { timeout: 30000 });
    return res.data?.status === "UP";
  } catch (err) {
    const status = err.response?.status;
    if (status === 502 || status === 503 || err.code === "ECONNABORTED" || !err.response) {
      // Single retry after brief pause for cold start
      await new Promise((r) => setTimeout(r, 2500));
      const retryRes = await api.get("/api/health", { timeout: 30000 });
      return retryRes.data?.status === "UP";
    }
    throw err;
  }
}

export default api;
