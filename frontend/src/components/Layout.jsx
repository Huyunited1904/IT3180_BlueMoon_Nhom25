import { useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const MENU_ITEMS = [
  { to: '/dashboard', label: 'Trang chính', authOnly: true },
  {
    to: '/households',
    label: 'Hộ gia đình',
    authOnly: true,
    requiredPermissions: ['HOUSEHOLD_READ', 'HOUSEHOLD_WRITE'],
  },
  {
    to: '/residents',
    label: 'Cư dân & Biến động',
    authOnly: true,
    requiredPermissions: [
      'HOUSEHOLD_READ',
      'HOUSEHOLD_WRITE',
      'RESIDENT_CHANGE_WRITE',
    ],
  },
  {
    to: '/fees',
    label: 'Khoản thu & Chứng từ',
    authOnly: true,
    requiredPermissions: [
      'FEE_CONFIG',
      'PAYMENT_RECORD',
      'PAYMENT_CANCEL',
      'REPORT_VIEW',
    ],
  },
  {
    to: '/users',
    label: 'Cấp tài khoản (Admin)',
    authOnly: true,
    requiredPermissions: ['USER_MANAGE'],
  },
  { to: '/profile', label: 'Tài khoản & Mật khẩu', authOnly: true },
  { to: '/api-test', label: 'Thử gọi API (Health)', authOnly: false },
];

const PAGE_TITLES = {
  '/dashboard': 'Trang chính & Thống kê tài chính (US-16)',
  '/households': 'Quản lý Hộ gia đình (US-04, US-15)',
  '/residents': 'Cư dân & Biến động cư trú (US-05, US-06, US-07, US-15)',
  '/fees': 'Khoản thu, Đóng góp & Chứng từ (US-08..14)',
  '/users': 'Cấp tài khoản nội bộ (US-01 — Admin)',
  '/profile': 'Thông tin tài khoản & Đổi mật khẩu (US-03)',
  '/api-test': 'Kiểm tra kết nối React — Spring Boot — MySQL',
};

export default function Layout() {
  const location = useLocation();
  const navigate = useNavigate();
  const {
    user,
    isAuthenticated,
    isMockAuth,
    logout,
    hasAnyPermission,
  } = useAuth();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);
  const [logoutError, setLogoutError] = useState('');

  const title = PAGE_TITLES[location.pathname] || 'Hệ thống BlueMoon';

  const visibleMenu = MENU_ITEMS.filter((item) => {
    if (item.authOnly && !isAuthenticated) return false;
    if (item.requiredPermissions && !hasAnyPermission(item.requiredPermissions)) {
      return false;
    }
    return true;
  });

  async function handleLogout() {
    setLoggingOut(true);
    setLogoutError('');
    try {
      await logout();
      navigate('/login', { replace: true });
    } catch (err) {
      setLogoutError(
        err?.message ||
          'Đăng xuất không thành công. Phiên trên máy chủ có thể vẫn còn hiệu lực — vui lòng thử lại.'
      );
    } finally {
      setLoggingOut(false);
    }
  }

  return (
    <div className="app-shell">
      <aside className={`sidebar ${sidebarOpen ? 'sidebar-open' : ''}`}>
        <div className="brand">
          <div className="brand-row">
            <div>
              <h1>BlueMoon</h1>
              <span>Nhóm 25 • Quản lý chung cư</span>
            </div>
            <button
              type="button"
              className="btn-menu-close"
              onClick={() => setSidebarOpen(false)}
              aria-label="Đóng thanh điều hướng"
            >
              ✕
            </button>
          </div>
        </div>

        <nav className="nav-list" aria-label="Điều hướng chính">
          {visibleMenu.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              onClick={() => setSidebarOpen(false)}
              className={({ isActive }) =>
                isActive ? 'nav-link active' : 'nav-link'
              }
            >
              {item.label}
            </NavLink>
          ))}

          {!isAuthenticated && (
            <NavLink
              to="/login"
              onClick={() => setSidebarOpen(false)}
              className={({ isActive }) =>
                isActive ? 'nav-link active' : 'nav-link'
              }
            >
              Đăng nhập
            </NavLink>
          )}
        </nav>
      </aside>

      {sidebarOpen && (
        <div
          className="sidebar-backdrop"
          onClick={() => setSidebarOpen(false)}
          aria-hidden="true"
        />
      )}

      <div className="main-area">
        <header className="topbar">
          <div className="topbar-left">
            <button
              type="button"
              className="btn btn-menu-toggle"
              onClick={() => setSidebarOpen((prev) => !prev)}
              aria-label="Mở thanh điều hướng"
            >
              ☰ Menu
            </button>
            <div className="topbar-title">{title}</div>
          </div>

          <div className="topbar-meta">
            {isMockAuth ? (
              <span className="badge badge-warn">Auth: Mock</span>
            ) : (
              <span className="badge badge-success">Auth: API thật</span>
            )}

            {isAuthenticated ? (
              <>
                <span className="user-pill">
                  <strong>{user.fullName}</strong> ({user.role})
                </span>
                <button
                  type="button"
                  className="btn btn-sm"
                  onClick={handleLogout}
                  disabled={loggingOut}
                >
                  {loggingOut ? 'Đang thoát...' : 'Đăng xuất'}
                </button>
              </>
            ) : (
              <Link to="/login" className="btn btn-sm btn-primary">
                Đăng nhập
              </Link>
            )}
          </div>
        </header>

        <main className="content">
          {logoutError && (
            <div className="alert alert-danger no-print" role="alert">
              <div style={{ marginBottom: 8 }}>
                <strong>Đăng xuất không thành công:</strong> {logoutError}
              </div>
              <div className="btn-row">
                <button
                  type="button"
                  className="btn btn-sm btn-primary"
                  onClick={handleLogout}
                  disabled={loggingOut}
                >
                  {loggingOut ? 'Đang thử lại...' : 'Thử đăng xuất lại'}
                </button>
                <button
                  type="button"
                  className="btn btn-sm"
                  onClick={() => setLogoutError('')}
                  disabled={loggingOut}
                >
                  Đóng thông báo
                </button>
              </div>
            </div>
          )}
          <Outlet />
        </main>
      </div>
    </div>
  );
}
