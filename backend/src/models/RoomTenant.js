const { DataTypes, Model } = require('sequelize');
const { sequelize } = require('../config/database');

class RoomTenant extends Model {}

RoomTenant.init(
  {
    id: { type: DataTypes.BIGINT, autoIncrement: true, primaryKey: true },
    room_id: {
      type: DataTypes.BIGINT,
      allowNull: false,
      references: { model: 'rooms', key: 'id' },
      onDelete: 'CASCADE',
    },
    student_id: {
      type: DataTypes.BIGINT,
      allowNull: false,
      references: { model: 'users', key: 'id' },
      onDelete: 'CASCADE',
    },
    status: {
      type: DataTypes.STRING(20),
      allowNull: false,
      defaultValue: 'ACTIVE',
    },
    rented_at: {
      type: DataTypes.DATE,
      allowNull: false,
      defaultValue: DataTypes.NOW,
    },
    ended_at: {
      type: DataTypes.DATE,
      allowNull: true,
    },
  },
  {
    sequelize,
    modelName: 'RoomTenant',
    tableName: 'room_tenants',
    timestamps: false,
  }
);

module.exports = RoomTenant;
