-- Thêm thông tin tài khoản nhận cọc cho chủ trọ
ALTER TABLE landlord_profiles
    ADD COLUMN IF NOT EXISTS bank_name VARCHAR(150),
    ADD COLUMN IF NOT EXISTS bank_account_number VARCHAR(50),
    ADD COLUMN IF NOT EXISTS bank_account_holder VARCHAR(150);
