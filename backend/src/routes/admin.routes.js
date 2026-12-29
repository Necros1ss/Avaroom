const express = require('express');
const router = express.Router();
const { auth, authorize } = require('../middleware/auth.middleware');
const adminController = require('../controllers/admin.controller');

router.use(auth, authorize('ADMIN'));

// Dashboard
router.get('/stats', adminController.getStats);

// Rooms moderation
router.get('/rooms', adminController.getRooms);
router.patch('/rooms/:id/approve', adminController.approveRoom);
router.patch('/rooms/:id/reject', adminController.rejectRoom);

// eKYC moderation
router.get('/ekyc', adminController.getEkycList);
router.get('/kyc/:userId/image/:side', adminController.getLandlordKycImage);
router.patch('/ekyc/landlord/:userId/approve', adminController.approveLandlordEkyc);
router.patch('/ekyc/landlord/:userId/reject', adminController.rejectLandlordEkyc);
router.patch('/ekyc/student/:userId/approve', adminController.approveStudentEkyc);
router.patch('/ekyc/student/:userId/reject', adminController.rejectStudentEkyc);

// Users management
router.get('/users', adminController.getUsers);
router.patch('/users/:id/status', adminController.updateUserStatus);

// Reports management
router.get('/reports', adminController.getReports);
router.patch('/reports/:id/status', adminController.updateReportStatus);

module.exports = router;
