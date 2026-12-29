const test = require('node:test');
const assert = require('node:assert/strict');
const { User, LandlordUser } = require('../src/models');
const { getLandlordProfile, updateLandlordProfile } = require('../src/controllers/landlord.controller');

function createMockRes() {
  return {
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
  };
}

test('getLandlordProfile: returns 200 with full CCCD fields when landlordProfile exists', async () => {
  const origFindOne = User.findOne;
  try {
    User.findOne = async () => ({
      id: 12,
      email: 'chutro@gmail.com',
      full_name: 'Nguyễn Văn A',
      phone_number: '0987654321',
      avatar_url: null,
      role: 'LANDLORD',
      status: 'ACTIVE',
      landlordProfile: {
        phone_number: '0987654321',
        contact_address: '123 Lý Thường Kiệt',
        identity_card_number: '001202001234',
        cccd_full_name: 'NGUYỄN VĂN A',
        date_of_birth: '15/08/1990',
        gender: 'Nam',
        place_of_origin: 'Nam Định',
        place_of_residence: 'Quận 1, TP.HCM',
        issue_date: '10/05/2021',
        issue_place: 'Cục Cảnh sát QLHC về TTXH',
      },
    });

    const res = createMockRes();
    let nextErr = null;
    await getLandlordProfile({ user: { id: 12 } }, res, (err) => { nextErr = err; });

    assert.equal(nextErr, null);
    assert.equal(res.statusCode, 200);
    assert.equal(res.body.success, true);
    assert.equal(res.body.data.landlordProfile.identity_card_number, '001202001234');
    assert.equal(res.body.data.landlordProfile.cccd_full_name, 'NGUYỄN VĂN A');
  } finally {
    User.findOne = origFindOne;
  }
});

test('getLandlordProfile: returns 200 safely when landlordProfile is null', async () => {
  const origFindOne = User.findOne;
  try {
    User.findOne = async () => ({
      id: 12,
      email: 'chutro@gmail.com',
      full_name: 'Chủ Trọ Demo',
      phone_number: '0987654321',
      avatar_url: null,
      role: 'LANDLORD',
      status: 'ACTIVE',
      landlordProfile: null,
    });

    const res = createMockRes();
    let nextErr = null;
    await getLandlordProfile({ user: { id: 12 } }, res, (err) => { nextErr = err; });

    assert.equal(nextErr, null);
    assert.equal(res.statusCode, 200);
    assert.equal(res.body.success, true);
    assert.equal(res.body.data.landlordProfile, null);
  } finally {
    User.findOne = origFindOne;
  }
});

test('rescheduleAppointment: allows LANDLORD to reschedule own appointment and sets CONFIRMED', async () => {
  const { Appointment, Room, Notification } = require('../src/models');
  const { sequelize } = require('../src/config/database');
  const { rescheduleAppointment } = require('../src/controllers/appointment.controller');

  const origTx = sequelize.transaction;
  const origFindOne = Appointment.findOne;
  const origFindRoom = Room.findByPk;
  const origNotifCreate = Notification.create;
  let saved = false;
  let callCount = 0;

  try {
    Notification.create = async () => ({ id: 1 });
    sequelize.transaction = async () => ({
      LOCK: { UPDATE: 'UPDATE' },
      finished: false,
      commit: async () => {},
      rollback: async () => {},
    });
    const futureDate = (daysAhead) => new Date(Date.now() + daysAhead * 86_400_000).toISOString().slice(0, 10);
    const initialDate = futureDate(25);
    const rescheduledDate = futureDate(30);

    const fakeAppt = {
      id: 99,
      room_id: 10,
      student_id: 5,
      landlord_id: 12,
      status: 'PENDING',
      appointment_date: initialDate,
      start_time: '09:00:00',
      end_time: '10:00:00',
      save: async () => { saved = true; },
    };
    Appointment.findOne = async () => (++callCount === 1 ? fakeAppt : null);
    Room.findByPk = async () => ({ id: 10 });

    const res = createMockRes();
    await rescheduleAppointment(
      {
        user: { id: 12, role: 'LANDLORD' },
        params: { id: '99' },
        body: { appointment_date: rescheduledDate, start_time: '14:00', end_time: '15:00', landlord_note: 'Đổi sang chiều' },
      },
      res,
      (err) => { throw err; }
    );

    assert.equal(res.statusCode, 200);
    assert.equal(res.body.success, true);
    assert.equal(saved, true);
    assert.equal(fakeAppt.status, 'CONFIRMED');
    assert.equal(fakeAppt.appointment_date, rescheduledDate);
  } finally {
    sequelize.transaction = origTx;
    Appointment.findOne = origFindOne;
    Room.findByPk = origFindRoom;
    Notification.create = origNotifCreate;
  }
});

test('updateLandlordProfile: saves bank account fields on LandlordUser', async () => {
  const { sequelize } = require('../src/config/database');
  const origTx = sequelize.transaction;
  const origUserFindOne = User.findOne;
  const origLandlordFindOne = LandlordUser.findOne;
  let savedProfile = null;
  let committed = false;

  try {
    sequelize.transaction = async () => ({
      finished: false,
      async commit() { this.finished = true; committed = true; },
      async rollback() { this.finished = true; },
    });
    const landlord = {
      id: 12,
      full_name: 'Chủ Trọ Demo',
      phone_number: '0987654321',
      avatar_url: null,
      async save() {},
      toJSON() { return { id: this.id, full_name: this.full_name, phone_number: this.phone_number }; },
    };
    const profile = {
      user_id: 12,
      contact_address: 'Q1',
      bank_name: null,
      bank_account_number: null,
      bank_account_holder: null,
      async save() { savedProfile = { ...this }; },
    };
    User.findOne = async () => landlord;
    LandlordUser.findOne = async () => profile;

    const req = {
      user: { id: 12 },
      body: {
        bank_name: 'BIDV - Chi nhánh Hà Thành',
        bank_account_number: '12210000123456',
        bank_account_holder: 'HOANG THI ANH TUYET',
      },
    };
    const res = createMockRes();
    await updateLandlordProfile(req, res, (err) => { throw err; });

    assert.equal(res.statusCode, 200);
    assert.equal(committed, true);
    assert.equal(savedProfile.bank_name, 'BIDV - Chi nhánh Hà Thành');
    assert.equal(savedProfile.bank_account_number, '12210000123456');
    assert.equal(savedProfile.bank_account_holder, 'HOANG THI ANH TUYET');
    assert.equal(res.body.data.bank_name, 'BIDV - Chi nhánh Hà Thành');
  } finally {
    sequelize.transaction = origTx;
    User.findOne = origUserFindOne;
    LandlordUser.findOne = origLandlordFindOne;
  }
});
