import { useEffect, useState } from 'react';

const API = import.meta.env.VITE_API_URL || 'http://20.205.111.212:80/api';

async function apiFetch(path, token, opts = {}, onUnauth) {
  const res = await fetch(API + path, {
    ...opts,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(opts.headers || {}),
    },
  });
  const data = await res.json();
  if (res.status === 401 || res.status === 403) {
    onUnauth?.();
    throw new Error(data.message || 'Unauthorized');
  }
  if (!res.ok) throw new Error(data.message || 'Lỗi API');
  return data;
}

export default function App() {
  const [token, setToken] = useState(() => localStorage.getItem('admin_token'));
  const [adminUser, setAdminUser] = useState(() => {
    try { return JSON.parse(localStorage.getItem('admin_user') || 'null'); } catch { return null; }
  });
  const [tab, setTab] = useState('dashboard');
  const [range, setRange] = useState('7d');
  const [lastSync, setLastSync] = useState('');
  const [donutMode, setDonutMode] = useState('roomStatus');
  const [queueTab, setQueueTab] = useState('rooms');
  const [queueData, setQueueData] = useState({ rooms: [], reports: [] });
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loginErr, setLoginErr] = useState('');

  const [stats, setStats] = useState(null);
  const [dashErr, setDashErr] = useState('');
  const [rooms, setRooms] = useState([]);
  const [roomStatus, setRoomStatus] = useState('PENDING');
  const [roomSearch, setRoomSearch] = useState('');
  const [modalImages, setModalImages] = useState(null);

  const [users, setUsers] = useState([]);
  const [userRole, setUserRole] = useState('');
  const [userStatus, setUserStatus] = useState('');
  const [userSearch, setUserSearch] = useState('');

  const [reports, setReports] = useState([]);
  const [reportStatus, setReportStatus] = useState('');

  const logout = () => {
    localStorage.removeItem('admin_token');
    localStorage.removeItem('admin_user');
    setToken(null);
    setAdminUser(null);
  };

  const req = (path, opts) => apiFetch(path, token, opts, logout);

  const handleLogin = async (e) => {
    e.preventDefault();
    setLoginErr('');
    try {
      const res = await fetch(`${API}/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.message || 'Đăng nhập thất bại');
      if (data.data?.user?.role !== 'ADMIN') throw new Error('Tài khoản không có quyền ADMIN');
      const accessToken = data.data?.tokens?.access_token || data.data?.access_token || data.data?.accessToken;
      if (!accessToken) throw new Error('Không nhận được token từ server');
      localStorage.setItem('admin_token', accessToken);
      localStorage.setItem('admin_user', JSON.stringify(data.data.user));
      setAdminUser(data.data.user);
      setToken(accessToken);
    } catch (err) {
      setLoginErr(err.message);
    }
  };

  const loadStats = async (r = range) => {
    setDashErr('');
    try {
      const [{ data }, rm, rp] = await Promise.all([
        req(`/admin/stats?range=${r}`),
        req('/admin/rooms?status=PENDING&limit=5'),
        req('/admin/reports?status=PENDING&limit=5'),
      ]);
      setStats(data);
      setQueueData({
        rooms: (rm.data || []).slice(0, 5),
        reports: (rp.data || []).slice(0, 5),
      });
      const d = new Date();
      setLastSync(`${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`);
    } catch (err) {
      setDashErr(err.message || 'Không tải được dữ liệu Dashboard');
    }
  };

  const loadRooms = async () => {
    const { data } = await req(`/admin/rooms?status=${roomStatus}&search=${encodeURIComponent(roomSearch)}`);
    setRooms(data);
  };

  const loadUsers = async () => {
    const { data } = await req(`/admin/users?role=${userRole}&status=${userStatus}&search=${encodeURIComponent(userSearch)}`);
    setUsers(data);
  };

  const loadReports = async () => {
    const { data } = await req(`/admin/reports?status=${reportStatus}`);
    setReports(data);
  };

  useEffect(() => {
    if (!token) return;
    loadStats(range);
  }, [token, range]);

  useEffect(() => {
    if (!token) return;
    if (tab === 'rooms') loadRooms();
    if (tab === 'users') loadUsers();
    if (tab === 'reports') loadReports();
  }, [token, tab, roomStatus, userRole, userStatus, reportStatus]);

  if (!token) {
    return (
      <form className="login-box" onSubmit={handleLogin}>
        <h2>Avaroom Admin</h2>
        <input type="email" placeholder="Email Admin" value={email} onChange={(e) => setEmail(e.target.value)} required />
        <input type="password" placeholder="Mật khẩu" value={password} onChange={(e) => setPassword(e.target.value)} required />
        <button type="submit" style={{ width: '100%' }}>Đăng nhập</button>
        {loginErr && <p className="muted" style={{ color: 'var(--danger)' }}>{loginErr}</p>}
      </form>
    );
  }

  return (
    <div className="layout">
      <aside className="sidebar">
        <h3>Avaroom Admin</h3>
        {[
          ['dashboard', 'Dashboard', 0],
          ['rooms', 'Duyệt tin đăng', stats?.rooms?.pending || 0],
          ['users', 'Quản lý User', 0],
          ['reports', 'Báo cáo vi phạm', stats?.reports?.pending || 0],
        ].map(([key, label, count]) => (
          <button key={key} className={`nav-btn ${tab === key ? 'active' : ''}`} onClick={() => setTab(key)}>
            <span>{label}</span>
            {count > 0 && <span className="nav-pill">{count}</span>}
          </button>
        ))}
        <div style={{ marginTop: 'auto' }}>
          <button className="nav-btn" onClick={logout} style={{ color: '#f87171' }}>Đăng xuất</button>
        </div>
      </aside>

      <main className="main">
        {tab === 'dashboard' && !stats && (
          <div className="card" style={{ color: dashErr ? 'var(--danger)' : 'var(--muted)' }}>
            {dashErr ? `Lỗi tải Dashboard: ${dashErr}` : 'Đang tải dữ liệu Dashboard...'}
          </div>
        )}
        {tab === 'dashboard' && stats && (() => {
          const trend = stats.charts?.trend || [];
          const maxTrend = Math.max(1, ...trend.flatMap((t) => [t.users, t.rooms, t.appointments]));

          const donutItems = donutMode === 'roomStatus'
            ? [
                { label: 'Còn phòng', val: stats.charts?.roomStatus?.AVAILABLE || 0, color: '#16a34a' },
                { label: 'Đã thuê', val: stats.charts?.roomStatus?.RENTED || 0, color: '#2563eb' },
                { label: 'Chờ duyệt', val: stats.charts?.roomStatus?.PENDING || 0, color: '#f59e0b' },
                { label: 'Đang ẩn', val: stats.charts?.roomStatus?.HIDDEN || 0, color: '#94a3b8' },
              ]
            : (stats.charts?.topDistricts || []).map((d, i) => ({
                label: d.name,
                val: d.count,
                color: ['#2563eb', '#16a34a', '#f59e0b', '#8b5cf6', '#ec4899'][i % 5],
              }));
          const donutSum = donutItems.reduce((s, x) => s + x.val, 0);
          let accPct = 0;
          const donutBg = donutSum === 0
            ? '#e2e8f0'
            : `conic-gradient(${donutItems.map((x) => {
                const start = accPct;
                accPct += (x.val / donutSum) * 100;
                return `${x.color} ${start}% ${accPct}%`;
              }).join(', ')})`;

          return (
            <section>
              <div className="topbar">
                <h2>Tổng quan hệ thống</h2>
                <div className="topbar-right">
                  <div className="range-pills">
                    {[['7d', '7 ngày'], ['30d', '30 ngày'], ['month', 'Tháng này'], ['all', 'Tất cả']].map(([k, lbl]) => (
                      <button key={k} className={range === k ? 'active' : ''} onClick={() => setRange(k)}>{lbl}</button>
                    ))}
                  </div>
                  <button className="sm secondary" onClick={() => loadStats(range)}>
                    Làm mới {lastSync && `(${lastSync})`}
                  </button>
                  {adminUser && (
                    <span className="admin-chip">👤 {adminUser.full_name || adminUser.email}</span>
                  )}
                </div>
              </div>

              <div className="kpi-grid">
                <div className="kpi-card clickable" onClick={() => setTab('users')}>
                  <div>
                    <div className="stat-lbl">Tổng người dùng</div>
                    <div className="stat-val">
                      {stats.users.total}
                      <span className="kpi-growth">+{stats.users.newCount ?? 0} kỳ này</span>
                    </div>
                    <div className="muted">Active: {stats.users.active} | Khóa: {stats.users.suspended}</div>
                  </div>
                  <div className="kpi-icon blue">👥</div>
                </div>
                <div className="kpi-card clickable" onClick={() => { setRoomStatus('PENDING'); setTab('rooms'); }}>
                  <div>
                    <div className="stat-lbl">Tin đăng phòng</div>
                    <div className="stat-val">
                      {stats.rooms.total}
                      <span className="kpi-growth">+{stats.rooms.newCount ?? 0} kỳ này</span>
                    </div>
                    <div className="muted">Chờ duyệt: {stats.rooms.pending} | Đã duyệt: {stats.rooms.approved}</div>
                  </div>
                  <div className="kpi-icon green">🏠</div>
                </div>
                <div className="kpi-card clickable" onClick={() => { setReportStatus('PENDING'); setTab('reports'); }}>
                  <div>
                    <div className="stat-lbl">Báo cáo vi phạm</div>
                    <div className="stat-val">
                      {stats.reports.pending}
                      <span className="kpi-growth" style={{ color: '#dc2626' }}>+{stats.reports.newCount ?? 0} mới</span>
                    </div>
                    <div className="muted">Đang chờ xử lý / Tổng: {stats.reports.total}</div>
                  </div>
                  <div className="kpi-icon red">⚠️</div>
                </div>
              </div>

              <div className="ops-grid">
                <div className="ops-card">
                  <div className="stat-lbl">Lịch hẹn xem phòng</div>
                  <div className="ops-val">{stats.operations?.appointments?.total ?? 0}</div>
                  <div className="muted">Hoàn thành: {stats.operations?.appointments?.rate ?? 0}%</div>
                </div>
                <div className="ops-card">
                  <div className="stat-lbl">Thuê phòng thành công</div>
                  <div className="ops-val">{stats.operations?.tenants?.active ?? 0}</div>
                  <div className="muted">Tỉ lệ lấp đầy: {stats.operations?.tenants?.occupancyRate ?? 0}%</div>
                </div>
                <div className="ops-card">
                  <div className="stat-lbl">Tin tìm bạn ở ghép</div>
                  <div className="ops-val">{stats.operations?.roommates?.active ?? 0}</div>
                  <div className="muted">Đang hoạt động (ACTIVE)</div>
                </div>
                <div className="ops-card">
                  <div className="stat-lbl">Chất lượng đánh giá</div>
                  <div className="ops-val">{stats.operations?.reviews?.avgRating || 0} ★</div>
                  <div className="muted">Tổng {stats.operations?.reviews?.total ?? 0} lượt đánh giá</div>
                </div>
              </div>

              <div className="charts-grid">
                <div className="chart-box">
                  <div className="chart-head">
                    <h3>Xu hướng tăng trưởng ({trend.length} ngày)</h3>
                    <div className="muted">
                      <span className="dot" style={{ background: '#2563eb' }} />User
                      <span className="dot" style={{ background: '#16a34a', marginLeft: 10 }} />Phòng
                      <span className="dot" style={{ background: '#f59e0b', marginLeft: 10 }} />Lịch hẹn
                    </div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'flex-end', gap: 8, height: 150, paddingTop: 10 }}>
                    {trend.map((t) => (
                      <div key={t.date} style={{ flex: 1, display: 'flex', flexDirection: 'column', alignItems: 'center', height: '100%' }}>
                        <div style={{ flex: 1, width: '100%', display: 'flex', alignItems: 'flex-end', justifyContent: 'center', gap: 2 }}>
                          <div title={`User: ${t.users}`} style={{ width: '28%', height: `${Math.max(4, (t.users / maxTrend) * 100)}%`, background: '#2563eb', borderRadius: '3px 3px 0 0' }} />
                          <div title={`Phòng: ${t.rooms}`} style={{ width: '28%', height: `${Math.max(4, (t.rooms / maxTrend) * 100)}%`, background: '#16a34a', borderRadius: '3px 3px 0 0' }} />
                          <div title={`Lịch hẹn: ${t.appointments}`} style={{ width: '28%', height: `${Math.max(4, (t.appointments / maxTrend) * 100)}%`, background: '#f59e0b', borderRadius: '3px 3px 0 0' }} />
                        </div>
                        <span className="muted" style={{ fontSize: 10, marginTop: 4 }}>{t.date}</span>
                      </div>
                    ))}
                  </div>
                </div>

                <div className="chart-box">
                  <div className="chart-head">
                    <h3>Cơ cấu hệ thống</h3>
                    <div className="queue-tabs" style={{ marginBottom: 0 }}>
                      <button className={donutMode === 'roomStatus' ? 'active' : ''} onClick={() => setDonutMode('roomStatus')}>Phòng</button>
                      <button className={donutMode === 'districts' ? 'active' : ''} onClick={() => setDonutMode('districts')}>Khu vực</button>
                    </div>
                  </div>
                  <div className="donut-wrap">
                    <div style={{ width: 110, height: 110, borderRadius: '50%', background: donutBg, display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0 }}>
                      <div style={{ width: 64, height: 64, borderRadius: '50%', background: '#fff', display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 700, fontSize: 14 }}>
                        {donutSum}
                      </div>
                    </div>
                    <div className="legend-list">
                      {donutItems.length === 0 ? <span className="muted">Chưa có dữ liệu</span> : donutItems.map((x) => (
                        <div key={x.label} className="legend-row">
                          <span><span className="dot" style={{ background: x.color }} />{x.label}</span>
                          <b>{x.val}</b>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              </div>

              <div className="bottom-grid">
                <div className="chart-box">
                  <div className="chart-head">
                    <h3>Hàng đợi chờ duyệt nhanh</h3>
                  </div>
                  <div className="queue-tabs">
                    <button className={queueTab === 'rooms' ? 'active' : ''} onClick={() => setQueueTab('rooms')}>Tin phòng ({stats.rooms.pending})</button>
                    <button className={queueTab === 'reports' ? 'active' : ''} onClick={() => setQueueTab('reports')}>Báo cáo ({stats.reports.pending})</button>
                  </div>
                  {queueData[queueTab]?.length === 0 ? (
                    <div className="empty-ok">✅ Tuyệt vời! Hiện không có yêu cầu nào tồn đọng</div>
                  ) : (
                    queueData[queueTab].map((item) => (
                      <div key={`${queueTab}-${item.id}`} className="queue-item">
                        <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                          {queueTab === 'rooms' && `#${item.id} ${item.title}`}
                          {queueTab === 'reports' && `#${item.id} ${item.reason || 'Báo cáo vi phạm'}`}
                        </span>
                        <div style={{ flexShrink: 0 }}>
                          {queueTab === 'rooms' && (
                            <button className="success sm" onClick={async () => { await req(`/admin/rooms/${item.id}/approve`, { method: 'PATCH' }); loadStats(range); }}>Duyệt</button>
                          )}
                          <button className="sm secondary" onClick={() => setTab(queueTab)}>Xem</button>
                        </div>
                      </div>
                    ))
                  )}
                </div>

                <div className="chart-box">
                  <div className="chart-head"><h3>Nhật ký hoạt động mới nhất</h3></div>
                  {(stats.recentActivity || []).length === 0 ? (
                    <div className="muted">Chưa có hoạt động nào.</div>
                  ) : (
                    (stats.recentActivity || []).map((act, idx) => (
                      <div key={idx} className="activity-row">
                        <span>{act.text}</span>
                        <span className="muted" style={{ flexShrink: 0 }}>{new Date(act.time).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit' })}</span>
                      </div>
                    ))
                  )}
                </div>
              </div>

              <div className="chart-box">
                <div className="chart-head"><h3>Top 5 Phòng nổi bật (theo lịch hẹn)</h3></div>
                <table>
                  <thead><tr><th>ID</th><th>Tiêu đề</th><th>Khu vực</th><th>Giá</th><th>Trạng thái</th><th>Lịch hẹn</th></tr></thead>
                  <tbody>
                    {(stats.topRooms || []).map((r) => (
                      <tr key={r.id}>
                        <td>#{r.id}</td>
                        <td>{r.title}</td>
                        <td>{r.district || '-'}</td>
                        <td>{Number(r.price).toLocaleString()}đ</td>
                        <td><span className={`badge ${r.room_status}`}>{r.room_status}</span></td>
                        <td><b>{r.appointmentCount}</b></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          );
        })()}

        {tab === 'rooms' && (
          <section>
            <h2>Duyệt tin đăng</h2>
            <div className="toolbar">
              <select value={roomStatus} onChange={(e) => setRoomStatus(e.target.value)}>
                <option value="PENDING">Chờ duyệt (PENDING)</option>
                <option value="APPROVED">Đã duyệt (APPROVED)</option>
                <option value="REJECTED">Từ chối (REJECTED)</option>
                <option value="">Tất cả</option>
              </select>
              <input placeholder="Tìm tiêu đề, địa chỉ..." value={roomSearch} onChange={(e) => setRoomSearch(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && loadRooms()} />
              <button onClick={loadRooms}>Lọc</button>
            </div>
            <table>
              <thead><tr><th>ID</th><th>Tiêu đề & Địa chỉ</th><th>Giá</th><th>Ảnh (360°/Timestamp)</th><th>Trạng thái</th><th>Hành động</th></tr></thead>
              <tbody>
                {rooms.map((r) => (
                  <tr key={r.id}>
                    <td>#{r.id}</td>
                    <td>
                      <b>{r.title}</b>
                      <div className="muted">{r.address_detail}, {r.district}</div>
                      <div className="muted">Chủ trọ: {r.landlord?.full_name} ({r.landlord?.phone_number})</div>
                    </td>
                    <td>{Number(r.price).toLocaleString()}đ</td>
                    <td>
                      {(r.images || []).slice(0, 2).map((img) => (
                        <img key={img.id} className="thumb" src={img.image_url} onClick={() => setModalImages({ title: r.title, images: r.images })} />
                      ))}
                      <div className="muted">{(r.images || []).length} ảnh</div>
                    </td>
                    <td><span className={`badge ${r.approval_status}`}>{r.approval_status}</span></td>
                    <td>
                      {r.approval_status !== 'APPROVED' && (
                        <button className="success sm" onClick={async () => { await req(`/admin/rooms/${r.id}/approve`, { method: 'PATCH' }); loadRooms(); }}>Duyệt</button>
                      )}
                      {r.approval_status !== 'REJECTED' && (
                        <button className="danger sm" onClick={async () => { await req(`/admin/rooms/${r.id}/reject`, { method: 'PATCH' }); loadRooms(); }}>Từ chối</button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        )}

        {tab === 'users' && (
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
              <input placeholder="Tên, email, SĐT..." value={userSearch} onChange={(e) => setUserSearch(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && loadUsers()} />
              <button onClick={loadUsers}>Tìm</button>
            </div>
            <table>
              <thead><tr><th>ID</th><th>Họ tên</th><th>Email / SĐT</th><th>Vai trò</th><th>Trạng thái</th><th>Hành động</th></tr></thead>
              <tbody>
                {users.map((u) => (
                  <tr key={u.id}>
                    <td>#{u.id}</td>
                    <td>{u.full_name}</td>
                    <td>{u.email}<div className="muted">{u.phone_number}</div></td>
                    <td>{u.role}</td>
                    <td><span className={`badge ${u.status}`}>{u.status}</span></td>
                    <td>
                      {u.status !== 'SUSPENDED' ? (
                        <button className="danger sm" onClick={async () => { await req(`/admin/users/${u.id}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'SUSPENDED' }) }); loadUsers(); }}>Khóa</button>
                      ) : (
                        <button className="success sm" onClick={async () => { await req(`/admin/users/${u.id}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'ACTIVE' }) }); loadUsers(); }}>Mở khóa</button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        )}

        {tab === 'reports' && (
          <section>
            <h2>Báo cáo vi phạm</h2>
            <div className="toolbar">
              <select value={reportStatus} onChange={(e) => setReportStatus(e.target.value)}>
                <option value="">Tất cả trạng thái</option>
                <option value="PENDING">PENDING</option>
                <option value="INVESTIGATING">INVESTIGATING</option>
                <option value="RESOLVED">RESOLVED</option>
                <option value="DISMISSED">DISMISSED</option>
              </select>
            </div>
            <table>
              <thead><tr><th>ID</th><th>Người báo cáo</th><th>Đối tượng</th><th>Lý do & Mô tả</th><th>Trạng thái</th><th>Xử lý</th></tr></thead>
              <tbody>
                {reports.map((r) => (
                  <tr key={r.id}>
                    <td>#{r.id}</td>
                    <td>{r.reporter?.full_name || 'N/A'}<div className="muted">{r.reporter?.email}</div></td>
                    <td>{r.target_type} #{r.target_id}</td>
                    <td><b>{r.reason}</b><div className="muted">{r.description}</div></td>
                    <td><span className={`badge ${r.status}`}>{r.status}</span></td>
                    <td>
                      <select
                        value={r.status}
                        style={{ width: 'auto', margin: 0 }}
                        onChange={async (e) => {
                          await req(`/admin/reports/${r.id}/status`, { method: 'PATCH', body: JSON.stringify({ status: e.target.value }) });
                          loadReports();
                        }}
                      >
                        {['PENDING', 'INVESTIGATING', 'RESOLVED', 'DISMISSED'].map((s) => (
                          <option key={s} value={s}>{s}</option>
                        ))}
                      </select>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        )}
      </main>

      {modalImages && (
        <div className="modal" onClick={() => setModalImages(null)}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <h3 style={{ margin: 0 }}>{modalImages.title}</h3>
              <button className="secondary sm" onClick={() => setModalImages(null)}>Đóng</button>
            </div>
            <div className="img-grid">
              {modalImages.images.map((i) => (
                <div key={i.id}>
                  <a href={i.image_url} target="_blank" rel="noreferrer"><img src={i.image_url} /></a>
                  <div className="muted">Upload: {i.created_at ? new Date(i.created_at).toLocaleString('vi-VN') : 'N/A'}</div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
