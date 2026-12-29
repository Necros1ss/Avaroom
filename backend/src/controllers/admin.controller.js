const fs = require('fs');
const path = require('path');
const { Op, fn, col, literal } = require('sequelize');
const { PRIVATE_KYC_DIR } = require('./id.controller');
const {
  User,
  Room,
  RoomImage,
  LandlordUser,
  StudentUser,
  Report,
  Appointment,
  RoomTenant,
  RoommatePost,
  Review,
  RefreshToken,
} = require('../models');
const { sequelize } = require('../config/database');

// 1. Dashboard stats (consolidated into 5 queries to avoid saturating the 10-conn pool)
exports.getStats = async (req, res, next) => {
  try {
    const range = req.query.range || '7d';
    const now = new Date();
    let since = null;
    if (range === '7d') since = new Date(now.getTime() - 7 * 86400000);
    else if (range === '30d') since = new Date(now.getTime() - 30 * 86400000);
    else if (range === 'month') since = new Date(now.getFullYear(), now.getMonth(), 1);

    const trendDays = range === '30d' ? 14 : 7;
    const vnDateFmt = new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Asia/Ho_Chi_Minh',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    });
    const trendDates = [];
    for (let i = trendDays - 1; i >= 0; i--) {
      const d = new Date(now.getTime() - i * 86400000);
      const iso = vnDateFmt.format(d); // YYYY-MM-DD in Asia/Ho_Chi_Minh
      const [, mm, dd] = iso.split('-');
      trendDates.push({ key: iso, label: `${Number(dd)}/${Number(mm)}` });
    }
    const trendStartDate = trendDates[0].key;

    const [
      [summaryRow],
      topDistrictsRaw,
      topRoomsRaw,
      trendRows,
      recentActivityRaw,
    ] = await Promise.all([
      sequelize.query(
        `SELECT
          (SELECT COUNT(*)::int FROM users) AS total_users,
          (SELECT COUNT(*) FILTER (WHERE status = 'ACTIVE')::int FROM users) AS active_users,
          (SELECT COUNT(*) FILTER (WHERE status = 'SUSPENDED')::int FROM users) AS suspended_users,
          (SELECT COUNT(*) FILTER (WHERE :since::timestamptz IS NULL OR created_at >= :since::timestamptz)::int FROM users) AS new_users,
          (SELECT COUNT(*) FILTER (WHERE role = 'STUDENT')::int FROM users) AS student_users,
          (SELECT COUNT(*) FILTER (WHERE role = 'LANDLORD')::int FROM users) AS landlord_users,
          (SELECT COUNT(*)::int FROM rooms) AS total_rooms,
          (SELECT COUNT(*) FILTER (WHERE approval_status = 'PENDING')::int FROM rooms) AS pending_rooms,
          (SELECT COUNT(*) FILTER (WHERE approval_status = 'APPROVED')::int FROM rooms) AS approved_rooms,
          (SELECT COUNT(*) FILTER (WHERE approval_status = 'REJECTED')::int FROM rooms) AS rejected_rooms,
          (SELECT COUNT(*) FILTER (WHERE :since::timestamptz IS NULL OR created_at >= :since::timestamptz)::int FROM rooms) AS new_rooms,
          (SELECT COUNT(*) FILTER (WHERE room_status = 'AVAILABLE')::int FROM rooms) AS available_rooms,
          (SELECT COUNT(*) FILTER (WHERE room_status = 'RENTED')::int FROM rooms) AS rented_rooms,
          (SELECT COUNT(*) FILTER (WHERE room_status = 'HIDDEN')::int FROM rooms) AS hidden_rooms,
          (SELECT COUNT(*)::int FROM landlord_profiles lp JOIN users u ON u.id = lp.user_id WHERE lp.identity_card_front IS NOT NULL AND u.status = 'INACTIVE') AS pending_landlord_ekyc,
          (SELECT COUNT(*)::int FROM student_profiles WHERE student_card_image IS NOT NULL AND (is_edu_verified IS FALSE OR is_edu_verified IS NULL)) AS pending_student_ekyc,
          (SELECT COUNT(*)::int FROM reports) AS total_reports,
          (SELECT COUNT(*) FILTER (WHERE status IN ('PENDING', 'INVESTIGATING'))::int FROM reports) AS pending_reports,
          (SELECT COUNT(*) FILTER (WHERE :since::timestamptz IS NULL OR created_at >= :since::timestamptz)::int FROM reports) AS new_reports,
          (SELECT COUNT(*) FILTER (WHERE :since::timestamptz IS NULL OR created_at >= :since::timestamptz)::int FROM appointments) AS total_appointments,
          (SELECT COUNT(*) FILTER (WHERE status = 'COMPLETED' AND (:since::timestamptz IS NULL OR created_at >= :since::timestamptz))::int FROM appointments) AS completed_appointments,
          (SELECT COUNT(*) FILTER (WHERE status = 'ACTIVE')::int FROM room_tenants) AS active_tenants,
          (SELECT COUNT(*) FILTER (WHERE status = 'ACTIVE')::int FROM roommate_posts) AS active_roommates,
          (SELECT COUNT(*)::int FROM reviews) AS total_reviews,
          (SELECT AVG(rating) FROM reviews) AS avg_rating`,
        {
          replacements: { since: since ? since.toISOString() : null },
          type: sequelize.QueryTypes.SELECT,
        }
      ),
      Room.findAll({
        attributes: ['district', [fn('COUNT', col('id')), 'count']],
        where: { district: { [Op.ne]: null } },
        group: ['district'],
        order: [[literal('count'), 'DESC']],
        limit: 5,
        raw: true,
      }),
      Room.findAll({
        attributes: [
          'id',
          'title',
          'district',
          'price',
          'room_status',
          'approval_status',
          [literal('(SELECT COUNT(*) FROM appointments WHERE appointments.room_id = "Room".id)'), 'appointmentCount'],
        ],
        order: [[literal('"appointmentCount"'), 'DESC'], ['created_at', 'DESC']],
        limit: 5,
        raw: true,
      }),
      sequelize.query(
        `SELECT 'users' AS kind, TO_CHAR(created_at AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM-DD') AS d, COUNT(*)::int AS c
           FROM users WHERE (created_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date >= :startDate::date GROUP BY d
         UNION ALL
         SELECT 'rooms' AS kind, TO_CHAR(created_at AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM-DD') AS d, COUNT(*)::int AS c
           FROM rooms WHERE (created_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date >= :startDate::date GROUP BY d
         UNION ALL
         SELECT 'appointments' AS kind, TO_CHAR(created_at AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM-DD') AS d, COUNT(*)::int AS c
           FROM appointments WHERE (created_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date >= :startDate::date GROUP BY d`,
        { replacements: { startDate: trendStartDate }, type: sequelize.QueryTypes.SELECT }
      ),
      sequelize.query(
        `SELECT * FROM (
          (SELECT 'user' AS type, full_name || ' (' || role || ') vừa đăng ký' AS text, created_at AS time FROM users ORDER BY created_at DESC LIMIT 3)
          UNION ALL
          (SELECT 'room' AS type, 'Phòng mới: ' || title || ' (' || COALESCE(district, 'TP.HCM') || ')' AS text, created_at AS time FROM rooms ORDER BY created_at DESC LIMIT 3)
          UNION ALL
          (SELECT 'tenant' AS type, 'Chốt thuê phòng #' || room_id || ' thành công' AS text, rented_at AS time FROM room_tenants ORDER BY rented_at DESC LIMIT 2)
          UNION ALL
          (SELECT 'review' AS type, 'Đánh giá mới: ' || rating || ' ★' AS text, created_at AS time FROM reviews ORDER BY created_at DESC LIMIT 2)
          UNION ALL
          (SELECT 'report' AS type, 'Báo cáo mới: ' || COALESCE(reason::text, 'Vi phạm') AS text, created_at AS time FROM reports ORDER BY created_at DESC LIMIT 2)
        ) AS act
        ORDER BY time DESC NULLS LAST
        LIMIT 8`,
        { type: sequelize.QueryTypes.SELECT }
      ),
    ]);

    const s = summaryRow || {};
    const uMap = {};
    const rMap = {};
    const aMap = {};
    for (const row of trendRows) {
      if (row.kind === 'users') uMap[row.d] = row.c;
      else if (row.kind === 'rooms') rMap[row.d] = row.c;
      else if (row.kind === 'appointments') aMap[row.d] = row.c;
    }

    const trend = trendDates.map(({ key, label }) => ({
      date: label,
      users: uMap[key] || 0,
      rooms: rMap[key] || 0,
      appointments: aMap[key] || 0,
    }));

    const totalRooms = Number(s.total_rooms || 0);
    const rentedRooms = Number(s.rented_rooms || 0);
    const totalAppointments = Number(s.total_appointments || 0);
    const completedAppointments = Number(s.completed_appointments || 0);

    res.json({
      success: true,
      data: {
        users: {
          total: Number(s.total_users || 0),
          active: Number(s.active_users || 0),
          suspended: Number(s.suspended_users || 0),
          newCount: Number(s.new_users || 0),
        },
        rooms: {
          total: totalRooms,
          pending: Number(s.pending_rooms || 0),
          approved: Number(s.approved_rooms || 0),
          rejected: Number(s.rejected_rooms || 0),
          newCount: Number(s.new_rooms || 0),
        },
        ekyc: {
          pendingLandlords: Number(s.pending_landlord_ekyc || 0),
          pendingStudents: Number(s.pending_student_ekyc || 0),
        },
        reports: {
          total: Number(s.total_reports || 0),
          pending: Number(s.pending_reports || 0),
          newCount: Number(s.new_reports || 0),
        },
        operations: {
          appointments: {
            total: totalAppointments,
            completed: completedAppointments,
            rate: totalAppointments ? Math.round((completedAppointments / totalAppointments) * 100) : 0,
          },
          tenants: {
            active: Number(s.active_tenants || 0),
            occupancyRate: totalRooms ? Math.round((rentedRooms / totalRooms) * 100) : 0,
          },
          roommates: { active: Number(s.active_roommates || 0) },
          reviews: {
            total: Number(s.total_reviews || 0),
            avgRating: s.avg_rating ? Number(Number(s.avg_rating).toFixed(1)) : 0,
          },
        },
        charts: {
          trend,
          roomStatus: {
            AVAILABLE: Number(s.available_rooms || 0),
            RENTED: rentedRooms,
            PENDING: Number(s.pending_rooms || 0),
            HIDDEN: Number(s.hidden_rooms || 0),
          },
          topDistricts: topDistrictsRaw.map((d) => ({ name: d.district, count: Number(d.count) })),
          userRoles: { STUDENT: Number(s.student_users || 0), LANDLORD: Number(s.landlord_users || 0) },
        },
        recentActivity: recentActivityRaw,
        topRooms: topRoomsRaw.map((r) => ({ ...r, appointmentCount: Number(r.appointmentCount || 0) })),
      },
    });
  } catch (err) {
    next(err);
  }
};

// 2. Rooms moderation
exports.getRooms = async (req, res, next) => {
  try {
    const { status, search, page = 1, limit = 20 } = req.query;
    const where = {};
    if (status && ['PENDING', 'APPROVED', 'REJECTED'].includes(status)) {
      where.approval_status = status;
    }
    if (search) {
      where[Op.or] = [
        { title: { [Op.iLike]: `%${search}%` } },
        { street_address: { [Op.iLike]: `%${search}%` } },
        { district: { [Op.iLike]: `%${search}%` } },
      ];
    }

    const offset = (Number(page) - 1) * Number(limit);
    const { count, rows } = await Room.findAndCountAll({
      where,
      include: [
        {
          model: RoomImage,
          as: 'images',
          attributes: ['id', 'image_url', 'is_cover', 'display_order', 'created_at'],
        },
        {
          model: User,
          as: 'landlord',
          attributes: ['id', 'full_name', 'email', 'phone_number', 'status'],
        },
      ],
      order: [['created_at', 'DESC']],
      limit: Number(limit),
      offset,
      distinct: true,
    });

    res.json({
      success: true,
      data: rows,
      pagination: { total: count, page: Number(page), limit: Number(limit) },
    });
  } catch (err) {
    next(err);
  }
};

exports.approveRoom = async (req, res, next) => {
  try {
    const room = await Room.findByPk(req.params.id);
    if (!room) return res.status(404).json({ success: false, message: 'Không tìm thấy phòng' });

    await room.update({
      approval_status: 'APPROVED',
      moderated_by: req.userId,
      moderated_at: new Date(),
      rejection_reason: null,
    });
    res.json({ success: true, message: 'Đã duyệt tin đăng', data: room });
  } catch (err) {
    next(err);
  }
};

exports.rejectRoom = async (req, res, next) => {
  try {
    const room = await Room.findByPk(req.params.id);
    if (!room) return res.status(404).json({ success: false, message: 'Không tìm thấy phòng' });

    const reason = req.body?.rejection_reason ?? req.body?.reason ?? null;
    await room.update({
      approval_status: 'REJECTED',
      moderated_by: req.userId,
      moderated_at: new Date(),
      rejection_reason: reason ? String(reason).trim() : null,
    });
    res.json({ success: true, message: 'Đã từ chối tin đăng', data: room });
  } catch (err) {
    next(err);
  }
};

// 3. eKYC moderation
exports.getEkycList = async (req, res, next) => {
  try {
    const { status = 'pending' } = req.query;

    const landlordUserWhere = status === 'pending' ? { status: 'INACTIVE' } : {};
    const landlords = await LandlordUser.findAll({
      where: { identity_card_front: { [Op.ne]: null } },
      include: [
        {
          model: User,
          as: 'user',
          where: landlordUserWhere,
          attributes: ['id', 'full_name', 'email', 'phone_number', 'status', 'created_at'],
          required: true,
        },
      ],
      order: [['updated_at', 'DESC']],
    });

    const studentWhere = {
      student_card_image: { [Op.ne]: null },
      ...(status === 'pending'
        ? { [Op.or]: [{ is_edu_verified: false }, { is_edu_verified: null }] }
        : {}),
    };
    const students = await StudentUser.findAll({
      where: studentWhere,
      include: [
        {
          model: User,
          as: 'user',
          attributes: ['id', 'full_name', 'email', 'phone_number', 'status', 'created_at'],
          required: true,
        },
      ],
    });

    res.json({ success: true, data: { landlords, students } });
  } catch (err) {
    next(err);
  }
};

exports.getLandlordKycImage = async (req, res, next) => {
  try {
    const { userId, side } = req.params;
    if (side !== 'front' && side !== 'back') {
      return res.status(400).json({ success: false, message: 'side phải là front hoặc back' });
    }
    const profile = await LandlordUser.findOne({
      where: { user_id: userId },
      attributes: ['identity_card_front', 'identity_card_back'],
    });
    const rawFile = profile ? (side === 'front' ? profile.identity_card_front : profile.identity_card_back) : null;
    if (!rawFile) {
      return res.status(404).json({ success: false, message: 'Không tìm thấy ảnh eKYC' });
    }
    const filename = path.basename(String(rawFile));
    const absPath = path.join(PRIVATE_KYC_DIR, filename);
    if (!fs.existsSync(absPath)) {
      return res.status(404).json({ success: false, message: 'Tệp ảnh eKYC không tồn tại trên máy chủ' });
    }
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Content-Disposition', 'inline');
    return res.sendFile(absPath);
  } catch (err) {
    next(err);
  }
};

exports.approveLandlordEkyc = async (req, res, next) => {
  try {
    const user = await User.findOne({ where: { id: req.params.userId, role: 'LANDLORD' } });
    if (!user) return res.status(404).json({ success: false, message: 'Không tìm thấy chủ trọ' });

    await user.update({ status: 'ACTIVE' });
    await LandlordUser.update(
      { kyc_rejection_reason: null },
      { where: { user_id: user.id } }
    );
    res.json({ success: true, message: 'Đã duyệt eKYC chủ trọ' });
  } catch (err) {
    next(err);
  }
};

exports.rejectLandlordEkyc = async (req, res, next) => {
  try {
    const profile = await LandlordUser.findOne({ where: { user_id: req.params.userId } });
    if (!profile) return res.status(404).json({ success: false, message: 'Không tìm thấy hồ sơ chủ trọ' });

    const oldKycFiles = [profile.identity_card_front, profile.identity_card_back]
      .filter(Boolean)
      .map((f) => path.join(PRIVATE_KYC_DIR, path.basename(String(f))));

    const reason = req.body?.rejection_reason ?? req.body?.reason ?? 'Ảnh CCCD không đạt yêu cầu';
    await profile.update({
      identity_card_front: null,
      identity_card_back: null,
      identity_card_number: null,
      kyc_rejection_reason: String(reason).trim(),
    });
    await User.update(
      { status: 'INACTIVE' },
      { where: { id: req.params.userId, role: 'LANDLORD' } }
    );
    await Promise.all(oldKycFiles.map((p) => fs.promises.unlink(p).catch(() => {})));
    res.json({ success: true, message: 'Đã từ chối eKYC chủ trọ' });
  } catch (err) {
    next(err);
  }
};

exports.approveStudentEkyc = async (req, res, next) => {
  try {
    const profile = await StudentUser.findOne({ where: { user_id: req.params.userId } });
    if (!profile) return res.status(404).json({ success: false, message: 'Không tìm thấy hồ sơ sinh viên' });

    await profile.update({ is_edu_verified: true });
    res.json({ success: true, message: 'Đã duyệt eKYC sinh viên' });
  } catch (err) {
    next(err);
  }
};

exports.rejectStudentEkyc = async (req, res, next) => {
  try {
    const profile = await StudentUser.findOne({ where: { user_id: req.params.userId } });
    if (!profile) return res.status(404).json({ success: false, message: 'Không tìm thấy hồ sơ sinh viên' });

    await profile.update({ is_edu_verified: false, student_card_image: null });
    res.json({ success: true, message: 'Đã từ chối eKYC sinh viên' });
  } catch (err) {
    next(err);
  }
};

// 4. Users management
exports.getUsers = async (req, res, next) => {
  try {
    const { role, status, search, page = 1, limit = 20 } = req.query;
    const where = {};
    if (role && ['STUDENT', 'LANDLORD', 'ADMIN'].includes(role)) where.role = role;
    if (status && ['ACTIVE', 'INACTIVE', 'SUSPENDED', 'DELETED'].includes(status)) where.status = status;
    if (search) {
      where[Op.or] = [
        { full_name: { [Op.iLike]: `%${search}%` } },
        { email: { [Op.iLike]: `%${search}%` } },
        { phone_number: { [Op.iLike]: `%${search}%` } },
      ];
    }

    const offset = (Number(page) - 1) * Number(limit);
    const { count, rows } = await User.findAndCountAll({
      where,
      attributes: ['id', 'full_name', 'email', 'phone_number', 'role', 'status', 'created_at'],
      order: [['created_at', 'DESC']],
      limit: Number(limit),
      offset,
    });

    res.json({
      success: true,
      data: rows,
      pagination: { total: count, page: Number(page), limit: Number(limit) },
    });
  } catch (err) {
    next(err);
  }
};

exports.updateUserStatus = async (req, res, next) => {
  const transaction = await sequelize.transaction();
  try {
    const { status } = req.body;
    if (!['ACTIVE', 'INACTIVE', 'SUSPENDED'].includes(status)) {
      await transaction.rollback();
      return res.status(400).json({ success: false, message: 'Trạng thái không hợp lệ' });
    }
    if (Number(req.params.id) === Number(req.userId)) {
      await transaction.rollback();
      return res.status(400).json({ success: false, message: 'Không thể tự thay đổi trạng thái của chính mình' });
    }

    const user = await User.findByPk(req.params.id, { transaction });
    if (!user) {
      await transaction.rollback();
      return res.status(404).json({ success: false, message: 'Không tìm thấy người dùng' });
    }

    const patch = { status };
    if (status === 'SUSPENDED' || status === 'INACTIVE') {
      patch.token_version = (user.token_version || 0) + 1;
    }
    await user.update(patch, { transaction });
    if (status === 'SUSPENDED' || status === 'INACTIVE') {
      await RefreshToken.update({ is_revoked: true }, { where: { user_id: user.id }, transaction });
    }
    if (status === 'SUSPENDED' && user.role === 'LANDLORD' && Room && typeof Room.update === 'function') {
      await Room.update(
        { room_status: 'HIDDEN' },
        { where: { landlord_id: user.id, room_status: { [Op.ne]: 'HIDDEN' } }, transaction }
      );
    }
    await transaction.commit();

    if (status === 'SUSPENDED' || status === 'INACTIVE') {
      const io = req.app?.get?.('io');
      if (io && typeof io.in === 'function') {
        io.in(`user_${Number(user.id)}`).disconnectSockets(true);
      }
    }
    res.json({ success: true, message: `Đã cập nhật trạng thái thành ${status}`, data: user });
  } catch (err) {
    if (!transaction.finished) await transaction.rollback();
    next(err);
  }
};

// 5. Reports management
exports.getReports = async (req, res, next) => {
  try {
    const { status, page = 1, limit = 20 } = req.query;
    const where = {};
    if (status && ['PENDING', 'INVESTIGATING', 'RESOLVED', 'DISMISSED'].includes(status)) {
      where.status = status;
    }

    const offset = (Number(page) - 1) * Number(limit);
    const { count, rows } = await Report.findAndCountAll({
      where,
      include: [
        {
          model: User,
          as: 'reporter',
          attributes: ['id', 'full_name', 'email', 'role'],
        },
      ],
      order: [['created_at', 'DESC']],
      limit: Number(limit),
      offset,
    });

    const formattedReports = rows.map((row) => {
      const plain = row.toJSON ? row.toJSON() : row;
      const target_type = plain.reported_room_id ? 'ROOM' : 'USER';
      const target_id = plain.reported_room_id || plain.reported_user_id || null;
      return {
        ...plain,
        target_type,
        target_id,
      };
    });

    res.json({
      success: true,
      data: formattedReports,
      pagination: { total: count, page: Number(page), limit: Number(limit) },
    });
  } catch (err) {
    next(err);
  }
};

exports.updateReportStatus = async (req, res, next) => {
  try {
    const { status } = req.body;
    if (!['PENDING', 'INVESTIGATING', 'RESOLVED', 'DISMISSED'].includes(status)) {
      return res.status(400).json({ success: false, message: 'Trạng thái báo cáo không hợp lệ' });
    }

    const report = await Report.findByPk(req.params.id);
    if (!report) return res.status(404).json({ success: false, message: 'Không tìm thấy báo cáo' });

    const patch = { status };
    if (status === 'RESOLVED' || status === 'DISMISSED') {
      patch.resolved_by = req.userId;
      patch.resolved_at = new Date();
    }
    if (req.body?.admin_note !== undefined) {
      patch.admin_note = req.body.admin_note ? String(req.body.admin_note).trim() : null;
    }
    await report.update(patch);
    res.json({ success: true, message: 'Đã cập nhật trạng thái báo cáo', data: report });
  } catch (err) {
    next(err);
  }
};
