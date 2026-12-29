const express = require('express');
const multer = require('multer');
const router = express.Router();
const { auth, authorize } = require('../middleware/auth.middleware');
const { createConversationLimiter } = require('../middleware/rateLimiter');
const {
  createOrGetConversation,
  getConversations,
  getConversationDetail,
  sendMessage,
  uploadChatMedia,
  getChatMedia,
  getMessages,
  markMessagesAsRead,
  getTotalUnreadCount,
} = require('../controllers/chat.controller');

// Lưu buffer trong RAM rồi kiểm tra magic bytes trong controller (không tin mimetype/extension từ client)
const chatUpload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: 10 * 1024 * 1024 },
});

// Tất cả các API Chat đều yêu cầu Bearer JWT và vai trò STUDENT hoặc LANDLORD
router.use(auth, authorize('STUDENT', 'LANDLORD'));

// ─── Group C: Unread Count ──────────────────────────────────────────────────
router.get('/unread-count', getTotalUnreadCount);

// ─── Group A: Conversation APIs ─────────────────────────────────────────────
router.post('/conversations', createConversationLimiter, createOrGetConversation);
router.get('/conversations', getConversations);
router.get('/conversations/:conversationId', getConversationDetail);

const { isChatRateLimited } = require('../services/chat.service');

// Rate limit gửi tin nhắn qua HTTP dùng chung với Socket.IO: tối đa 5 tin / 2 giây mỗi user
const sendMessageRateLimit = (req, res, next) => {
  if (isChatRateLimited(req.userId)) {
    return res.status(429).json({
      success: false,
      message: 'Bạn đang gửi tin nhắn quá nhanh, vui lòng thử lại sau giây lát',
    });
  }
  next();
};

// Upload & phục vụ ảnh đính kèm trong chat (có xác thực participant)
router.post('/upload-media', sendMessageRateLimit, chatUpload.single('file'), uploadChatMedia);
router.get('/media/:filename', getChatMedia);

// ─── Group B: Message APIs ──────────────────────────────────────────────────
router.post('/conversations/:conversationId/messages', sendMessageRateLimit, sendMessage);
router.get('/conversations/:conversationId/messages', getMessages);
router.patch('/conversations/:conversationId/read', markMessagesAsRead);

module.exports = router;
