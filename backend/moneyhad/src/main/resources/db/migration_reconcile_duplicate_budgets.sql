-- ============================================================================
-- Safe PostgreSQL Migration: Reconcile Duplicate `budgets` Records
-- Target DB: Neon PostgreSQL (table: budgets)
-- IMPORTANT: Does NOT touch `users`, `expenses`, or `goal` tables.
-- Run each step manually in Neon SQL Editor or psql after reviewing preview output.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- STEP 1: PREVIEW (Read-Only) — Inspect duplicate budget rows before any change
-- ----------------------------------------------------------------------------
SELECT
    email,
    COUNT(*) AS total_rows,
    MIN(id)  AS oldest_id,
    MAX(id)  AS latest_id_to_keep
FROM budgets
GROUP BY email
HAVING COUNT(*) > 1
ORDER BY total_rows DESC;

-- Preview exact rows that would be deleted (everything except MAX(id) per email)
SELECT b.id, b.email, b.needs_budget, b.wants_budget, b.savings_target
FROM budgets b
WHERE b.id NOT IN (
    SELECT MAX(id)
    FROM budgets
    GROUP BY email
)
ORDER BY b.email, b.id;

-- ----------------------------------------------------------------------------
-- STEP 2: BACKUP — Create a full snapshot of `budgets` before modifying anything
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS budgets_backup_20261130 AS
SELECT * FROM budgets;

-- Verify backup row count matches original row count
SELECT
    (SELECT COUNT(*) FROM budgets) AS current_count,
    (SELECT COUNT(*) FROM budgets_backup_20261130) AS backup_count;

-- ----------------------------------------------------------------------------
-- STEP 3: RECONCILE DUPLICATES & ADD UNIQUENESS CONSTRAINT (Atomic Transaction)
-- ----------------------------------------------------------------------------
BEGIN;

-- Delete only older duplicate rows, keeping the latest row (MAX(id)) per email
DELETE FROM budgets b
USING (
    SELECT email, MAX(id) AS keep_id
    FROM budgets
    GROUP BY email
) latest
WHERE b.email = latest.email
  AND b.id < latest.keep_id;

-- Verify zero duplicates remain
SELECT email, COUNT(*) AS cnt
FROM budgets
GROUP BY email
HAVING COUNT(*) > 1;

-- Add unique constraint so one budget per user is enforced at the DB level
ALTER TABLE budgets
    ADD CONSTRAINT uk_budgets_email UNIQUE (email);

-- Review results above; if everything looks right, run COMMIT; otherwise ROLLBACK;
COMMIT;
