const { Op } = require('sequelize');
const {
  User,
  Room,
  RoomImage,
  LandlordUser,
  StudentUser,
  Report,
} = require('../models');

// 1. Dashboard stats
exports.getStats = async (req, res, next) => {
  try {
    const [
      totalUsers,
      activeUsers,
      suspendedUsers,
      totalRooms,
      pendingRooms,
      approvedRooms,
      rejectedRooms,
      pendingLandlordEkyc,
      pendingStudentEkyc,
      totalReports,
      pendingReports,
    ] = await Promise.all([
      User.count(),
      User.count({ where: { status: 'ACTIVE' } }),
      User.count({ where: { status: 'SUSPENDED' } }),
      Room.count(),
      Room.count({ where: { approval_status: 'PENDING' } }),
      Room.count({ where: { approval_status: 'APPROVED' } }),
      Room.count({ where: { approval_status: 'REJECTED' } }),
      LandlordUser.count({
        where: { identity_card_front: { [Op.ne]: null } },
        include: [{ model: User, as: 'user', where: { status: 'INACTIVE' }, required: true }],
      }),
      StudentUser.count({
        where: {
          student_card_image: { [Op.ne]: null },
          [Op.or]: [{ is_edu_verified: false }, { is_edu_verified: null }],
        },
      }),
      Report.count(),
      Report.count({ where: { status: { [Op.in]: ['PENDING', 'INVESTIGATING'] } } }),
    ]);

    res.json({
      success: true,
      data: {
        users: { total: totalUsers, active: activeUsers, suspended: suspendedUsers },
        rooms: { total: totalRooms, pending: pendingRooms, approved: approvedRooms, rejected: rejectedRooms },
        ekyc: { pendingLandlords: pendingLandlordEkyc, pendingStudents: pendingStudentEkyc },
        reports: { total: totalReports, pending: pendingReports },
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
        { address_detail: { [Op.iLike]: `%${search}%` } },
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

    await room.update({ approval_status: 'APPROVED' });
    res.json({ success: true, message: 'Đã duyệt tin đăng', data: room });
  } catch (err) {
    next(err);
  }
};

exports.rejectRoom = async (req, res, next) => {
  try {
    const room = await Room.findByPk(req.params.id);
    if (!room) return res.status(404).json({ success: false, message: 'Không tìm thấy phòng' });

    await room.update({ approval_status: 'REJECTED' });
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

exports.approveLandlordEkyc = async (req, res, next) => {
  try {
    const user = await User.findOne({ where: { id: req.params.userId, role: 'LANDLORD' } });
    if (!user) return res.status(404).json({ success: false, message: 'Không tìm thấy chủ trọ' });

    await user.update({ status: 'ACTIVE' });
    res.json({ success: true, message: 'Đã duyệt eKYC chủ trọ' });
  } catch (err) {
    next(err);
  }
};

exports.rejectLandlordEkyc = async (req, res, next) => {
  try {
    const profile = await LandlordUser.findOne({ where: { user_id: req.params.userId } });
    if (!profile) return res.status(404).json({ success: false, message: 'Không tìm thấy hồ sơ chủ trọ' });

    await profile.update({
      identity_card_front: null,
      identity_card_back: null,
      identity_card_number: null,
    });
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
    res.json({ success: true, message: 'Đã duyệt eKYC sinh viên (Cọc 0đ)' });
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
  try {
    const { status } = req.body;
    if (!['ACTIVE', 'INACTIVE', 'SUSPENDED'].includes(status)) {
      return res.status(400).json({ success: false, message: 'Trạng thái không hợp lệ' });
    }
    if (Number(req.params.id) === Number(req.userId)) {
      return res.status(400).json({ success: false, message: 'Không thể tự thay đổi trạng thái của chính mình' });
    }

    const user = await User.findByPk(req.params.id);
    if (!user) return res.status(404).json({ success: false, message: 'Không tìm thấy người dùng' });

    await user.update({ status });
    res.json({ success: true, message: `Đã cập nhật trạng thái thành ${status}`, data: user });
  } catch (err) {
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

    res.json({
      success: true,
      data: rows,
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

    await report.update({ status });
    res.json({ success: true, message: 'Đã cập nhật trạng thái báo cáo', data: report });
  } catch (err) {
    next(err);
  }
};
