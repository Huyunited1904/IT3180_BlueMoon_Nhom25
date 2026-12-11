import { useState } from 'react';
import { changePasswordApi } from '../api/authApi';
import { useAuth } from '../context/AuthContext';

export default function ProfilePage() {
  const { user, isMockAuth, refreshSession } = useAuth();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [errorMsg, setErrorMsg] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  async function handleChangePassword(event) {
    event.preventDefault();
    setErrorMsg('');
    setSuccessMsg('');

    const errors = {};
    if (!currentPassword) {
      errors.currentPassword = 'Vui lòng nhập mật khẩu hiện tại.';
    }
    if (!newPassword) {
      errors.newPassword = 'Vui lòng nhập mật khẩu mới.';
    } else if (newPassword.length < 8) {
      errors.newPassword = 'Mật khẩu mới phải có tối thiểu 8 ký tự.';
    }
    if (!confirmPassword) {
      errors.confirmPassword = 'Vui lòng xác nhận lại mật khẩu mới.';
    } else if (newPassword && confirmPassword !== newPassword) {
      errors.confirmPassword = 'Mật khẩu xác nhận không khớp với mật khẩu mới.';
    }

    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    if (isMockAuth) {
      setErrorMsg(
        'Đang ở chế độ Mock Auth nên không thể gọi PUT /api/users/me/password.'
      );
      return;
    }

    setSubmitting(true);
    try {
      const { data } = await changePasswordApi({
        currentPassword,
        newPassword,
        confirmPassword,
      });
      setSuccessMsg(
        data?.message ||
          'Đổi mật khẩu thành công. Các phiên đăng nhập khác đã được đăng xuất.'
      );
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setFieldErrors({});
    } catch (err) {
      setFieldErrors(err?.fieldErrors || {});
      setErrorMsg(err?.message || 'Đổi mật khẩu không thành công.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div>
      <div className="card">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: 10,
          }}
        >
          <h2 style={{ marginBottom: 8 }}>Thông tin tài khoản (US-03)</h2>
          <button
            type="button"
            className="btn"
            onClick={() => refreshSession()}
          >
            Tải lại từ GET /api/users/me
          </button>
        </div>

        <div className="grid-cards" style={{ marginTop: 12 }}>
          <div className="stat-card">
            <div className="stat-label">Tên đăng nhập</div>
            <div className="stat-value" style={{ fontSize: 18 }}>
              {user?.username || '—'}
            </div>
          </div>
          <div className="stat-card">
            <div className="stat-label">Họ và tên</div>
            <div className="stat-value" style={{ fontSize: 18 }}>
              {user?.fullName || '—'}
            </div>
          </div>
          <div className="stat-card">
            <div className="stat-label">Vai trò</div>
            <div className="stat-value" style={{ fontSize: 18 }}>
              <span className="badge badge-success">{user?.role || '—'}</span>
            </div>
          </div>
          <div className="stat-card">
            <div className="stat-label">Số điện thoại</div>
            <div className="stat-value" style={{ fontSize: 18 }}>
              {user?.phone || '—'}
            </div>
          </div>
        </div>

        <div>
          <strong>Danh sách quyền được cấp từ backend:</strong>
          <div className="btn-row" style={{ marginTop: 8 }}>
            {user?.permissions?.length > 0 ? (
              user.permissions.map((perm) => (
                <span key={perm} className="badge badge-info">
                  {perm}
                </span>
              ))
            ) : (
              <span style={{ color: '#475569' }}>Chưa có danh sách quyền.</span>
            )}
          </div>
        </div>
      </div>

      <div className="card">
        <h3>Đổi mật khẩu (PUT /api/users/me/password)</h3>
        {successMsg && <div className="alert alert-success">{successMsg}</div>}
        {errorMsg && <div className="alert alert-danger">{errorMsg}</div>}

        <form onSubmit={handleChangePassword} noValidate>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="cur-pw">Mật khẩu hiện tại *</label>
              <input
                id="cur-pw"
                type="password"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                autoComplete="current-password"
                disabled={submitting}
              />
              {fieldErrors.currentPassword && (
                <span className="field-error">
                  {fieldErrors.currentPassword}
                </span>
              )}
            </div>

            <div className="field">
              <label htmlFor="new-pw">Mật khẩu mới (tối thiểu 8 ký tự) *</label>
              <input
                id="new-pw"
                type="password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                autoComplete="new-password"
                disabled={submitting}
              />
              {fieldErrors.newPassword && (
                <span className="field-error">{fieldErrors.newPassword}</span>
              )}
            </div>

            <div className="field">
              <label htmlFor="confirm-pw">Xác nhận mật khẩu mới *</label>
              <input
                id="confirm-pw"
                type="password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                autoComplete="new-password"
                disabled={submitting}
              />
              {fieldErrors.confirmPassword && (
                <span className="field-error">
                  {fieldErrors.confirmPassword}
                </span>
              )}
            </div>
          </div>

          <div className="btn-row">
            <button
              type="submit"
              className="btn btn-primary"
              disabled={submitting}
            >
              {submitting ? 'Đang cập nhật...' : 'Đổi mật khẩu'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
