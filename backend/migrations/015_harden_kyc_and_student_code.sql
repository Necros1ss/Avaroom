-- 015: Lưu lý do từ chối eKYC chủ trọ & ràng buộc duy nhất MSSV
ALTER TABLE landlord_profiles
  ADD COLUMN IF NOT EXISTS kyc_rejection_reason TEXT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS idx_student_profiles_student_code_unique
  ON student_profiles (student_code)
  WHERE student_code IS NOT NULL;
