export default function UsersTab({
  users,
  userRole,
  setUserRole,
  userStatus,
  setUserStatus,
  userSearch,
  setUserSearch,
  loadUsers,
  pagination,
  onPageChange,
  onUpdateStatus,
}) {
  const totalPages = Math.max(1, Math.ceil((pagination?.total || 0) / (pagination?.limit || 20)));
  const currentPage = pagination?.page || 1;
  return (
    <section>
      <h2>Quản lý người dùng</h2>
      <div className="toolbar">
        <select value={userRole} onChange={(e) => setUserRole(e.target.value)}>
          <option value="">Tất cả vai trò</option>
          <option value="STUDENT">STUDENT</option>
          <option value="LANDLORD">LANDLORD</option>
          <option value="ADMIN">ADMIN</option>
        </select>
        <select value={userStatus} onChange={(e) => setUserStatus(e.target.value)}>
          <option value="">Tất cả trạng thái</option>
          <option value="ACTIVE">ACTIVE</option>
          <option value="INACTIVE">INACTIVE</option>
          <option value="SUSPENDED">SUSPENDED</option>
        </select>
        <input
          placeholder="Tên, email, SĐT..."
          value={userSearch}
          onChange={(e) => setUserSearch(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && loadUsers()}
        />
        <button onClick={loadUsers}>Tìm</button>
      </div>
      <table>
        <thead>
          <tr>
            <th>ID</th>
            <th>Họ tên</th>
            <th>Email / SĐT</th>
            <th>Vai trò</th>
            <th>Trạng thái</th>
            <th>Hành động</th>
          </tr>
        </thead>
        <tbody>
          {users.length === 0 ? (
            <tr>
              <td colSpan={6} className="muted" style={{ textAlign: 'center', padding: 20 }}>
                Không có người dùng nào phù hợp.
              </td>
            </tr>
          ) : (
            users.map((u) => (
              <tr key={u.id}>
                <td>#{u.id}</td>
                <td>{u.full_name}</td>
                <td>
                  {u.email}
                  <div className="muted">{u.phone_number}</div>
                </td>
                <td>{u.role}</td>
                <td>
                  <span className={`badge ${u.status}`}>{u.status}</span>
                </td>
                <td>
                  {u.status !== 'SUSPENDED' ? (
                    <button className="danger sm" onClick={() => onUpdateStatus(u.id, 'SUSPENDED')}>
                      Khóa
                    </button>
                  ) : (
                    <button className="success sm" onClick={() => onUpdateStatus(u.id, 'ACTIVE')}>
                      Mở khóa
                    </button>
                  )}
                </td>
              </tr>
            ))
          )}
        </tbody>
      </table>
      {totalPages > 1 && (
        <div className="toolbar" style={{ marginTop: 12, justifyContent: 'flex-end' }}>
          <button className="sm secondary" disabled={currentPage <= 1} onClick={() => onPageChange(currentPage - 1)}>
            Trước
          </button>
          <span className="muted">Trang {currentPage} / {totalPages} ({pagination.total} mục)</span>
          <button className="sm secondary" disabled={currentPage >= totalPages} onClick={() => onPageChange(currentPage + 1)}>
            Sau
          </button>
        </div>
      )}
    </section>
  );
}
