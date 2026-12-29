const dotenv = require('dotenv');
const path = require('path');

const envFile = process.env.ENV_FILE || (process.env.NODE_ENV === 'test' ? '.env.test.local' : '.env');
dotenv.config({ path: path.resolve(process.cwd(), envFile) });

const WEAK_SECRET_RE = /(change[-_]?this|example|default|placeholder|secret[-_]?key|123456)/i;

const isWeakProductionSecret = (secret) => {
  const s = String(secret || '').trim();
  return (
    s.length < 32 ||
    s === 'avaroom-jwt-secret-key-32-chars-min' ||
    s === 'avaroom-secret-key-change-this-in-production-64char-length' ||
    WEAK_SECRET_RE.test(s)
  );
};

if (process.env.NODE_ENV === 'production') {
  if (isWeakProductionSecret(process.env.JWT_SECRET)) {
    throw new Error('FATAL: JWT_SECRET in production must be set, >= 32 chars, and not a default/example value');
  }
  if (process.env.JWT_REFRESH_SECRET !== undefined && isWeakProductionSecret(process.env.JWT_REFRESH_SECRET)) {
    throw new Error('FATAL: JWT_REFRESH_SECRET in production must be >= 32 chars and not a default/example value');
  }
}

const ocrApiKeys = Array.from(
  new Set(
    [process.env.OCR_SPACE_API_KEYS, process.env.OCR_SPACE_API_KEY]
      .filter(Boolean)
      .flatMap((v) => String(v).split(','))
      .map((s) => s.trim())
      .filter(Boolean)
  )
);

module.exports = {
  PORT: parseInt(process.env.PORT, 10) || 3000,
  NODE_ENV: process.env.NODE_ENV || 'development',
  CORS_ORIGIN: process.env.CORS_ORIGIN || '*',
  PUBLIC_BASE_URL: (process.env.PUBLIC_BASE_URL || '').replace(/\/+$/, ''),

  // Database PostgreSQL
  DB_HOST: process.env.DB_HOST || '127.0.0.1',
  DB_PORT: parseInt(process.env.DB_PORT, 10) || 5432,
  DB_NAME: process.env.DB_NAME || 'avaroom',
  DB_USER: process.env.DB_USER || 'postgres',
  DB_PASSWORD: process.env.DB_PASSWORD || 'postgres',
  DATABASE_URL: process.env.DATABASE_URL || null,

  // JWT & Auth
  JWT_SECRET: process.env.JWT_SECRET || 'avaroom-jwt-secret-key-32-chars-min',
  JWT_EXPIRES_IN: process.env.JWT_EXPIRES_IN || '15m',
  REFRESH_TOKEN_EXPIRES_IN: process.env.REFRESH_TOKEN_EXPIRES_IN || '7d',

  EMAIL_HOST: process.env.EMAIL_HOST || 'smtp.gmail.com',
  EMAIL_PORT: parseInt(process.env.EMAIL_PORT, 10) || 587,
  EMAIL_USER: process.env.EMAIL_USER || '',
  EMAIL_PASS: process.env.EMAIL_PASS || '',
  EMAIL_FROM: process.env.EMAIL_FROM || 'Avaroom Support <no-reply@avaroom.vn>',

  OCR_SPACE_API_KEY: ocrApiKeys[0] || '',
  OCR_SPACE_API_KEYS: ocrApiKeys,
  OCR_MAX_FILE_SIZE_KB: parseInt(process.env.OCR_MAX_FILE_SIZE_KB, 10) || 1024,

  // Recommendation cache
  AI_CACHE_TTL_SEC: parseInt(process.env.AI_CACHE_TTL_SEC, 10) || 900,
  isWeakProductionSecret,
};
