// Real PostgreSQL Integration Test Suite (NO Sequelize/pg mocks)
process.env.NODE_ENV = 'test';
process.env.DB_HOST = process.env.TEST_DB_HOST || process.env.DB_HOST || '127.0.0.1';
process.env.DB_PORT = process.env.TEST_DB_PORT || process.env.DB_PORT || '5432';
process.env.DB_NAME = process.env.TEST_DB_NAME || process.env.DB_NAME || 'avaroom_test';
process.env.DB_USER = process.env.TEST_DB_USER || process.env.DB_USER || 'postgres';
process.env.DB_PASSWORD = process.env.TEST_DB_PASSWORD || process.env.DB_PASSWORD || 'postgres';
process.env.JWT_SECRET = process.env.JWT_SECRET || 'integration-test-jwt-secret-64-chars-minimum-value-for-testing-123456';
process.env.JWT_REFRESH_SECRET = process.env.JWT_REFRESH_SECRET || 'integration-test-refresh-secret-64-chars-minimum-value-123456';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const jwt = require('jsonwebtoken');
const bcrypt = require('bcryptjs');
const { Client } = require('pg');
const request = require('supertest');

const { runAllMigrations } = require('../../scripts/run_migrations');
const { sequelize } = require('../../src/config/database');
const models = require('../../src/models');
const app = require('../../src/app');

const {
  User,
  StudentUser,
  LandlordUser,
  Room,
  Appointment,
  RefreshToken,
  RoommatePost,
} = models;

const futureDate = (daysAhead = 20) => {
  const d = new Date(Date.now() + daysAhead * 86_400_000);
  return d.toISOString().slice(0, 10);
};

const signAccess = (user) =>
  jwt.sign(
    { id: user.id, email: user.email, role: user.role, v: user.token_version ?? 0 },
    process.env.JWT_SECRET,
    { expiresIn: '1h' }
  );

const signRefresh = (user) =>
  jwt.sign(
    { id: user.id, email: user.email, role: user.role, v: user.token_version ?? 0 },
    process.env.JWT_REFRESH_SECRET,
    { expiresIn: '7d' }
  );

const hashToken = (token) => crypto.createHash('sha256').update(token).digest('hex');

const VALID_PNG_BYTES = Buffer.from(
  '89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c4890000000a49444154789c63000100000500010d0a2db40000000049454e44ae426082',
  'hex'
);

const createdDiskFiles = [];
let appliedMigrations = [];
let adminUser;
let landlordA;
let landlordB;
let pendingLandlord;
let student1;
let student2;
let adminToken;
let landlordAToken;
let landlordBToken;
let student1Token;
let student2Token;

test.before(async () => {
  const pgClient = new Client({
    host: process.env.DB_HOST,
    port: Number(process.env.DB_PORT),
    user: process.env.DB_USER,
    password: process.env.DB_PASSWORD,
    database: process.env.DB_NAME,
  });
  await pgClient.connect();
  try {
    await pgClient.query('DROP SCHEMA IF EXISTS public CASCADE; CREATE SCHEMA public;');
    appliedMigrations = await runAllMigrations(pgClient);
  } finally {
    await pgClient.end();
  }

  await sequelize.authenticate();

  const passwordHash = await bcrypt.hash('TestPass123!', 4);

  adminUser = await User.create({
    email: 'admin.it@avaroom.test',
    password_hash: passwordHash,
    full_name: 'Admin IT',
    phone_number: '0900000001',
    role: 'ADMIN',
    status: 'ACTIVE',
  });

  landlordA = await User.create({
    email: 'landlord.a@avaroom.test',
    password_hash: passwordHash,
    full_name: 'Landlord A',
    phone_number: '0900000002',
    role: 'LANDLORD',
    status: 'ACTIVE',
  });
  await LandlordUser.create({ user_id: landlordA.id });

  landlordB = await User.create({
    email: 'landlord.b@avaroom.test',
    password_hash: passwordHash,
    full_name: 'Landlord B',
    phone_number: '0900000003',
    role: 'LANDLORD',
    status: 'ACTIVE',
  });
  await LandlordUser.create({ user_id: landlordB.id });

  pendingLandlord = await User.create({
    email: 'landlord.pending@avaroom.test',
    password_hash: passwordHash,
    full_name: 'Landlord Pending',
    phone_number: '0900000004',
    role: 'LANDLORD',
    status: 'INACTIVE',
  });
  const kycDir = path.resolve(__dirname, '../../uploads/kyc');
  fs.mkdirSync(kycDir, { recursive: true });
  const kycFrontName = `kyc_it_${pendingLandlord.id}_front.png`;
  const kycFrontAbs = path.join(kycDir, kycFrontName);
  fs.writeFileSync(kycFrontAbs, VALID_PNG_BYTES);
  createdDiskFiles.push(kycFrontAbs);
  await LandlordUser.create({
    user_id: pendingLandlord.id,
    identity_card_number: '001204012345',
    identity_card_front: kycFrontName,
  });

  student1 = await User.create({
    email: 'student1@avaroom.test',
    password_hash: passwordHash,
    full_name: 'Student One',
    phone_number: '0911111111',
    role: 'STUDENT',
    status: 'ACTIVE',
  });
  await StudentUser.create({ user_id: student1.id, student_code: 'SV20260001', is_edu_verified: true });

  student2 = await User.create({
    email: 'student2@avaroom.test',
    password_hash: passwordHash,
    full_name: 'Student Two',
    phone_number: '0922222222',
    role: 'STUDENT',
    status: 'ACTIVE',
  });
  await StudentUser.create({ user_id: student2.id, is_edu_verified: false });

  adminToken = signAccess(adminUser);
  landlordAToken = signAccess(landlordA);
  landlordBToken = signAccess(landlordB);
  student1Token = signAccess(student1);
  student2Token = signAccess(student2);
});

test.after(async () => {
  for (const filePath of createdDiskFiles) {
    try {
      if (fs.existsSync(filePath)) fs.unlinkSync(filePath);
    } catch (_) {
      // ignore cleanup error
    }
  }
  await new Promise((resolve) => app.io.close(resolve));
  await sequelize.close();
});

test('1. Migration & Healthcheck: all SQL migrations apply on clean DB and /api/health returns 200', async () => {
  assert.ok(appliedMigrations.length >= 16, `Expected >= 16 migrations, got ${appliedMigrations.length}`);
  const res = await request(app).get('/api/health');
  assert.equal(res.status, 200);
  assert.equal(res.body.success, true);
  assert.equal(res.body.database, 'up');
});

test('2. Room Moderation & Booking Guard: PENDING blocked -> APPROVED bookable -> REJECTED blocked', async () => {
  const createRes = await request(app)
    .post('/api/rooms')
    .set('Authorization', `Bearer ${landlordAToken}`)
    .send({
      title: 'Phòng Trọ Integration Moderation',
      description: 'Phòng sạch đẹp gần trường',
      price: 3500000,
      area_sqm: 24,
      district: 'Cầu Giấy',
      street_address: '123 Xuân Thủy, Cầu Giấy',
      room_type: 'PRIVATE_ROOM',
      max_occupants: 2,
    });
  assert.equal(createRes.status, 201, JSON.stringify(createRes.body));
  const roomId = createRes.body.data.id;
  assert.equal(createRes.body.data.approval_status, 'PENDING');

  // Public list must NOT show PENDING room
  const publicListBefore = await request(app).get('/api/rooms?search=Integration+Moderation');
  assert.equal(publicListBefore.status, 200);
  const roomsBefore = Array.isArray(publicListBefore.body.data)
    ? publicListBefore.body.data
    : (publicListBefore.body.data?.rooms || []);
  assert.equal(roomsBefore.some((r) => Number(r.id) === Number(roomId)), false);

  // Student booking on PENDING room must be blocked
  const bookPending = await request(app)
    .post('/api/student/appointments')
    .set('Authorization', `Bearer ${student1Token}`)
    .send({ room_id: roomId, appointment_date: futureDate(15), start_time: '09:00' });
  assert.equal(bookPending.status, 400);

  // Admin approves room -> records moderated_by & moderated_at
  const approveRes = await request(app)
    .patch(`/api/admin/rooms/${roomId}/approve`)
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(approveRes.status, 200);

  const approvedRow = await Room.findByPk(roomId);
  assert.equal(approvedRow.approval_status, 'APPROVED');
  assert.equal(Number(approvedRow.moderated_by), Number(adminUser.id));
  assert.ok(approvedRow.moderated_at instanceof Date);

  // Public list now returns approved room
  const publicListAfter = await request(app).get('/api/rooms?search=Integration+Moderation');
  assert.equal(publicListAfter.status, 200);
  const roomsAfter = Array.isArray(publicListAfter.body.data)
    ? publicListAfter.body.data
    : (publicListAfter.body.data?.rooms || []);
  assert.equal(roomsAfter.some((r) => Number(r.id) === Number(roomId)), true);

  // Student can now book approved room
  const bookApproved = await request(app)
    .post('/api/student/appointments')
    .set('Authorization', `Bearer ${student1Token}`)
    .send({ room_id: roomId, appointment_date: futureDate(16), start_time: '10:00' });
  assert.equal(bookApproved.status, 201, JSON.stringify(bookApproved.body));

  // Admin rejects room -> subsequent booking is blocked
  const rejectRes = await request(app)
    .patch(`/api/admin/rooms/${roomId}/reject`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ rejection_reason: 'Ảnh không rõ nét' });
  assert.equal(rejectRes.status, 200);

  const rejectedRow = await Room.findByPk(roomId);
  assert.equal(rejectedRow.approval_status, 'REJECTED');
  assert.equal(rejectedRow.rejection_reason, 'Ảnh không rõ nét');

  const bookRejected = await request(app)
    .post('/api/student/appointments')
    .set('Authorization', `Bearer ${student2Token}`)
    .send({ room_id: roomId, appointment_date: futureDate(17), start_time: '14:00' });
  assert.equal(bookRejected.status, 400);
});

test('3. Concurrency FOR UPDATE: parallel booking & parallel mark-rented each yield 1 success + 1 409', async () => {
  const room = await Room.create({
    landlord_id: landlordA.id,
    title: 'Phòng Concurrency Lock Test',
    price: 4000000,
    area_sqm: 25,
    district: 'Đống Đa',
    street_address: '45 Chùa Bộc',
    room_type: 'PRIVATE_ROOM',
    room_status: 'AVAILABLE',
    approval_status: 'APPROVED',
    max_occupants: 1,
  });

  // 3a. Concurrent bookings for exact same slot -> 1x 201, 1x 409
  const slotDate = futureDate(22);
  const [b1, b2] = await Promise.all([
    request(app)
      .post('/api/student/appointments')
      .set('Authorization', `Bearer ${student1Token}`)
      .send({ room_id: room.id, appointment_date: slotDate, start_time: '15:00' }),
    request(app)
      .post('/api/student/appointments')
      .set('Authorization', `Bearer ${student2Token}`)
      .send({ room_id: room.id, appointment_date: slotDate, start_time: '15:00' }),
  ]);
  const bookingStatuses = [b1.status, b2.status].sort((a, b) => a - b);
  assert.deepEqual(bookingStatuses, [201, 409], `Expected [201, 409], got ${JSON.stringify(bookingStatuses)}`);

  // 3b. Concurrent mark-rented for two CONFIRMED appointments on the same PRIVATE_ROOM -> 1x 200, 1x 409
  const appt1 = await Appointment.create({
    student_id: student1.id,
    landlord_id: landlordA.id,
    room_id: room.id,
    appointment_date: futureDate(23),
    start_time: '09:00',
    end_time: '10:00',
    status: 'CONFIRMED',
  });
  const appt2 = await Appointment.create({
    student_id: student2.id,
    landlord_id: landlordA.id,
    room_id: room.id,
    appointment_date: futureDate(23),
    start_time: '11:00',
    end_time: '12:00',
    status: 'CONFIRMED',
  });

  const [r1, r2] = await Promise.all([
    request(app)
      .patch(`/api/landlord/appointments/${appt1.id}/mark-rented`)
      .set('Authorization', `Bearer ${landlordAToken}`),
    request(app)
      .patch(`/api/landlord/appointments/${appt2.id}/mark-rented`)
      .set('Authorization', `Bearer ${landlordAToken}`),
  ]);
  const rentedStatuses = [r1.status, r2.status].sort((a, b) => a - b);
  assert.deepEqual(rentedStatuses, [200, 409], `Expected [200, 409], got ${JSON.stringify(rentedStatuses)}`);
});

test('4. eKYC Flow & Unique Student Code constraint on real PostgreSQL', async () => {
  // Pending landlord is INACTIVE and appears in admin eKYC queue
  const queueRes = await request(app)
    .get('/api/admin/ekyc?status=pending')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(queueRes.status, 200);
  assert.equal(
    queueRes.body.data.landlords.some((l) => Number(l.user_id) === Number(pendingLandlord.id)),
    true
  );

  // Admin can fetch private KYC image with nosniff header; unauthenticated is rejected
  const unauthImg = await request(app).get(`/api/admin/kyc/${pendingLandlord.id}/image/front`);
  assert.equal(unauthImg.status, 401);

  const authImg = await request(app)
    .get(`/api/admin/kyc/${pendingLandlord.id}/image/front`)
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(authImg.status, 200);
  assert.equal(authImg.headers['x-content-type-options'], 'nosniff');

  // Approve landlord eKYC -> user transitions INACTIVE -> ACTIVE
  const approveRes = await request(app)
    .patch(`/api/admin/ekyc/landlord/${pendingLandlord.id}/approve`)
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(approveRes.status, 200);

  const updatedPending = await User.findByPk(pendingLandlord.id);
  assert.equal(updatedPending.status, 'ACTIVE');

  // Unique partial index on student_users(student_code) rejects duplicate MSSV at PostgreSQL level
  await assert.rejects(
    () => StudentUser.update({ student_code: 'SV20260001' }, { where: { user_id: student2.id } }),
    (err) => err.name === 'SequelizeUniqueConstraintError' || err.parent?.code === '23505'
  );
});

test('5. Security Regression Suite: privacy, XSS upload, foreign unlink, ban/reuse revocation, admin search & roommate filter', async () => {
  const roomA = await Room.create({
    landlord_id: landlordA.id,
    title: 'Phòng Security Regression',
    price: 3000000,
    area_sqm: 20,
    district: 'Hai Bà Trưng',
    street_address: '88 Bạch Mai Unique Street',
    room_type: 'SHARED_ROOM',
    room_status: 'AVAILABLE',
    approval_status: 'APPROVED',
    max_occupants: 2,
  });

  // 5a. POST /api/chat/conversations must NOT leak phone_number
  const convRes = await request(app)
    .post('/api/chat/conversations')
    .set('Authorization', `Bearer ${student1Token}`)
    .send({ recipient_id: landlordA.id, room_id: roomA.id });
  assert.ok([200, 201].includes(convRes.status), JSON.stringify(convRes.body));
  const convPayload = JSON.stringify(convRes.body.data);
  assert.equal(convPayload.includes('0900000002'), false, 'Landlord phone_number leaked in chat response');
  assert.equal(convPayload.includes('phone_number'), false, 'phone_number key should not be present in chat response');

  // 5b. Spoofed .html upload with image/png Content-Type -> rejected 400
  const xssRes = await request(app)
    .post('/api/chat/upload-media')
    .set('Authorization', `Bearer ${student1Token}`)
    .attach('file', Buffer.from('<script>alert(1)</script>'), {
      filename: 'evil.html',
      contentType: 'image/png',
    });
  assert.equal(xssRes.status, 400);

  // 5c. Landlord B cannot attach Landlord A's room image URL
  const roomsUploadDir = path.resolve(__dirname, '../../uploads/rooms');
  fs.mkdirSync(roomsUploadDir, { recursive: true });
  const landlordAFileName = `room_${landlordA.id}_it_owner_check.png`;
  const landlordAFileAbs = path.join(roomsUploadDir, landlordAFileName);
  fs.writeFileSync(landlordAFileAbs, VALID_PNG_BYTES);
  createdDiskFiles.push(landlordAFileAbs);

  const foreignImgRes = await request(app)
    .post('/api/rooms')
    .set('Authorization', `Bearer ${landlordBToken}`)
    .send({
      title: 'Phòng Trộm Ảnh',
      price: 2500000,
      area_sqm: 18,
      district: 'Ba Đình',
      street_address: '12 Kim Mã',
      image_urls: [`/uploads/rooms/${landlordAFileName}`],
    });
  assert.equal(foreignImgRes.status, 403);
  assert.equal(fs.existsSync(landlordAFileAbs), true, 'Landlord A image must remain on disk');

  // 5d. Admin ban user invalidates old access token; refresh token reuse revokes entire chain
  const victim = await User.create({
    email: 'victim.ban@avaroom.test',
    password_hash: await bcrypt.hash('TestPass123!', 4),
    full_name: 'Victim User',
    phone_number: '0933333333',
    role: 'STUDENT',
    status: 'ACTIVE',
  });
  const victimAccess = signAccess(victim);
  const rt1 = signRefresh(victim);
  await RefreshToken.create({
    user_id: victim.id,
    token: hashToken(rt1),
    expires_at: new Date(Date.now() + 7 * 86_400_000),
    is_revoked: false,
  });

  // Rotate rt1 -> rt2
  const rotateRes = await request(app)
    .post('/api/auth/refresh-token')
    .send({ refresh_token: rt1 });
  assert.equal(rotateRes.status, 200, JSON.stringify(rotateRes.body));
  const rt2 = rotateRes.body.data.refresh_token;
  assert.ok(rt2 && rt2 !== rt1);

  // Age rt1.revoked_at past the 10s concurrent-tab grace window, then replay -> 401 + revokes rt2
  await RefreshToken.update(
    { revoked_at: new Date(Date.now() - 20_000) },
    { where: { token: hashToken(rt1) } }
  );
  const replayRes = await request(app)
    .post('/api/auth/refresh-token')
    .send({ refresh_token: rt1 });
  assert.equal(replayRes.status, 401);

  const rt2AfterReplay = await request(app)
    .post('/api/auth/refresh-token')
    .send({ refresh_token: rt2 });
  assert.equal(rt2AfterReplay.status, 401);

  // Admin bans victim -> old access token rejected (401 or 403)
  const banRes = await request(app)
    .patch(`/api/admin/users/${victim.id}/status`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ status: 'SUSPENDED' });
  assert.equal(banRes.status, 200);

  const meAfterBan = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${victimAccess}`);
  assert.ok([401, 403].includes(meAfterBan.status));

  // 5e. GET /api/admin/rooms?search=... queries street_address cleanly (200, no 500)
  const adminSearchRes = await request(app)
    .get('/api/admin/rooms?search=Bach+Mai+Unique')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(adminSearchRes.status, 200);
  // Match exact accented street_address
  const adminSearchAccented = await request(app)
    .get(`/api/admin/rooms?search=${encodeURIComponent('Bạch Mai Unique')}`)
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(adminSearchAccented.status, 200);
  assert.equal(adminSearchAccented.body.data.some((r) => Number(r.id) === Number(roomA.id)), true);

  // 5f. GET /api/student/roommate-posts?gender=FEMALE&max_price=2000000 filters accurately
  await RoommatePost.create({
    author_id: student1.id,
    room_id: roomA.id,
    title: 'Tìm bạn nữ ở ghép giá rẻ',
    description: 'Sạch sẽ, yên tĩnh, gần trường',
    price_per_person: 1500000,
    needed_count: 1,
    gender_preference: 'FEMALE',
    status: 'ACTIVE',
  });
  await RoommatePost.create({
    author_id: student2.id,
    room_id: roomA.id,
    title: 'Tìm bạn nam phòng đắt',
    description: 'Phòng rộng full nội thất',
    price_per_person: 3200000,
    needed_count: 1,
    gender_preference: 'MALE',
    status: 'ACTIVE',
  });

  const rmFilterRes = await request(app)
    .get('/api/student/roommate-posts?gender=FEMALE&max_price=2000000')
    .set('Authorization', `Bearer ${student1Token}`);
  assert.equal(rmFilterRes.status, 200);
  assert.equal(rmFilterRes.body.data.length, 1);
  assert.equal(rmFilterRes.body.data[0].gender_preference, 'FEMALE');
});

test('6. Final Hardening: updateRoom re-queues moderation, refresh grace window, ban hides rooms, and migration idempotency', async () => {
  // 6a. Migration runner is idempotent on 2nd consecutive run (skips all applied files)
  const pgClient = new Client({
    host: process.env.DB_HOST,
    port: Number(process.env.DB_PORT),
    user: process.env.DB_USER,
    password: process.env.DB_PASSWORD,
    database: process.env.DB_NAME,
  });
  await pgClient.connect();
  try {
    const secondRun = await runAllMigrations(pgClient);
    assert.equal(secondRun.length, 0);
    assert.ok(secondRun.skippedCount >= 17);
  } finally {
    await pgClient.end();
  }

  // 6b. PUT /api/rooms/:id: status-only toggle keeps APPROVED; content edit resets to PENDING
  const modRoom = await Room.create({
    landlord_id: landlordA.id,
    title: 'Phòng Sạch Đã Duyệt',
    description: 'Nội dung ban đầu',
    price: 3200000,
    area_sqm: 22,
    district: 'Cầu Giấy',
    street_address: '10 Duy Tân',
    room_type: 'PRIVATE_ROOM',
    room_status: 'AVAILABLE',
    approval_status: 'APPROVED',
    max_occupants: 2,
  });

  const statusOnlyRes = await request(app)
    .put(`/api/rooms/${modRoom.id}`)
    .set('Authorization', `Bearer ${landlordAToken}`)
    .send({ room_status: 'RENTED' });
  assert.equal(statusOnlyRes.status, 200);
  assert.equal(statusOnlyRes.body.data.approval_status, 'APPROVED');

  const contentEditRes = await request(app)
    .put(`/api/rooms/${modRoom.id}`)
    .set('Authorization', `Bearer ${landlordAToken}`)
    .send({ title: 'Phòng Sửa Nội Dung Lừa Đảo', room_status: 'AVAILABLE' });
  assert.equal(contentEditRes.status, 200);
  assert.equal(contentEditRes.body.data.approval_status, 'PENDING');

  // 6c. Concurrent refresh within 10s grace window does NOT revoke the newly rotated token
  const graceUser = await User.create({
    email: 'grace.refresh@avaroom.test',
    password_hash: await bcrypt.hash('TestPass123!', 4),
    full_name: 'Grace User',
    phone_number: '0944444444',
    role: 'STUDENT',
    status: 'ACTIVE',
  });
  const rtInitial = signRefresh(graceUser);
  await RefreshToken.create({
    user_id: graceUser.id,
    token: hashToken(rtInitial),
    expires_at: new Date(Date.now() + 7 * 86_400_000),
    is_revoked: false,
  });

  const [rf1, rf2] = await Promise.all([
    request(app).post('/api/auth/refresh-token').send({ refresh_token: rtInitial }),
    request(app).post('/api/auth/refresh-token').send({ refresh_token: rtInitial }),
  ]);
  const statuses = [rf1.status, rf2.status].sort((a, b) => a - b);
  assert.deepEqual(statuses, [200, 401]);
  const winner = rf1.status === 200 ? rf1 : rf2;
  const rtNew = winner.body.data.refresh_token;

  const followUp = await request(app).post('/api/auth/refresh-token').send({ refresh_token: rtNew });
  assert.equal(followUp.status, 200, 'Newly rotated token must survive a concurrent-tab retry within grace window');

  // 6d. Admin ban landlord auto-hides rooms + GET /api/admin/rooms has no bogus target_type
  const bannedLandlord = await User.create({
    email: 'ban.landlord@avaroom.test',
    password_hash: await bcrypt.hash('TestPass123!', 4),
    full_name: 'Bad Landlord',
    phone_number: '0955555555',
    role: 'LANDLORD',
    status: 'ACTIVE',
  });
  const badRoom = await Room.create({
    landlord_id: bannedLandlord.id,
    title: 'Phòng Chủ Trọ Bị Ban',
    price: 2800000,
    area_sqm: 20,
    district: 'Quận 1',
    street_address: '99 Lê Lợi',
    room_type: 'PRIVATE_ROOM',
    room_status: 'AVAILABLE',
    approval_status: 'APPROVED',
    max_occupants: 2,
  });

  const adminRoomsRes = await request(app)
    .get('/api/admin/rooms')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(adminRoomsRes.status, 200);
  assert.equal('target_type' in (adminRoomsRes.body.data[0] || {}), false);

  const banLandlordRes = await request(app)
    .patch(`/api/admin/users/${bannedLandlord.id}/status`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ status: 'SUSPENDED' });
  assert.equal(banLandlordRes.status, 200);

  const reloadedBadRoom = await Room.findByPk(badRoom.id);
  assert.equal(reloadedBadRoom.room_status, 'HIDDEN');

  // 6e. Admin stats endpoint executes consolidated SQL cleanly
  const statsRes = await request(app)
    .get('/api/admin/stats?range=7d')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(statsRes.status, 200);
  assert.equal(statsRes.body.data.charts.trend.length, 7);
});
