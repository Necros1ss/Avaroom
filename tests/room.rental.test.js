const test = require('node:test');
const assert = require('node:assert/strict');

const { sequelize } = require('../src/config/database');
const { Room, Appointment, Notification, RoomTenant, Review } = require('../src/models');
const { markAppointmentRented } = require('../src/controllers/landlord.controller');
const { getRentedRooms } = require('../src/controllers/student.controller');
const { createRoommatePost } = require('../src/controllers/roommate.controller');
const { getRoomReviews, createStudentReview } = require('../src/controllers/review.controller');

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

const createFakeTx = () => ({
  LOCK: { UPDATE: 'UPDATE' },
  finished: false,
  committed: false,
  rolledBack: false,
  async commit() { this.finished = true; this.committed = true; },
  async rollback() { this.finished = true; this.rolledBack = true; },
});

test('markAppointmentRented: marks COMPLETED, RENTED, creates ACTIVE RoomTenant and notifies student', async () => {
  const orig = {
    tx: sequelize.transaction,
    apptFindOne: Appointment.findOne,
    roomFindOne: Room.findOne,
    tenantFindOne: RoomTenant.findOne,
    tenantCreate: RoomTenant.create,
    notifCreate: Notification.create,
  };
  const fakeTx = createFakeTx();
  let capturedNotif = null;
  let createdTenant = null;

  try {
    sequelize.transaction = async () => fakeTx;
    const appt = { id: 50, room_id: 10, student_id: 101, landlord_id: 20, status: 'CONFIRMED', save: async () => {} };
    const room = { id: 10, landlord_id: 20, title: 'Phòng 101', room_type: 'PRIVATE_ROOM', room_status: 'AVAILABLE', save: async () => {} };
    Appointment.findOne = async () => appt;
    Room.findOne = async () => room;
    RoomTenant.findOne = async () => null;
    RoomTenant.create = async (data) => {
      createdTenant = { id: 900, ...data };
      return createdTenant;
    };
    Notification.create = async (payload) => {
      capturedNotif = payload;
      return { id: 1, ...payload };
    };

    const req = { user: { id: 20 }, params: { id: '50' } };
    const res = createMockRes();
    await markAppointmentRented(req, res, (err) => { throw err; });
    await new Promise((r) => setImmediate(r));

    assert.equal(res.statusCode, 200);
    assert.equal(res.body.success, true);
    assert.equal(appt.status, 'COMPLETED');
    assert.equal(room.room_status, 'RENTED');
    assert.equal(createdTenant.student_id, 101);
    assert.equal(createdTenant.status, 'ACTIVE');
    assert.equal(fakeTx.committed, true);
    assert.equal(capturedNotif?.user_id, 101);
  } finally {
    sequelize.transaction = orig.tx;
    Appointment.findOne = orig.apptFindOne;
    Room.findOne = orig.roomFindOne;
    RoomTenant.findOne = orig.tenantFindOne;
    RoomTenant.create = orig.tenantCreate;
    Notification.create = orig.notifCreate;
  }
});

test('markAppointmentRented: returns 409 Conflict if another student is ACTIVE in a private room', async () => {
  const orig = {
    tx: sequelize.transaction,
    apptFindOne: Appointment.findOne,
    roomFindOne: Room.findOne,
    tenantFindOne: RoomTenant.findOne,
  };
  const fakeTx = createFakeTx();

  try {
    sequelize.transaction = async () => fakeTx;
    Appointment.findOne = async () => ({ id: 51, room_id: 10, student_id: 102, landlord_id: 20, status: 'CONFIRMED' });
    Room.findOne = async () => ({ id: 10, landlord_id: 20, title: 'Phòng 101', room_type: 'PRIVATE_ROOM', room_status: 'RENTED' });
    RoomTenant.findOne = async () => ({ id: 900, room_id: 10, student_id: 101, status: 'ACTIVE' });

    const req = { user: { id: 20 }, params: { id: '51' } };
    const res = createMockRes();
    await markAppointmentRented(req, res, (err) => { throw err; });

    assert.equal(res.statusCode, 409);
    assert.equal(res.body.success, false);
    assert.equal(fakeTx.rolledBack, true);
  } finally {
    sequelize.transaction = orig.tx;
    Appointment.findOne = orig.apptFindOne;
    Room.findOne = orig.roomFindOne;
    RoomTenant.findOne = orig.tenantFindOne;
  }
});

test('getRentedRooms: returns active rented rooms formatted for app', async () => {
  const origFindAll = RoomTenant.findAll;
  try {
    const rentedAt = new Date('2026-12-01T00:00:00Z');
    RoomTenant.findAll = async () => [
      {
        rented_at: rentedAt,
        room: {
          id: 10,
          title: 'Phòng 101',
          street_address: '12 Lê Lợi',
          ward: 'Bến Nghé',
          district: 'Quận 1',
          province: 'TP.HCM',
          price: '3500000',
          room_status: 'RENTED',
          images: [{ image_url: '/uploads/rooms/a.jpg', is_cover: true, display_order: 0 }],
        },
      },
    ];

    const req = { user: { id: 101 } };
    const res = createMockRes();
    await getRentedRooms(req, res, (err) => { throw err; });

    assert.equal(res.statusCode, 200);
    assert.equal(res.body.success, true);
    assert.equal(res.body.data.length, 1);
    assert.equal(res.body.data[0].id, 10);
    assert.equal(res.body.data[0].price, 3500000);
    assert.equal(res.body.data[0].room_status, 'RENTED');
    assert.equal(res.body.data[0].rented_at, rentedAt);
  } finally {
    RoomTenant.findAll = origFindAll;
  }
});

test('createRoommatePost: returns 403 when student is not an ACTIVE tenant of the room', async () => {
  const orig = {
    tx: sequelize.transaction,
    roomFindByPk: Room.findByPk,
    tenantFindOne: RoomTenant.findOne,
  };
  const fakeTx = createFakeTx();

  try {
    sequelize.transaction = async () => fakeTx;
    Room.findByPk = async () => ({ id: 10, title: 'Phòng 101', room_status: 'RENTED' });
    RoomTenant.findOne = async () => null;

    const req = { user: { id: 102 }, body: { room_id: 10, price_per_person: 1800000 } };
    const res = createMockRes();
    await createRoommatePost(req, res, (err) => { throw err; });

    assert.equal(res.statusCode, 403);
    assert.equal(res.body.success, false);
    assert.equal(fakeTx.rolledBack, true);
  } finally {
    sequelize.transaction = orig.tx;
    Room.findByPk = orig.roomFindByPk;
    RoomTenant.findOne = orig.tenantFindOne;
  }
});

test('getRoomReviews & createStudentReview: computes can_review and enforces tenant/COMPLETED check', async () => {
  const orig = {
    reviewFindAll: Review.findAll,
    roomFindByPk: Room.findByPk,
    tenantFindOne: RoomTenant.findOne,
    apptFindOne: Appointment.findOne,
  };

  try {
    Review.findAll = async () => [];
    Room.findByPk = async () => ({ id: 10, landlord_id: 20, title: 'Phòng 101' });

    // Case 1: Active tenant -> can_review = true
    RoomTenant.findOne = async () => ({ id: 1 });
    Appointment.findOne = async () => null;
    const resCan = createMockRes();
    await getRoomReviews({ params: { id: '10' }, query: {}, user: { id: 101 } }, resCan, (err) => { throw err; });
    assert.equal(resCan.statusCode, 200);
    assert.equal(resCan.body.data.can_review, true);

    // Case 2: Neither tenant nor COMPLETED appointment -> can_review = false & createStudentReview 403
    RoomTenant.findOne = async () => null;
    Appointment.findOne = async () => null;
    const resCannot = createMockRes();
    await getRoomReviews({ params: { id: '10' }, query: {}, user: { id: 102 } }, resCannot, (err) => { throw err; });
    assert.equal(resCannot.body.data.can_review, false);

    const resPost = createMockRes();
    await createStudentReview({ user: { id: 102 }, body: { room_id: 10, rating: 5, comment: 'Ok' } }, resPost, (err) => { throw err; });
    assert.equal(resPost.statusCode, 403);
  } finally {
    Review.findAll = orig.reviewFindAll;
    Room.findByPk = orig.roomFindByPk;
    RoomTenant.findOne = orig.tenantFindOne;
    Appointment.findOne = orig.apptFindOne;
  }
});
