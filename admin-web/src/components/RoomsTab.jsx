import { resolveUploadUrl } from '../api';

export default function RoomsTab({
  rooms,
  roomStatus,
  setRoomStatus,
  roomSearch,
  setRoomSearch,
  loadRooms,
  pagination,
  onPageChange,
  onApprove,
  onReject,
  onOpenImages,
}) {
  const totalPages = Math.max(1, Math.ceil((pagination?.total || 0) / (pagination?.limit || 20)));
  const currentPage = pagination?.page || 1;
  return (
    <section>
      <h2>Duyệt tin đăng</h2>
      <div className="toolbar">
        <select value={roomStatus} onChange={(e) => setRoomStatus(e.target.value)}>
          <option value="PENDING">Chờ duyệt (PENDING)</option>
          <option value="APPROVED">Đã duyệt (APPROVED)</option>
          <option value="REJECTED">Từ chối (REJECTED)</option>
          <option value="">Tất cả</option>
        </select>
        <input
          placeholder="Tìm tiêu đề, địa chỉ..."
          value={roomSearch}
          onChange={(e) => setRoomSearch(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && loadRooms()}
        />
        <button onClick={loadRooms}>Lọc</button>
      </div>
      <table>
        <thead>
          <tr>
            <th>ID</th>
            <th>Tiêu đề &amp; Địa chỉ</th>
            <th>Giá</th>
            <th>Ảnh phòng</th>
            <th>Trạng thái</th>
            <th>Hành động</th>
          </tr>
        </thead>
        <tbody>
          {rooms.length === 0 ? (
            <tr>
              <td colSpan={6} className="muted" style={{ textAlign: 'center', padding: 20 }}>
                Không có tin đăng nào phù hợp.
              </td>
            </tr>
          ) : (
            rooms.map((r) => (
              <tr key={r.id}>
                <td>#{r.id}</td>
                <td>
                  <b>{r.title}</b>
                  <div className="muted">
                    {[r.street_address, r.district].filter(Boolean).join(', ') || 'Chưa có địa chỉ'}
                  </div>
                  <div className="muted">
                    Chủ trọ: {r.landlord?.full_name || 'N/A'} ({r.landlord?.phone_number || 'N/A'})
                  </div>
                  {r.rejection_reason && (
                    <div className="muted" style={{ color: 'var(--danger)' }}>
                      Lý do từ chối: {r.rejection_reason}
                    </div>
                  )}
                </td>
                <td>{Number(r.price || 0).toLocaleString()}đ</td>
                <td>
                  {(r.images || []).slice(0, 2).map((img) => (
                    <img
                      key={img.id}
                      className="thumb"
                      alt={r.title}
                      src={resolveUploadUrl(img.image_url)}
                      onClick={() => onOpenImages({ title: r.title, images: r.images })}
                    />
                  ))}
                  <div className="muted">{(r.images || []).length} ảnh</div>
                </td>
                <td>
                  <span className={`badge ${r.approval_status}`}>{r.approval_status}</span>
                </td>
                <td>
                  {r.approval_status !== 'APPROVED' && (
                    <button className="success sm" onClick={() => onApprove(r.id)}>
                      Duyệt
                    </button>
                  )}
                  {r.approval_status !== 'REJECTED' && (
                    <button className="danger sm" onClick={() => onReject(r.id)}>
                      Từ chối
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
