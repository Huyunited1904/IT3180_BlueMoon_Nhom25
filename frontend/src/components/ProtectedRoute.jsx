import { Link, Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function ProtectedRoute({
  children,
  requiredPermissions = [],
}) {
  const { isAuthenticated, checkingSession, hasAnyPermission, user } =
    useAuth();
  const location = useLocation();

  if (checkingSession) {
    return (
      <div className="card">
        <p style={{ margin: 0 }}>
          Đang kiểm tra phiên đăng nhập với máy chủ...
        </p>
      </div>
    );
  }

  if (!isAuthenticated) {
    return (
      <Navigate
        to="/login"
        replace
        state={{ from: location.pathname + location.search }}
      />
    );
  }

  if (!hasAnyPermission(requiredPermissions)) {
    return (
      <div className="card">
        <h2>Không có quyền truy cập (403)</h2>
        <div className="alert alert-danger">
          Tài khoản <strong>{user?.username}</strong> (vai trò{' '}
          <code>{user?.role || 'N/A'}</code>) không có quyền truy cập chức năng
          này.
        </div>
        <p style={{ color: '#475569' }}>
          Yêu cầu ít nhất một quyền:{' '}
          <code>{requiredPermissions.join(', ')}</code>. Mọi thao tác dữ liệu
          vẫn được backend kiểm tra quyền độc lập.
        </p>
        <div className="btn-row">
          <Link to="/dashboard" className="btn btn-primary">
            Quay về Trang chính
          </Link>
        </div>
      </div>
    );
  }

  return children;
}
