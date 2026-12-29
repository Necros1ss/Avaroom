import { useCallback, useEffect, useState } from 'react';
import {
  API,
  apiFetch,
  clearStoredSession,
  fetchProtectedBlobUrl,
  getStoredTokens,
  resolveUploadUrl,
  saveStoredTokens,
} from './api';
import KycTab from './components/KycTab';
import ReportsTab from './components/ReportsTab';
import RoomsTab from './components/RoomsTab';
import UsersTab from './components/UsersTab';

const DEFAULT_PAGE_LIMIT = 20;

export default function App() {
  const [isLoggedIn, setIsLoggedIn] = useState(() => Boolean(localStorage.getItem('admin_token')));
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
  const [actionErr, setActionErr] = useState('');

  const [stats, setStats] = useState(null);
  const [dashErr, setDashErr] = useState('');
  const [rooms, setRooms] = useState([]);
  const [roomStatus, setRoomStatus] = useState('PENDING');
  const [roomSearch, setRoomSearch] = useState('');
  const [debouncedRoomSearch, setDebouncedRoomSearch] = useState('');
  const [roomPage, setRoomPage] = useState(1);
  const [roomPagination, setRoomPagination] = useState({ total: 0, page: 1, limit: DEFAULT_PAGE_LIMIT });
  const [modalImages, setModalImages] = useState(null);

  const [ekyc, setEkyc] = useState({ landlords: [], students: [] });
  const [kycStatus, setKycStatus] = useState('pending');

  const [users, setUsers] = useState([]);
  const [userRole, setUserRole] = useState('');
  const [userStatus, setUserStatus] = useState('');
  const [userSearch, setUserSearch] = useState('');
  const [debouncedUserSearch, setDebouncedUserSearch] = useState('');
  const [userPage, setUserPage] = useState(1);
  const [userPagination, setUserPagination] = useState({ total: 0, page: 1, limit: DEFAULT_PAGE_LIMIT });

  const [reports, setReports] = useState([]);
  const [reportStatus, setReportStatus] = useState('');
  const [reportPage, setReportPage] = useState(1);
  const [reportPagination, setReportPagination] = useState({ total: 0, page: 1, limit: DEFAULT_PAGE_LIMIT });

  const logout = useCallback(async () => {
    const { accessToken, refreshToken } = getStoredTokens();
    if (accessToken) {
      try {
        await fetch(`${API}/auth/logout`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: `Bearer ${accessToken}`,
          },
          body: JSON.stringify(refreshToken ? { refresh_token: refreshToken } : {}),
        });
      } catch {
        // ignore network error during logout cleanup
      }
    }
    clearStoredSession();
    setIsLoggedIn(false);
    setAdminUser(null);
  }, []);

  const req = useCallback(
    (path, opts) => apiFetch(path, opts, { onUnauth: logout }),
    [logout]
  );

  const loadKycImage = useCallback(
    (userId, side) =>
      fetchProtectedBlobUrl(`/admin/kyc/${userId}/image/${side}`, {
        onUnauth: logout,
      }),
    [logout]
  );

  const runAction = useCallback(async (fn, fallbackMsg = 'Thao tác thất bại') => {
    try {
      await fn();
      setActionErr('');
    } catch (err) {
      setActionErr(err?.message || fallbackMsg);
    }
  }, []);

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
      const refreshToken = data.data?.tokens?.refresh_token || data.data?.refresh_token;
      if (!accessToken) throw new Error('Không nhận được token từ server');
      saveStoredTokens(accessToken, refreshToken);
      localStorage.setItem('admin_user', JSON.stringify(data.data.user));
      setAdminUser(data.data.user);
      setIsLoggedIn(true);
    } catch (err) {
      setLoginErr(err.message);
    }
  };

  const loadStats = useCallback(async (r = range) => {
    try {
      const [{ data }, rm, rp] = await Promise.all([
        req(`/admin/stats?range=${r}`),
        req('/admin/rooms?status=PENDING&limit=5'),
        req('/admin/reports?status=PENDING&limit=5'),
      ]);
      setDashErr('');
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
  }, [range, req]);

  const loadRooms = useCallback(async (pageOverride = roomPage, searchOverride = debouncedRoomSearch) => {
    await runAction(async () => {
      const res = await req(
        `/admin/rooms?status=${roomStatus}&search=${encodeURIComponent(searchOverride)}&page=${pageOverride}&limit=${DEFAULT_PAGE_LIMIT}`
      );
      setRooms(res.data || []);
      setRoomPagination(res.pagination || { total: (res.data || []).length, page: pageOverride, limit: DEFAULT_PAGE_LIMIT });
    }, 'Không tải được danh sách tin đăng');
  }, [debouncedRoomSearch, req, roomPage, roomStatus, runAction]);

  const loadEkyc = useCallback(async () => {
    await runAction(async () => {
      const { data } = await req(`/admin/ekyc?status=${kycStatus}`);
      setEkyc({ landlords: data?.landlords || [], students: data?.students || [] });
    }, 'Không tải được danh sách eKYC');
  }, [kycStatus, req, runAction]);

  const loadUsers = useCallback(async (pageOverride = userPage, searchOverride = debouncedUserSearch) => {
    await runAction(async () => {
      const res = await req(
        `/admin/users?role=${userRole}&status=${userStatus}&search=${encodeURIComponent(searchOverride)}&page=${pageOverride}&limit=${DEFAULT_PAGE_LIMIT}`
      );
      setUsers(res.data || []);
      setUserPagination(res.pagination || { total: (res.data || []).length, page: pageOverride, limit: DEFAULT_PAGE_LIMIT });
    }, 'Không tải được danh sách người dùng');
  }, [debouncedUserSearch, req, runAction, userPage, userRole, userStatus]);

  const loadReports = useCallback(async (pageOverride = reportPage) => {
    await runAction(async () => {
      const res = await req(`/admin/reports?status=${reportStatus}&page=${pageOverride}&limit=${DEFAULT_PAGE_LIMIT}`);
      setReports(res.data || []);
      setReportPagination(res.pagination || { total: (res.data || []).length, page: pageOverride, limit: DEFAULT_PAGE_LIMIT });
    }, 'Không tải được danh sách báo cáo');
  }, [reportPage, reportStatus, req, runAction]);

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedRoomSearch(roomSearch);
      setRoomPage(1);
    }, 350);
    return () => clearTimeout(timer);
  }, [roomSearch]);

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedUserSearch(userSearch);
      setUserPage(1);
    }, 350);
    return () => clearTimeout(timer);
  }, [userSearch]);

  useEffect(() => {
    if (!isLoggedIn) return;
    const timer = setTimeout(() => {
      loadStats(range);
    }, 0);
    return () => clearTimeout(timer);
  }, [isLoggedIn, range, loadStats]);

  useEffect(() => {
    if (!isLoggedIn) return;
    const timer = setTimeout(() => {
      if (tab === 'rooms') loadRooms();
      if (tab === 'ekyc') loadEkyc();
      if (tab === 'users') loadUsers();
      if (tab === 'reports') loadReports();
    }, 0);
    return () => clearTimeout(timer);
  }, [isLoggedIn, tab, roomStatus, roomPage, debouncedRoomSearch, kycStatus, userRole, userStatus, userPage, debouncedUserSearch, reportStatus, reportPage, loadRooms, loadEkyc, loadUsers, loadReports]);

  const handleApproveRoom = (roomId, refreshDashboard = false) =>
    runAction(async () => {
      await req(`/admin/rooms/${roomId}/approve`, { method: 'PATCH' });
      if (refreshDashboard) await loadStats(range);
      else await loadRooms();
    }, 'Không thể duyệt tin đăng');

  const handleRejectRoom = (roomId) => {
    const reason = window.prompt('Nhập lý do từ chối tin đăng:', '');
    if (reason === null) return;
    runAction(async () => {
      await req(`/admin/rooms/${roomId}/reject`, {
        method: 'PATCH',
        body: JSON.stringify({ rejection_reason: reason.trim() || 'Không đạt tiêu chuẩn kiểm duyệt' }),
      });
      await loadRooms();
    }, 'Không thể từ chối tin đăng');
  };

  const handleApproveLandlordEkyc = (userId) =>
    runAction(async () => {
      await req(`/admin/ekyc/landlord/${userId}/approve`, { method: 'PATCH' });
      await loadEkyc();
    }, 'Không thể duyệt eKYC chủ trọ');

  const handleRejectLandlordEkyc = (userId) => {
    const reason = window.prompt('Nhập lý do từ chối eKYC chủ trọ:', 'Ảnh CCCD không rõ nét');
    if (reason === null) return;
    runAction(async () => {
      await req(`/admin/ekyc/landlord/${userId}/reject`, {
        method: 'PATCH',
        body: JSON.stringify({ rejection_reason: reason.trim() || 'Ảnh CCCD không đạt yêu cầu' }),
      });
      await loadEkyc();
    }, 'Không thể từ chối eKYC chủ trọ');
  };

  const handleApproveStudentEkyc = (userId) =>
    runAction(async () => {
      await req(`/admin/ekyc/student/${userId}/approve`, { method: 'PATCH' });
      await loadEkyc();
    }, 'Không thể duyệt eKYC sinh viên');

  const handleRejectStudentEkyc = (userId) =>
    runAction(async () => {
      await req(`/admin/ekyc/student/${userId}/reject`, { method: 'PATCH' });
      await loadEkyc();
    }, 'Không thể từ chối eKYC sinh viên');

  const handleUpdateUserStatus = (userId, status) =>
    runAction(async () => {
      await req(`/admin/users/${userId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status }),
      });
      await loadUsers();
    }, 'Không thể cập nhật trạng thái người dùng');

  const handleUpdateReportStatus = (reportId, status) =>
    runAction(async () => {
      await req(`/admin/reports/${reportId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status }),
      });
      await loadReports();
    }, 'Không thể cập nhật trạng thái báo cáo');

  if (!isLoggedIn) {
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
          ['ekyc', 'Duyệt eKYC', (stats?.ekyc?.pendingLandlords || 0) + (stats?.ekyc?.pendingStudents || 0)],
          ['users', 'Quản lý User', 0],
          ['reports', 'Báo cáo vi phạm', stats?.reports?.pending || 0],
        ].map(([key, label, count]) => (
          <button key={key} className={`nav-btn ${tab === key ? 'active' : ''}`} onClick={() => { setActionErr(''); setTab(key); }}>
            <span>{label}</span>
            {count > 0 && <span className="nav-pill">{count}</span>}
          </button>
        ))}
        <div style={{ marginTop: 'auto' }}>
          <button className="nav-btn" onClick={logout} style={{ color: '#f87171' }}>Đăng xuất</button>
        </div>
      </aside>

      <main className="main">
        {actionErr && (
          <div className="error-banner" role="alert">
            <span>{actionErr}</span>
            <button className="sm secondary" onClick={() => setActionErr('')}>Đóng</button>
          </div>
        )}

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
                <div className="kpi-card clickable" onClick={() => setTab('ekyc')}>
                  <div>
                    <div className="stat-lbl">Kiểm duyệt eKYC</div>
                    <div className="stat-val">
                      {(stats.ekyc?.pendingLandlords || 0) + (stats.ekyc?.pendingStudents || 0)}
                    </div>
                    <div className="muted">
                      Chủ trọ: {stats.ekyc?.pendingLandlords || 0} | Sinh viên: {stats.ekyc?.pendingStudents || 0}
                    </div>
                  </div>
                  <div className="kpi-icon orange">🪪</div>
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
                            <button className="success sm" onClick={() => handleApproveRoom(item.id, true)}>Duyệt</button>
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
          <RoomsTab
            rooms={rooms}
            roomStatus={roomStatus}
            setRoomStatus={(val) => { setRoomPage(1); setRoomStatus(val); }}
            roomSearch={roomSearch}
            setRoomSearch={setRoomSearch}
            loadRooms={() => { setRoomPage(1); loadRooms(1, roomSearch); }}
            pagination={roomPagination}
            onPageChange={setRoomPage}
            onApprove={(id) => handleApproveRoom(id, false)}
            onReject={handleRejectRoom}
            onOpenImages={setModalImages}
          />
        )}

        {tab === 'ekyc' && (
          <KycTab
            ekyc={ekyc}
            kycStatus={kycStatus}
            setKycStatus={setKycStatus}
            loadEkyc={loadEkyc}
            loadKycImage={loadKycImage}
            onApproveLandlord={handleApproveLandlordEkyc}
            onRejectLandlord={handleRejectLandlordEkyc}
            onApproveStudent={handleApproveStudentEkyc}
            onRejectStudent={handleRejectStudentEkyc}
            onError={setActionErr}
          />
        )}

        {tab === 'users' && (
          <UsersTab
            users={users}
            userRole={userRole}
            setUserRole={(val) => { setUserPage(1); setUserRole(val); }}
            userStatus={userStatus}
            setUserStatus={(val) => { setUserPage(1); setUserStatus(val); }}
            userSearch={userSearch}
            setUserSearch={setUserSearch}
            loadUsers={() => { setUserPage(1); loadUsers(1, userSearch); }}
            pagination={userPagination}
            onPageChange={setUserPage}
            onUpdateStatus={handleUpdateUserStatus}
          />
        )}

        {tab === 'reports' && (
          <ReportsTab
            reports={reports}
            reportStatus={reportStatus}
            setReportStatus={(val) => { setReportPage(1); setReportStatus(val); }}
            pagination={reportPagination}
            onPageChange={setReportPage}
            onUpdateStatus={handleUpdateReportStatus}
          />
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
              {modalImages.images.map((i) => {
                const imgUrl = resolveUploadUrl(i.image_url);
                return (
                  <div key={i.id}>
                    <a href={imgUrl} target="_blank" rel="noreferrer"><img src={imgUrl} alt={modalImages.title} /></a>
                    <div className="muted">Upload: {i.created_at ? new Date(i.created_at).toLocaleString('vi-VN') : 'N/A'}</div>
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
