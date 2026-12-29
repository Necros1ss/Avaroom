const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');

const { sequelize } = require('../src/config/database');
const {
  User,
  Room,
  RoomImage,
  Appointment,
  RoommatePost,
  RefreshToken,
  Report,
  Conversation,
} = require('../src/models');
const { createRoom, isOwnedRoomUploadUrl, deleteLocalUploadFiles } = require('../src/controllers/room.controller');
const { createAppointment } = require('../src/controllers/appointment.controller');
const { uploadChatMedia, createOrGetConversation } = require('../src/controllers/chat.controller');
const { refreshToken, forgotPassword } = require('../src/controllers/auth.controller');
const { parseFrontCCCD, parseBackCCCD } = require('../src/services/ocr.service');
const adminController = require('../src/controllers/admin.controller');
const { listActiveRoommatePosts } = require('../src/controllers/roommate.controller');

const createMockRes = () => ({
  statusCode: 200,
  body: null,
  status(code) {
    this.statusCode = code;
    return this;
  },
  json(payload) {
    this.body = payload;
    return this;
  },
});

test('chat uploadChatMedia: rejects spoofed HTML XSS even with image/png mimetype and saves valid PNG with UUID', async () => {
  const xssRes = createMockRes();
  await uploadChatMedia(
    {
      userId: 10,
      file: {
        originalname: 'evil.html',
        mimetype: 'image/png',
        buffer: Buffer.from('<html><script>alert(1)</script></html>'),
      },
    },
    xssRes,
    (e) => { throw e; }
  );
  assert.equal(xssRes.statusCode, 400);

  const validPng = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0, 0, 0]);
  const okRes = createMockRes();
  await uploadChatMedia(
    {
      userId: 10,
      file: {
        originalname: 'trick.html',
        mimetype: 'text/html',
        buffer: validPng,
      },
    },
    okRes,
    (e) => { throw e; }
  );
  assert.equal(okRes.statusCode, 201);
  assert.match(okRes.body.data.url, /^\/api\/chat\/media\/chat_[0-9a-f-]{36}\.png$/);

  const filename = path.basename(okRes.body.data.url);
  const savedAbs = path.join(__dirname, '..', 'uploads', 'chat', filename);
  assert.equal(fs.existsSync(savedAbs), true);
  await fs.promises.unlink(savedAbs).catch(() => {});
});

test('chat createOrGetConversation: blocks context-less student scraping with 403', async () => {
  const orig = {
    userFindByPk: User.findByPk,
    convFindOne: Conversation.findOne,
    apptFindOne: Appointment.findOne,
    postFindOne: RoommatePost.findOne,
  };
  try {
    User.findByPk = async () => ({ id: 22, full_name: 'SV B', role: 'STUDENT', status: 'ACTIVE' });
    Conversation.findOne = async () => null;
    Appointment.findOne = async () => null;
    RoommatePost.findOne = async () => null;

    const res = createMockRes();
    await createOrGetConversation(
      { userId: 11, user: { role: 'STUDENT' }, body: { recipient_id: 22 } },
      res,
      (e) => { throw e; }
    );
    assert.equal(res.statusCode, 403);
  } finally {
    User.findByPk = orig.userFindByPk;
    Conversation.findOne = orig.convFindOne;
    Appointment.findOne = orig.apptFindOne;
    RoommatePost.findOne = orig.postFindOne;
  }
});

test('room createRoom: defaults to PENDING and blocks foreign /uploads/rooms/ URLs (403); deleteLocalUploadFiles skips foreign files', async () => {
  const orig = {
    tx: sequelize.transaction,
    roomCreate: Room.create,
    imgBulkCreate: RoomImage.bulkCreate,
    imgCount: RoomImage.count,
  };
  let createdPayload = null;
  try {
    // 1. Foreign upload URL blocked
    const res403 = createMockRes();
    await createRoom(
      {
        user: { id: 10 },
        body: {
          title: 'Phong B',
          price: 3000000,
          district: 'Thủ Đức',
          street_address: '12 Võ Văn Ngân',
          image_urls: ['/uploads/rooms/room_999_secret.jpg'],
        },
      },
      res403,
      (e) => { throw e; }
    );
    assert.equal(res403.statusCode, 403);
    assert.equal(isOwnedRoomUploadUrl('/uploads/rooms/room_999_a.jpg', 10), false);
    assert.equal(isOwnedRoomUploadUrl('/uploads/rooms/room_10_a.jpg', 10), true);

    // 2. Own room created as PENDING (never auto-APPROVED)
    sequelize.transaction = async () => ({
      finished: false,
      commit: async function () { this.finished = true; },
      rollback: async function () { this.finished = true; },
    });
    Room.create = async (payload) => {
      createdPayload = payload;
      return { id: 55, ...payload };
    };
    RoomImage.bulkCreate = async () => [];
    const res201 = createMockRes();
    await createRoom(
      {
        user: { id: 10 },
        body: {
          title: 'Phong A',
          price: 3000000,
          district: 'Thủ Đức',
          street_address: '12 Võ Văn Ngân',
          image_urls: ['/uploads/rooms/room_10_ok.jpg'],
        },
      },
      res201,
      (e) => { throw e; }
    );
    assert.equal(res201.statusCode, 201);
    assert.equal(createdPayload.approval_status, 'PENDING');

    // 3. deleteLocalUploadFiles never deletes a file owned by another landlord
    const foreignFile = path.join(__dirname, '..', 'uploads', 'rooms', 'room_999_protected.jpg');
    await fs.promises.mkdir(path.dirname(foreignFile), { recursive: true });
    await fs.promises.writeFile(foreignFile, 'keep');
    RoomImage.count = async () => 0;
    await deleteLocalUploadFiles(['/uploads/rooms/room_999_protected.jpg'], 10);
    assert.equal(fs.existsSync(foreignFile), true);
    await fs.promises.unlink(foreignFile).catch(() => {});
  } finally {
    sequelize.transaction = orig.tx;
    Room.create = orig.roomCreate;
    RoomImage.bulkCreate = orig.imgBulkCreate;
    RoomImage.count = orig.imgCount;
  }
});

test('createAppointment: rejects booking on unapproved (PENDING/REJECTED) room with 400', async () => {
  const orig = { tx: sequelize.transaction, roomFindByPk: Room.findByPk };
  try {
    sequelize.transaction = async () => ({
      LOCK: { UPDATE: 'UPDATE' },
      finished: false,
      commit: async function () { this.finished = true; },
      rollback: async function () { this.finished = true; },
    });
    Room.findByPk = async () => ({
      id: 10,
      landlord_id: 22,
      room_status: 'AVAILABLE',
      approval_status: 'REJECTED',
    });

    const futureDate = new Date(Date.now() + 5 * 86_400_000).toISOString().slice(0, 10);
    const res = createMockRes();
    await createAppointment(
      { user: { id: 11 }, body: { room_id: 10, appointment_date: futureDate, start_time: '09:00', end_time: '10:00' } },
      res,
      (e) => { throw e; }
    );
    assert.equal(res.statusCode, 400);
  } finally {
    sequelize.transaction = orig.tx;
    Room.findByPk = orig.roomFindByPk;
  }
});

test('OCR CCCD strictness: rejects random 12 digits + bare date without CCCD context', () => {
  const front = parseFrontCCCD('123456789012\nNGUYEN VAN A');
  const back = parseBackCCCD('01/01/2020');
  assert.equal(front.id_card_number, null);
  assert.equal(back.issue_date, null);
});

test('auth refreshToken: reuse of revoked token revokes all user sessions (401); INACTIVE landlord can refresh (200)', async () => {
  const orig = {
    tx: sequelize.transaction,
    rtFindOne: RefreshToken.findOne,
    rtUpdate: RefreshToken.update,
    rtCreate: RefreshToken.create,
    userIncrement: User.increment,
  };
  try {
    sequelize.transaction = async () => ({
      LOCK: { UPDATE: 'UPDATE' },
      finished: false,
      commit: async function () { this.finished = true; },
      rollback: async function () { this.finished = true; },
    });

    // 1. Reuse detection
    let revokedAllForUser = null;
    let incrementedVersion = false;
    let disconnectedRoom = null;
    RefreshToken.findOne = async () => ({
      id: 1,
      user_id: 42,
      is_revoked: true,
      expires_at: new Date(Date.now() + 3600_000),
      user: { id: 42, role: 'STUDENT', status: 'ACTIVE' },
    });
    RefreshToken.update = async (_vals, opts) => {
      revokedAllForUser = opts.where.user_id;
      return [2];
    };
    User.increment = async () => { incrementedVersion = true; };

    const resReuse = createMockRes();
    await refreshToken(
      {
        body: { refresh_token: 'reused-raw-token' },
        headers: {},
        app: { get: () => ({ in: (r) => ({ disconnectSockets: () => { disconnectedRoom = r; } }) }) },
      },
      resReuse,
      (e) => { throw e; }
    );
    assert.equal(resReuse.statusCode, 401);
    assert.equal(revokedAllForUser, 42);
    assert.equal(incrementedVersion, true);
    assert.equal(disconnectedRoom, 'user_42');

    // 2. INACTIVE landlord allowed to refresh during eKYC
    RefreshToken.findOne = async () => ({
      id: 2,
      user_id: 77,
      is_revoked: false,
      expires_at: new Date(Date.now() + 3600_000),
      async update() {},
      user: {
        id: 77,
        role: 'LANDLORD',
        status: 'INACTIVE',
        generateAccessToken: () => 'new-access-jwt',
      },
    });
    RefreshToken.create = async () => ({ id: 3 });

    const resPendingLandlord = createMockRes();
    await refreshToken(
      { body: { refresh_token: 'valid-landlord-token' }, headers: {} },
      resPendingLandlord,
      (e) => { throw e; }
    );
    assert.equal(resPendingLandlord.statusCode, 200);
    assert.equal(resPendingLandlord.body.data.access_token, 'new-access-jwt');
  } finally {
    sequelize.transaction = orig.tx;
    RefreshToken.findOne = orig.rtFindOne;
    RefreshToken.update = orig.rtUpdate;
    RefreshToken.create = orig.rtCreate;
    User.increment = orig.userIncrement;
  }
});

test('auth forgotPassword: returns generic 200 for unknown email (no 404 enumeration)', async () => {
  const origFindOne = User.findOne;
  try {
    User.findOne = async () => null;
    const res = createMockRes();
    await forgotPassword({ body: { email: 'nonexistent@example.com' } }, res, (e) => { throw e; });
    assert.equal(res.statusCode, 200);
    assert.equal(res.body.success, true);
  } finally {
    User.findOne = origFindOne;
  }
});

test('admin controller: searches street_address, writes audit trail, returns report target_type/target_id, and kicks socket on ban', async () => {
  const orig = {
    tx: sequelize.transaction,
    roomFindAndCount: Room.findAndCountAll,
    roomFindByPk: Room.findByPk,
    roomUpdate: Room.update,
    reportFindAndCount: Report.findAndCountAll,
    reportFindByPk: Report.findByPk,
    userFindByPk: User.findByPk,
    rtUpdate: RefreshToken.update,
  };
  try {
    sequelize.transaction = async () => ({
      finished: false,
      async commit() { this.finished = true; },
      async rollback() { this.finished = true; },
    });
    Room.update = async () => [1];
    // 1. getRooms search uses street_address (not address_detail)
    let capturedWhere = null;
    Room.findAndCountAll = async ({ where }) => {
      capturedWhere = where;
      return { count: 0, rows: [] };
    };
    const roomsRes = createMockRes();
    await adminController.getRooms({ query: { search: 'Thu Duc' } }, roomsRes, (e) => { throw e; });
    assert.equal(roomsRes.statusCode, 200);
    const orKey = Object.getOwnPropertySymbols(capturedWhere)[0];
    const searchCols = capturedWhere[orKey].map((cond) => Object.keys(cond)[0]);
    assert.equal(searchCols.includes('street_address'), true);
    assert.equal(searchCols.includes('address_detail'), false);

    // 2. rejectRoom records moderated_by, moderated_at, rejection_reason
    let rejectPatch = null;
    Room.findByPk = async () => ({
      id: 15,
      async update(p) { rejectPatch = p; },
    });
    const rejRes = createMockRes();
    await adminController.rejectRoom(
      { userId: 99, params: { id: '15' }, body: { rejection_reason: 'Ảnh mờ' } },
      rejRes,
      (e) => { throw e; }
    );
    assert.equal(rejRes.statusCode, 200);
    assert.equal(rejectPatch.approval_status, 'REJECTED');
    assert.equal(rejectPatch.moderated_by, 99);
    assert.equal(rejectPatch.rejection_reason, 'Ảnh mờ');
    assert.ok(rejectPatch.moderated_at instanceof Date);

    // 3. getReports exposes target_type and target_id
    Report.findAndCountAll = async () => ({
      count: 1,
      rows: [{ id: 1, reported_room_id: 42, reported_user_id: 7, reason: 'FAKE_POST', status: 'PENDING' }],
    });
    const repRes = createMockRes();
    await adminController.getReports({ query: {} }, repRes, (e) => { throw e; });
    assert.equal(repRes.body.data[0].target_type, 'ROOM');
    assert.equal(repRes.body.data[0].target_id, 42);

    // 4. updateUserStatus(SUSPENDED) disconnects active Socket.IO room
    let kickedRoom = null;
    User.findByPk = async () => ({
      id: 50,
      status: 'ACTIVE',
      token_version: 1,
      async update() {},
    });
    RefreshToken.update = async () => [1];
    const banRes = createMockRes();
    await adminController.updateUserStatus(
      {
        userId: 1,
        params: { id: '50' },
        body: { status: 'SUSPENDED' },
        app: { get: () => ({ in: (r) => ({ disconnectSockets: () => { kickedRoom = r; } }) }) },
      },
      banRes,
      (e) => { throw e; }
    );
    assert.equal(banRes.statusCode, 200);
    assert.equal(kickedRoom, 'user_50');
  } finally {
    sequelize.transaction = orig.tx;
    Room.findAndCountAll = orig.roomFindAndCount;
    Room.findByPk = orig.roomFindByPk;
    Room.update = orig.roomUpdate;
    Report.findAndCountAll = orig.reportFindAndCount;
    Report.findByPk = orig.reportFindByPk;
    User.findByPk = orig.userFindByPk;
    RefreshToken.update = orig.rtUpdate;
  }
});

test('roommate listActiveRoommatePosts: applies search, gender, and max_price query filters', async () => {
  const origFindAll = RoommatePost.findAll;
  let capturedWhere = null;
  try {
    RoommatePost.findAll = async ({ where }) => {
      capturedWhere = where;
      return [];
    };
    const res = createMockRes();
    await listActiveRoommatePosts(
      { query: { search: 'Thủ Đức', gender: 'FEMALE', max_price: '2500000' } },
      res,
      (e) => { throw e; }
    );
    assert.equal(res.statusCode, 200);
    assert.equal(capturedWhere.status, 'ACTIVE');
    assert.ok(capturedWhere.gender_preference);
    assert.ok(capturedWhere.price_per_person);
    assert.equal(Object.getOwnPropertySymbols(capturedWhere).length, 1);
  } finally {
    RoommatePost.findAll = origFindAll;
  }
});
