-- 016: Refresh token grace-window timestamp + normalized unique student_code index
ALTER TABLE refresh_tokens
  ADD COLUMN IF NOT EXISTS revoked_at TIMESTAMPTZ NULL;

DROP INDEX IF EXISTS idx_student_profiles_student_code_unique;

CREATE UNIQUE INDEX IF NOT EXISTS idx_student_profiles_student_code_norm_unique
  ON student_profiles (UPPER(REGEXP_REPLACE(student_code, '\s+', '', 'g')))
  WHERE student_code IS NOT NULL AND BTRIM(student_code) <> '';
