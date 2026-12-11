import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const {
    login,
    isAuthenticated,
    checkingSession,
    isMockAuth,
    sessionMessage,
    clearSessionMessage,
  } = useAuth();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [formMessage, setFormMessage] = useState('');

  const redirectTo = location.state?.from || '/dashboard';

  if (checkingSession) {
    return (
      <div className="login-wrapper">
        <div className="card login-card">
          <h2>Đăng nhập BlueMoon</h2>
          <p style={{ color: '#475569', marginBottom: 0 }}>
            Đang kiểm tra phiên đăng nhập hiện tại...
          </p>
        </div>
      </div>
    );
  }

  if (isAuthenticated) {
    return <Navigate to={redirectTo} replace />;
  }

  async function handleSubmit(event) {
    event.preventDefault();
    clearSessionMessage();
    const errors = {};
    const trimmedUsername = username.trim();

    if (!trimmedUsername) {
      errors.username =
        'Tên đăng nhập không được để trống. Vui lòng nhập tài khoản được cấp.';
    }
    if (!password) {
      errors.password =
        'Mật khẩu không được để trống. Vui lòng nhập mật khẩu của bạn.';
    }

    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setFormMessage('Vui lòng kiểm tra thông tin đăng nhập đã nhập.');
      return;
    }

    setSubmitting(true);
    setFormMessage('');
    try {
      await login({ username: trimmedUsername, password });
      navigate(redirectTo, { replace: true });
    } catch (err) {
      setFieldErrors(err?.fieldErrors || {});
      setFormMessage(
        err?.message ||
          'Đăng nhập không thành công. Vui lòng kiểm tra lại thông tin.'
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="login-wrapper">
      <div className="card login-card">
        <h2>Đăng nhập BlueMoon</h2>
        <p style={{ color: '#475569', marginTop: 0 }}>
          Hệ thống quản lý cư dân và thu phí chung cư (Tài khoản nội bộ do Quản
          trị viên cấp).
        </p>

        {isMockAuth && (
          <div className="alert alert-warn">
            <strong>Chế độ Mock Auth (VITE_AUTH_MODE=mock):</strong> Đang bỏ
            qua API <code>POST /api/auth/login</code> để xem trước giao diện.
            Không dùng chế độ này để kết luận đã tích hợp xác thực thật. Thử
            nhập <code>admin</code>, <code>qlcudan01</code> hoặc{' '}
            <code>thuphi01</code>.
          </div>
        )}

        {sessionMessage && (
          <div className="alert alert-warn">{sessionMessage}</div>
        )}

        {formMessage && <div className="alert alert-danger">{formMessage}</div>}

        <form onSubmit={handleSubmit} noValidate>
          <div className="field">
            <label htmlFor="username">Tên đăng nhập *</label>
            <input
              id="username"
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="Ví dụ: admin, qlcudan01, thuphi01"
              autoComplete="username"
              disabled={submitting}
            />
            {fieldErrors.username && (
              <span className="field-error">{fieldErrors.username}</span>
            )}
          </div>

          <div className="field">
            <label htmlFor="password">Mật khẩu *</label>
            <input
              id="password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Nhập mật khẩu"
              autoComplete="current-password"
              disabled={submitting}
            />
            {fieldErrors.password && (
              <span className="field-error">{fieldErrors.password}</span>
            )}
          </div>

          <div className="btn-row">
            <button
              type="submit"
              className="btn btn-primary"
              style={{ width: '100%' }}
              disabled={submitting}
            >
              {submitting ? 'Đang đăng nhập...' : 'Đăng nhập'}
            </button>
          </div>
        </form>

        <div
          style={{
            marginTop: 14,
            paddingTop: 12,
            borderTop: '1px solid #dbe2ea',
            fontSize: 13,
            color: '#475569',
            display: 'flex',
            justifyContent: 'space-between',
            flexWrap: 'wrap',
            gap: 8,
          }}
        >
          <span>Không hỗ trợ đăng ký công khai (US-01).</span>
          <Link to="/api-test">Kiểm tra kết nối API</Link>
        </div>
      </div>
    </div>
  );
}
