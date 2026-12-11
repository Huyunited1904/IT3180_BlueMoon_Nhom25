import { useState } from 'react';
import { useAuth } from '../context/AuthContext';

/**
 * Dữ liệu mẫu tạm thời theo seed chung (bluemoon_sql/02_bluemoon_seed_mvp.sql).
 * Sẽ thay bằng GET /api/households (docs/design/api-search.md) khi backend có module hộ gia đình.
 */
const MOCK_HOUSEHOLDS = [
  {
    id: 1,
    householdCode: 'HD001',
    apartmentCode: 'A-101',
    headOfHouseholdName: 'Nguyễn Văn An',
    contactPhone: '0901000001',
    area: 70.0,
    status: 'DANG_HOAT_DONG',
  },
  {
    id: 3,
    householdCode: 'HD003',
    apartmentCode: 'A-102',
    headOfHouseholdName: 'Phạm Văn Cường',
    contactPhone: '0901000005',
    area: 65.25,
    status: 'DANG_HOAT_DONG',
  },
  {
    id: 4,
    householdCode: 'HD004',
    apartmentCode: 'B-201',
    headOfHouseholdName: null,
    contactPhone: '0901000006',
    area: 80.5,
    status: 'DANG_HOAT_DONG',
  },
];

const areaFormatter = new Intl.NumberFormat('vi-VN', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
});

function formatArea(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) {
    return '—';
  }
  return `${areaFormatter.format(Number(value))} m²`;
}

export default function HouseholdsPage() {
  const { hasAnyPermission } = useAuth();
  const [keyword, setKeyword] = useState('');
  const canWriteHousehold = hasAnyPermission(['HOUSEHOLD_WRITE']);

  const filtered = MOCK_HOUSEHOLDS.filter((item) => {
    const q = keyword.trim().toLowerCase();
    if (!q) return true;
    return (
      item.householdCode.toLowerCase().includes(q) ||
      item.apartmentCode.toLowerCase().includes(q) ||
      (item.headOfHouseholdName || '').toLowerCase().includes(q)
    );
  });

  return (
    <div>
      <div className="alert alert-warn">
        <strong>Dữ liệu giả lập (Mock Data — Chờ API backend):</strong> Màn
        hình minh họa danh sách Hộ gia đình (US-04, US-15) theo hợp đồng{' '}
        <code>api-households.md</code> / <code>api-search.md</code> và seed chung{' '}
        <code>02_bluemoon_seed_mvp.sql</code>.
      </div>

      <div className="card">
        <div className="toolbar-row">
          <div className="field" style={{ flex: 1, minWidth: 240, marginBottom: 0 }}>
            <label htmlFor="hh-search">
              Tìm theo mã hộ, căn hộ hoặc tên chủ hộ
            </label>
            <input
              id="hh-search"
              type="text"
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Ví dụ: HD001, A-101, Nguyễn Văn An"
            />
          </div>

          {canWriteHousehold && (
            <div className="btn-row" style={{ alignItems: 'flex-end' }}>
              <button
                type="button"
                className="btn btn-primary"
                disabled
                title="Chờ backend triển khai POST /api/households"
              >
                + Thêm hộ gia đình (Chờ API)
              </button>
            </div>
          )}
        </div>

        <div style={{ marginTop: 16 }}>
          {filtered.length === 0 ? (
            <div className="alert alert-warn" style={{ marginBottom: 0 }}>
              Không tìm thấy hộ gia đình nào phù hợp với từ khóa &ldquo;{keyword}
              &rdquo;.
            </div>
          ) : (
            <div className="table-responsive">
              <table>
                <thead>
                  <tr>
                    <th>Mã hộ</th>
                    <th>Căn hộ</th>
                    <th>Chủ hộ hiện tại</th>
                    <th>SĐT liên hệ</th>
                    <th>Diện tích</th>
                    <th>Trạng thái</th>
                  </tr>
                </thead>
                <tbody>
                  {filtered.map((item) => (
                    <tr key={item.id}>
                      <td>{item.householdCode}</td>
                      <td>{item.apartmentCode}</td>
                      <td>{item.headOfHouseholdName || '—'}</td>
                      <td>{item.contactPhone}</td>
                      <td>{formatArea(item.area)}</td>
                      <td>
                        <span className="badge badge-success">
                          {item.status === 'DANG_HOAT_DONG'
                            ? 'Đang hoạt động'
                            : 'Ngừng hoạt động'}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
