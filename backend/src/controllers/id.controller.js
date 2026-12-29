const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { Op } = require('sequelize');
const { detectImageMeta, extractTextFromBuffer, parseFrontCCCD, parseBackCCCD } = require('../services/ocr.service');
const { sequelize } = require('../config/database');
const LandlordUser = require('../models/LandlordUser');

const PRIVATE_KYC_DIR = path.join(__dirname, '..', '..', 'uploads', 'kyc');
const MIME_TO_EXT = {
  'image/jpeg': '.jpg',
  'image/png': '.png',
  'image/webp': '.webp',
};

const cleanupFiles = async (paths) => {
  await Promise.all(paths.filter(Boolean).map((p) => fs.promises.unlink(p).catch(() => {})));
};

const verifyLandlordEkyc = async (req, res, next) => {
  const writtenPaths = [];
  try {
    // upload.fields trả về object { fieldname: [file] } (giữ fallback array nếu test truyền mảng)
    const filesObj = req.files && !Array.isArray(req.files) ? req.files : null;
    const filesArr = Array.isArray(req.files) ? req.files : [];
    const frontFile = filesObj
      ? (filesObj.front?.[0] || filesObj.frontImage?.[0])
      : (filesArr.find((f) => f.fieldname === 'front' || f.fieldname === 'frontImage') || filesArr[0]);
    const backFile = filesObj
      ? (filesObj.back?.[0] || filesObj.backImage?.[0])
      : (filesArr.find((f) => f.fieldname === 'back' || f.fieldname === 'backImage') || filesArr[1]);

    if (!frontFile || !backFile || !frontFile.buffer || !backFile.buffer) {
      return res.status(400).json({
        success: false,
        message: 'Vui lòng tải lên đủ cả 2 mặt CCCD',
      });
    }

    const frontMeta = detectImageMeta(frontFile.buffer);
    const backMeta = detectImageMeta(backFile.buffer);
    if (!frontMeta || !backMeta) {
      return res.status(400).json({
        success: false,
        message: 'Ảnh CCCD không hợp lệ (chỉ hỗ trợ JPG, PNG, WEBP đúng chuẩn)',
      });
    }

    // 1. Quét OCR song song cả 2 mặt CCCD
    const [frontResult, backResult] = await Promise.allSettled([
      extractTextFromBuffer(frontFile.buffer),
      extractTextFromBuffer(backFile.buffer),
    ]);

    for (const r of [frontResult, backResult]) {
      if (r.status === 'rejected' && r.reason?.statusCode) {
        throw r.reason;
      }
    }

    const frontText = frontResult.status === 'fulfilled' ? frontResult.value : '';
    const backText = backResult.status === 'fulfilled' ? backResult.value : '';

    const extractedData = parseFrontCCCD(frontText);
    const backData = parseBackCCCD(backText);

    if (!extractedData.id_card_number || !extractedData.full_name) {
      return res.status(422).json({
        success: false,
        message: 'Không thể nhận diện đầy đủ thông tin mặt trước CCCD. Vui lòng chụp lại ảnh rõ nét, đủ ánh sáng.',
      });
    }

    const hasValidBackCccd = Boolean(backData.issue_date || backData.issue_place);
    if (!hasValidBackCccd) {
      return res.status(422).json({
        success: false,
        message: 'Không thể nhận diện mặt sau CCCD. Vui lòng chụp lại ảnh mặt sau rõ nét, đủ ánh sáng.',
      });
    }

    // 2. Lưu ảnh CCCD vào thư mục riêng tư uploads/kyc/ (không serve public)
    const userId = req.user.id;
    await fs.promises.mkdir(PRIVATE_KYC_DIR, { recursive: true });
    const frontFilename = `kyc_${userId}_front_${crypto.randomUUID()}${MIME_TO_EXT[frontMeta.mime]}`;
    const backFilename = `kyc_${userId}_back_${crypto.randomUUID()}${MIME_TO_EXT[backMeta.mime]}`;
    const frontAbs = path.join(PRIVATE_KYC_DIR, frontFilename);
    const backAbs = path.join(PRIVATE_KYC_DIR, backFilename);

    await fs.promises.writeFile(frontAbs, frontFile.buffer);
    writtenPaths.push(frontAbs);
    await fs.promises.writeFile(backAbs, backFile.buffer);
    writtenPaths.push(backAbs);

    // 3. Lưu hồ sơ CCCD vào hàng đợi duyệt Admin — KHÔNG tự động set User.status = 'ACTIVE'
    let oldKycPaths = [];
    const transaction = await sequelize.transaction();
    try {
      const duplicateCccd = await LandlordUser.findOne({
        where: {
          identity_card_number: extractedData.id_card_number,
          user_id: { [Op.ne]: userId },
        },
        transaction,
      });
      if (duplicateCccd) {
        await transaction.rollback();
        await cleanupFiles(writtenPaths);
        return res.status(409).json({
          success: false,
          message: 'Số CCCD này đã được sử dụng cho tài khoản khác.',
        });
      }

      const cccdFields = {
        identity_card_number: extractedData.id_card_number,
        identity_card_front: frontFilename,
        identity_card_back: backFilename,
        cccd_full_name: extractedData.full_name || null,
        date_of_birth: extractedData.dob || null,
        gender: extractedData.gender || null,
        place_of_origin: extractedData.place_of_origin || null,
        place_of_residence: extractedData.place_of_residence || null,
        issue_date: backData.issue_date || null,
        issue_place: backData.issue_place || null,
        kyc_rejection_reason: null,
      };

      const existingProfile = await LandlordUser.findOne({
        where: { user_id: userId },
        transaction,
      });
      if (existingProfile) {
        oldKycPaths = [existingProfile.identity_card_front, existingProfile.identity_card_back]
          .filter((f) => f && f !== frontFilename && f !== backFilename)
          .map((f) => path.join(PRIVATE_KYC_DIR, path.basename(String(f))));
        await existingProfile.update(cccdFields, { transaction });
      } else {
        await LandlordUser.create({ user_id: userId, ...cccdFields }, { transaction });
      }

      await transaction.commit();
    } catch (txError) {
      if (!transaction.finished) await transaction.rollback();
      await cleanupFiles(writtenPaths);
      throw txError;
    }

    if (oldKycPaths.length > 0) {
      await cleanupFiles(oldKycPaths);
    }

    return res.json({
      success: true,
      message: 'Đã tiếp nhận hồ sơ CCCD. Tài khoản đang chờ quản trị viên phê duyệt.',
      data: {
        id_number: extractedData.id_card_number,
        full_name: extractedData.full_name,
        date_of_birth: extractedData.dob,
        gender: extractedData.gender,
        place_of_origin: extractedData.place_of_origin,
        place_of_residence: extractedData.place_of_residence,
        issue_date: backData.issue_date,
        issue_place: backData.issue_place,
        kyc_status: 'PENDING',
      },
    });
  } catch (error) {
    await cleanupFiles(writtenPaths);
    next(error);
  }
};

module.exports = {
  verifyLandlordEkyc,
  PRIVATE_KYC_DIR,
};
