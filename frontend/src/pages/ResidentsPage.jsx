import { useState } from 'react';
import { useAuth } from '../context/AuthContext';

/**
 * Dữ liệu mẫu tạm thời khớp DTO lịch sử trong docs/design/api-search.md
 * và mã định danh trong seed chung bluemoon_sql/02_bluemoon_seed_mvp.sql.
 */
const MOCK_HISTORY = [
  {
    eventId: 10,
    eventType: 'TEMPORARY_RESIDENCE',
    eventLabel: 'Tạm trú',
    residentCode: 'CD003',
    fullName: 'Phạm Văn Cường',
    householdCode: 'HD001',
    effectiveDate: '2026-12-10',
    endDate: null,
  },
  {
    eventId: 9,
    eventType: 'TEMPORARY_ABSENCE',
    eventLabel: 'Tạm vắng',
    residentCode: 'CD001',
    fullName: 'Nguyễn Văn An',
    householdCode: 'HD001',
    effectiveDate: '2026-11-12',
    endDate: '2026-11-15',
  },
  {
    eventId: 2,
    eventType: 'MOVE_OUT',
    eventLabel: 'Chuyển đi',
    residentCode: 'CD002',
    fullName: 'Trần Thị Bình',
    householdCode: 'HD001',
    effectiveDate: '2026-12-01',
    endDate: null,
  },
  {
    eventId: 1,
    eventType: 'MOVE_IN',
    eventLabel: 'Chuyển đến',
    residentCode: 'CD001',
    fullName: 'Nguyễn Văn An',
    householdCode: 'HD001',
    effectiveDate: '2025-01-01',
    endDate: null,
  },
];

const TEMPORARY_EVENT_TYPES = new Set([
  'TEMPORARY_RESIDENCE',
  'TEMPORARY_ABSENCE',
]);

function formatHistoryEndDate(eventType, endDate) {
  if (!TEMPORARY_EVENT_TYPES.has(eventType)) {
    return '—';
  }
  return endDate || 'Chưa xác định';
}

export default function ResidentsPage() {
  const { hasAnyPermission } = useAuth();
  const canWriteMovement = hasAnyPermission(['RESIDENT_CHANGE_WRITE']);

  const [householdId, setHouseholdId] = useState('1');
  const [recordType, setRecordType] = useState('TEMPORARY_ABSENCE');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [locationAddress, setLocationAddress] = useState('');
  const [reason, setReason] = useState('');
  const [validationMsg, setValidationMsg] = useState('');
  const [validationOk, setValidationOk] = useState(false);

  function handleValidateSample(event) {
    event.preventDefault();
    setValidationOk(false);

    if (!householdId) {
      setValidationMsg(
        'Hộ gia đình liên quan là bắt buộc theo hợp đồng API US-07. Vui lòng chọn hộ.'
      );
      return;
    }
    if (!startDate) {
      setValidationMsg(
        'Ngày bắt đầu không được để trống. Vui lòng chọn ngày bắt đầu hợp lệ.'
      );
      return;
    }
    if (endDate && endDate < startDate) {
      setValidationMsg(
        'Ngày kết thúc không được nhỏ hơn ngày bắt đầu. Vui lòng chọn lại khoảng thời gian hợp lệ.'
      );
      return;
    }
    if (locationAddress.trim().length > 255) {
      setValidationMsg('Địa chỉ liên quan không được vượt quá 255 ký tự.');
      return;
    }
    if (reason.trim().length > 255) {
      setValidationMsg('Lý do đăng ký không được vượt quá 255 ký tự.');
      return;
    }

    setValidationOk(true);
    setValidationMsg(
      'Dữ liệu biểu mẫu tạm trú/tạm vắng hợp lệ theo api-temporary-residences.md (chưa gọi POST /api/temporary-residences do backend chưa triển khai).'
    );
  }

  return (
    <div>
      <div className="alert alert-warn">
        <strong>Dữ liệu giả lập (Mock Data — Chờ API backend):</strong> Minh
        họa lịch sử biến động cư trú (US-06, US-07, US-15) và kiểm tra ràng buộc
        biểu mẫu theo <code>api-temporary-residences.md</code> &amp;{' '}
        <code>api-search.md</code>.
      </div>

      {canWriteMovement ? (
        <div className="card">
          <h3>Kiểm tra nhanh biểu mẫu Tạm trú / Tạm vắng (US-07)</h3>
          {validationMsg && (
            <div
              className={`alert ${validationOk ? 'alert-success' : 'alert-danger'}`}
            >
              {validationMsg}
            </div>
          )}
          <form onSubmit={handleValidateSample} noValidate>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="res-household">Hộ liên quan *</label>
                <select
                  id="res-household"
                  value={householdId}
                  onChange={(e) => setHouseholdId(e.target.value)}
                >
                  <option value="1">HD001 — Căn hộ A-101</option>
                  <option value="3">HD003 — Căn hộ A-102</option>
                  <option value="4">HD004 — Căn hộ B-201</option>
                </select>
              </div>
              <div className="field">
                <label htmlFor="res-type">Loại đăng ký *</label>
                <select
                  id="res-type"
                  value={recordType}
                  onChange={(e) => setRecordType(e.target.value)}
                >
                  <option value="TEMPORARY_RESIDENCE">Tạm trú</option>
                  <option value="TEMPORARY_ABSENCE">Tạm vắng</option>
                </select>
              </div>
              <div className="field">
                <label htmlFor="res-start">Ngày bắt đầu *</label>
                <input
                  id="res-start"
                  type="date"
                  value={startDate}
                  onChange={(e) => setStartDate(e.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="res-end">Ngày kết thúc (nếu có)</label>
                <input
                  id="res-end"
                  type="date"
                  value={endDate}
                  onChange={(e) => setEndDate(e.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="res-location">
                  Địa chỉ liên quan (tối đa 255 ký tự)
                </label>
                <input
                  id="res-location"
                  type="text"
                  maxLength={255}
                  value={locationAddress}
                  onChange={(e) => setLocationAddress(e.target.value)}
                  placeholder="Ví dụ: TP. Đà Nẵng"
                />
              </div>
              <div className="field">
                <label htmlFor="res-reason">Lý do (tối đa 255 ký tự)</label>
                <input
                  id="res-reason"
                  type="text"
                  maxLength={255}
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder="Ví dụ: Đi công tác ngắn ngày"
                />
              </div>
            </div>

            <div className="btn-row">
              <button type="submit" className="btn btn-primary">
                Kiểm tra hợp lệ
              </button>
            </div>
          </form>
        </div>
      ) : (
        <div className="alert alert-info">
          Tài khoản hiện tại chỉ có quyền tra cứu lịch sử (
          <code>HOUSEHOLD_READ</code>), không có quyền ghi biến động (
          <code>RESIDENT_CHANGE_WRITE</code>), nên biểu mẫu ghi nhận được ẩn.
        </div>
      )}

      <div className="card">
        <h3>Lịch sử biến động cư trú mẫu (US-15)</h3>
        <div className="table-responsive">
          <table>
            <thead>
              <tr>
                <th>Mã CD</th>
                <th>Họ và tên</th>
                <th>Hộ liên quan</th>
                <th>Loại biến động</th>
                <th>Ngày hiệu lực / Bắt đầu</th>
                <th>Ngày kết thúc</th>
              </tr>
            </thead>
            <tbody>
              {MOCK_HISTORY.map((ev) => (
                <tr key={`${ev.eventType}-${ev.eventId}`}>
                  <td>{ev.residentCode}</td>
                  <td>{ev.fullName}</td>
                  <td>{ev.householdCode}</td>
                  <td>
                    <span
                      className={`badge ${
                        TEMPORARY_EVENT_TYPES.has(ev.eventType)
                          ? 'badge-info'
                          : 'badge-success'
                      }`}
                    >
                      {ev.eventLabel}
                    </span>
                  </td>
                  <td>{ev.effectiveDate}</td>
                  <td>{formatHistoryEndDate(ev.eventType, ev.endDate)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
