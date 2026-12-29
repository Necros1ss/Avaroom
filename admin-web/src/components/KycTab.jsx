import { useEffect, useRef, useState } from 'react';

export default function KycTab({
  ekyc,
  kycStatus,
  setKycStatus,
  loadEkyc,
  loadKycImage,
  onApproveLandlord,
  onRejectLandlord,
  onApproveStudent,
  onRejectStudent,
  onError,
}) {
  const [viewer, setViewer] = useState(null);
  const [loadingImg, setLoadingImg] = useState(false);
  const mountedRef = useRef(true);
  const reqSeqRef = useRef(0);

  const revokeViewerUrls = (v) => {
    if (v?.frontUrl) URL.revokeObjectURL(v.frontUrl);
    if (v?.backUrl) URL.revokeObjectURL(v.backUrl);
  };

  const closeViewer = () => {
    revokeViewerUrls(viewer);
    setViewer(null);
  };

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      reqSeqRef.current += 1;
    };
  }, []);

  useEffect(() => {
    return () => revokeViewerUrls(viewer);
  }, [viewer]);

  const handleOpenLandlordImages = async (item) => {
    const seq = ++reqSeqRef.current;
    setLoadingImg(true);
    try {
      const userId = item.user_id || item.user?.id;
      const [frontRes, backRes] = await Promise.allSettled([
        item.identity_card_front ? loadKycImage(userId, 'front') : Promise.resolve(null),
        item.identity_card_back ? loadKycImage(userId, 'back') : Promise.resolve(null),
      ]);
      const frontUrl = frontRes.status === 'fulfilled' ? frontRes.value : null;
      const backUrl = backRes.status === 'fulfilled' ? backRes.value : null;

      if (!mountedRef.current || seq !== reqSeqRef.current) {
        if (frontUrl) URL.revokeObjectURL(frontUrl);
        if (backUrl) URL.revokeObjectURL(backUrl);
        return;
      }

      if (!frontUrl && !backUrl && (frontRes.status === 'rejected' || backRes.status === 'rejected')) {
        const err = frontRes.status === 'rejected' ? frontRes.reason : backRes.reason;
        onError?.(err?.message || 'Không thể tải ảnh CCCD');
        return;
      }

      setViewer({
        title: `CCCD - ${item.user?.full_name || `User #${userId}`}`,
        idNumber: item.identity_card_number,
        frontUrl,
        backUrl,
      });
    } catch (err) {
      if (mountedRef.current && seq === reqSeqRef.current) {
        onError?.(err.message || 'Không thể tải ảnh CCCD');
      }
    } finally {
      if (mountedRef.current && seq === reqSeqRef.current) {
        setLoadingImg(false);
      }
    }
  };

  const landlords = ekyc?.landlords || [];
  const students = ekyc?.students || [];

  return (
    <section>
      <h2>Duyệt eKYC Chủ trọ &amp; Sinh viên</h2>
      <div className="toolbar">
        <select value={kycStatus} onChange={(e) => setKycStatus(e.target.value)}>
          <option value="pending">Chờ duyệt (pending)</option>
          <option value="all">Tất cả</option>
        </select>
        <button onClick={loadEkyc}>Làm mới</button>
      </div>

      <h3 style={{ marginTop: 8 }}>Chủ trọ ({landlords.length})</h3>
      <table style={{ marginBottom: 24 }}>
        <thead>
          <tr>
            <th>User ID</th>
            <th>Chủ trọ</th>
            <th>Số CCCD</th>
            <th>Trạng thái</th>
            <th>Ảnh CCCD</th>
            <th>Hành động</th>
          </tr>
        </thead>
        <tbody>
          {landlords.length === 0 ? (
            <tr>
              <td colSpan={6} className="muted" style={{ textAlign: 'center', padding: 18 }}>
                Không có hồ sơ eKYC chủ trọ nào.
              </td>
            </tr>
          ) : (
            landlords.map((item) => {
              const userId = item.user_id || item.user?.id;
              return (
                <tr key={userId}>
                  <td>#{userId}</td>
                  <td>
                    <b>{item.user?.full_name || 'N/A'}</b>
                    <div className="muted">{item.user?.email}</div>
                    <div className="muted">{item.user?.phone_number}</div>
                  </td>
                  <td>{item.identity_card_number || 'Chưa trích xuất'}</td>
                  <td>
                    <span className={`badge ${item.user?.status || 'INACTIVE'}`}>
                      {item.user?.status || 'INACTIVE'}
                    </span>
                    {item.kyc_rejection_reason && (
                      <div className="muted" style={{ color: 'var(--danger)' }}>
                        {item.kyc_rejection_reason}
                      </div>
                    )}
                  </td>
                  <td>
                    <button
                      className="secondary sm"
                      disabled={loadingImg}
                      onClick={() => handleOpenLandlordImages(item)}
                    >
                      {loadingImg ? 'Đang tải...' : 'Xem CCCD'}
                    </button>
                  </td>
                  <td>
                    {item.user?.status !== 'ACTIVE' && (
                      <button className="success sm" onClick={() => onApproveLandlord(userId)}>
                        Duyệt
                      </button>
                    )}
                    <button className="danger sm" onClick={() => onRejectLandlord(userId)}>
                      Từ chối
                    </button>
                  </td>
                </tr>
              );
            })
          )}
        </tbody>
      </table>

      <h3>Sinh viên ({students.length})</h3>
      <table>
        <thead>
          <tr>
            <th>User ID</th>
            <th>Sinh viên</th>
            <th>MSSV</th>
            <th>Xác thực</th>
            <th>Hành động</th>
          </tr>
        </thead>
        <tbody>
          {students.length === 0 ? (
            <tr>
              <td colSpan={5} className="muted" style={{ textAlign: 'center', padding: 18 }}>
                Không có hồ sơ thẻ sinh viên nào.
              </td>
            </tr>
          ) : (
            students.map((item) => {
              const userId = item.user_id || item.user?.id;
              return (
                <tr key={userId}>
                  <td>#{userId}</td>
                  <td>
                    <b>{item.user?.full_name || 'N/A'}</b>
                    <div className="muted">{item.user?.email}</div>
                  </td>
                  <td>{item.student_code || 'N/A'}</td>
                  <td>
                    <span className={`badge ${item.is_edu_verified ? 'APPROVED' : 'PENDING'}`}>
                      {item.is_edu_verified ? 'VERIFIED' : 'PENDING'}
                    </span>
                  </td>
                  <td>
                    {!item.is_edu_verified && (
                      <button className="success sm" onClick={() => onApproveStudent(userId)}>
                        Duyệt
                      </button>
                    )}
                    <button className="danger sm" onClick={() => onRejectStudent(userId)}>
                      Từ chối
                    </button>
                  </td>
                </tr>
              );
            })
          )}
        </tbody>
      </table>

      {viewer && (
        <div className="modal" onClick={closeViewer}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <div>
                <h3 style={{ margin: 0 }}>{viewer.title}</h3>
                {viewer.idNumber && <div className="muted">Số CCCD: {viewer.idNumber}</div>}
              </div>
              <button className="secondary sm" onClick={closeViewer}>
                Đóng
              </button>
            </div>
            <div className="img-grid">
              {viewer.frontUrl && (
                <div>
                  <div className="muted" style={{ marginBottom: 4 }}>Mặt trước</div>
                  <img src={viewer.frontUrl} alt="CCCD mặt trước" />
                </div>
              )}
              {viewer.backUrl && (
                <div>
                  <div className="muted" style={{ marginBottom: 4 }}>Mặt sau</div>
                  <img src={viewer.backUrl} alt="CCCD mặt sau" />
                </div>
              )}
              {!viewer.frontUrl && !viewer.backUrl && (
                <div className="muted">Không có ảnh CCCD để hiển thị.</div>
              )}
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
