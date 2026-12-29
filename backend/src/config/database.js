const { Sequelize } = require('sequelize');
const env = require('./env');

let sequelize;

if (env.DATABASE_URL) {
  sequelize = new Sequelize(env.DATABASE_URL, {
    dialect: 'postgres',
    logging: env.NODE_ENV === 'development' ? console.log : false,
    dialectOptions: {},
    pool: {
      max: 10,
      min: 0,
      acquire: 30000,
      idle: 10000,
    },
  });
} else {
  sequelize = new Sequelize(env.DB_NAME, env.DB_USER, env.DB_PASSWORD, {
    host: env.DB_HOST,
    port: env.DB_PORT,
    dialect: 'postgres',
    logging: env.NODE_ENV === 'development' ? console.log : false,
    pool: {
      max: 10,
      min: 0,
      acquire: 30000,
      idle: 10000,
    },
  });
}

const connectDB = async () => {
  try {
    await sequelize.authenticate();
    console.log(`✅ Kết nối PostgreSQL thành công tới [${env.DB_HOST}:${env.DB_PORT}/${env.DB_NAME}]`);

    // Nạp đầy đủ các models; schema được quản lý duy nhất qua SQL migrations (backend/migrations/*.sql)
    require('../models');
  } catch (error) {
    console.error('❌ Không thể kết nối cơ sở dữ liệu PostgreSQL:', error.message);
    process.exit(1);
  }
};

module.exports = { sequelize, connectDB };
