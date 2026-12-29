const REPORT_STATUSES = ['PENDING', 'INVESTIGATING', 'RESOLVED', 'DISMISSED'];

export default function ReportsTab({
  reports,
  reportStatus,
  setReportStatus,
  pagination,
  onPageChange,
  onUpdateStatus,
}) {
  const totalPages = Math.max(1, Math.ceil((pagination?.total || 0) / (pagination?.limit || 20)));
  const currentPage = pagination?.page || 1;
  return (
    <section>
      <h2>Báo cáo vi phạm</h2>
      <div className="toolbar">
        <select value={reportStatus} onChange={(e) => setReportStatus(e.target.value)}>
          <option value="">Tất cả trạng thái</option>
          {REPORT_STATUSES.map((s) => (
            <option key={s} value={s}>{s}</option>
          ))}
        </select>
      </div>
      <table>
        <thead>
          <tr>
            <th>ID</th>
            <th>Người báo cáo</th>
            <th>Đối tượng</th>
            <th>Lý do &amp; Mô tả</th>
            <th>Trạng thái</th>
            <th>Xử lý</th>
          </tr>
        </thead>
        <tbody>
          {reports.length === 0 ? (
            <tr>
              <td colSpan={6} className="muted" style={{ textAlign: 'center', padding: 20 }}>
                Không có báo cáo vi phạm nào.
              </td>
            </tr>
          ) : (
            reports.map((r) => (
              <tr key={r.id}>
                <td>#{r.id}</td>
                <td>
                  {r.reporter?.full_name || 'N/A'}
                  <div className="muted">{r.reporter?.email}</div>
                </td>
                <td>
                  {r.target_type || 'N/A'}
                  {r.target_id != null ? ` #${r.target_id}` : ''}
                </td>
                <td>
                  <b>{r.reason}</b>
                  <div className="muted">{r.description}</div>
                </td>
                <td>
                  <span className={`badge ${r.status}`}>{r.status}</span>
                </td>
                <td>
                  <select
                    value={r.status}
                    style={{ width: 'auto', margin: 0 }}
                    onChange={(e) => onUpdateStatus(r.id, e.target.value)}
                  >
                    {REPORT_STATUSES.map((s) => (
                      <option key={s} value={s}>{s}</option>
                    ))}
                  </select>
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
