-- Lưu quan hệ thuê phòng giữa Sinh viên và Phòng trọ
CREATE TABLE IF NOT EXISTS room_tenants (
    id BIGSERIAL PRIMARY KEY,
    room_id BIGINT NOT NULL REFERENCES rooms(id) ON DELETE CASCADE,
    student_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    rented_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ended_at TIMESTAMPTZ NULL
);

CREATE INDEX IF NOT EXISTS idx_room_tenants_student_status ON room_tenants(student_id, status);
CREATE INDEX IF NOT EXISTS idx_room_tenants_room_status ON room_tenants(room_id, status);
