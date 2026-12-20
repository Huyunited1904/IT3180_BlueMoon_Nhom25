import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

// Dữ liệu giả lập — sẽ thay bằng API thống kê (US-16) khi backend triển khai.
const MOCK_SUMMARY = [
  { label: 'Tổng số hộ gia đình', value: '120 hộ' },
  { label: 'Tổng số cư dân đang cư trú', value: '415 người' },
  { label: 'Phí bắt buộc phải thu (11/2026)', value: '84.000.000 đ' },
  { label: 'Phí bắt buộc đã thu (11/2026)', value: '62.500.000 đ' },
  { label: 'Phí bắt buộc còn thiếu', value: '21.500.000 đ' },
  { label: 'Đóng góp tự nguyện (tách riêng)', value: '12.000.000 đ' },
];

export default function DashboardPage() {
  const { user, hasAnyPermission, isMockAuth } = useAuth();

  return (
    <div>
      <div className="alert alert-warn">
        <strong>Lưu ý dữ liệu giả (Mock Data):</strong> Các số liệu tổng quan
        dưới đây chỉ minh họa bố cục màn hình chính (US-16 chưa có endpoint
        backend). Phần <strong>Xác thực ({isMockAuth ? 'đang bật Mock' : 'API thật'})</strong>{' '}
        và <Link to="/api-test">Thử gọi API (Health)</Link> đã hỗ trợ kết nối
        trực tiếp Spring Boot &amp; MySQL.
      </div>

      <div className="card">
        <h3>Xin chào, {user?.fullName}</h3>
        <p style={{ marginBottom: 12, color: '#475569' }}>
          Vai trò hiện tại: <strong>{user?.role}</strong> — Giao diện chỉ hiển
          thị các mục phù hợp với quyền được cấp từ backend.
        </p>

        <div className="btn-row">
          <Link to="/api-test" className="btn btn-primary">
            Kiểm tra kết nối Backend &amp; MySQL
          </Link>
          <Link to="/profile" className="btn">
            Tài khoản &amp; Đổi mật khẩu (API thật)
          </Link>
          {hasAnyPermission(['HOUSEHOLD_READ', 'HOUSEHOLD_WRITE']) && (
            <Link to="/households" className="btn">
              Hộ gia đình (Mock)
            </Link>
          )}
          {hasAnyPermission([
            'HOUSEHOLD_READ',
            'HOUSEHOLD_WRITE',
            'RESIDENT_CHANGE_WRITE',
          ]) && (
            <Link to="/residents" className="btn">
              Cư dân &amp; Biến động (API thật)
            </Link>
          )}
          {hasAnyPermission([
            'FEE_CONFIG',
            'PAYMENT_RECORD',
            'PAYMENT_CANCEL',
            'REPORT_VIEW',
          ]) && (
            <Link to="/fees" className="btn">
              Khoản thu &amp; Kỳ thu (API thật)
            </Link>
          )}
        </div>
      </div>

      <div className="grid-cards">
        {MOCK_SUMMARY.map((item) => (
          <div key={item.label} className="stat-card">
            <div className="stat-label">{item.label}</div>
            <div className="stat-value">{item.value}</div>
          </div>
        ))}
      </div>
    </div>
  );
}
