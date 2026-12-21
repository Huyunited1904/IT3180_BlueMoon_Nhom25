import { useState } from 'react';
import { createUserApi } from '../api/authApi';
import { useAuth } from '../context/AuthContext';

const ROLE_OPTIONS = [
  { value: 'RESIDENT_MANAGER', label: 'Quản lý cư dân (RESIDENT_MANAGER)' },
  { value: 'FEE_COLLECTOR', label: 'Cán bộ thu phí (FEE_COLLECTOR)' },
  { value: 'ADMIN', label: 'Quản trị viên (ADMIN)' },
];

export default function UsersAdminPage() {
  const { isMockAuth } = useAuth();
  const [form, setForm] = useState({
    username: '',
    password: '',
    role: 'RESIDENT_MANAGER',
    fullName: '',
    phone: '',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [errorMsg, setErrorMsg] = useState('');
  const [createdUser, setCreatedUser] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setErrorMsg('');
    setCreatedUser(null);

    const errors = {};
    const trimmedUsername = form.username.trim();
    const trimmedName = form.fullName.trim();
    const trimmedPhone = form.phone.trim();

    if (!trimmedUsername) {
      errors.username = 'Tên đăng nhập không được để trống.';
    } else if (trimmedUsername.length < 3 || trimmedUsername.length > 50) {
      errors.username = 'Tên đăng nhập phải có từ 3 đến 50 ký tự.';
    }

    if (!form.password) {
      errors.password = 'Mật khẩu không được để trống.';
    } else if (form.password.length < 8) {
      errors.password = 'Mật khẩu phải có tối thiểu 8 ký tự.';
    }

    if (!form.role) {
      errors.role = 'Vui lòng chọn vai trò.';
    }

    if (!trimmedName) {
      errors.fullName = 'Họ và tên không được để trống.';
    } else if (trimmedName.length > 100) {
      errors.fullName = 'Họ và tên không được vượt quá 100 ký tự.';
    }

    if (trimmedPhone.length > 20) {
      errors.phone = 'Số điện thoại không được vượt quá 20 ký tự.';
    }

    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setErrorMsg('Vui lòng kiểm tra thông tin cấp tài khoản.');
      return;
    }

    if (isMockAuth) {
      setErrorMsg(
        'Đang ở chế độ Mock Auth nên không thể gọi POST /api/users.'
      );
      return;
    }

    setSubmitting(true);
    try {
      const { data } = await createUserApi(form);
      setCreatedUser(data);
      setForm({
        username: '',
        password: '',
        role: 'RESIDENT_MANAGER',
        fullName: '',
        phone: '',
      });
      setFieldErrors({});
    } catch (err) {
      setFieldErrors(err?.fieldErrors || {});
      setErrorMsg(err?.message || 'Cấp tài khoản không thành công.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div>
      <div className="card">
        <h2>Cấp tài khoản nội bộ (US-01 — POST /api/users)</h2>
        <p style={{ color: '#475569', marginTop: 0 }}>
          Chỉ Quản trị viên có quyền <code>USER_MANAGE</code> mới được cấp tài
          khoản mới. Mật khẩu ban đầu được băm bằng BCrypt tại backend và không
          tự cắt khoảng trắng.
        </p>

        {createdUser && (
          <div className="alert alert-success">
            Đã cấp tài khoản thành công: <strong>{createdUser.username}</strong>{' '}
            — {createdUser.fullName} (Vai trò:{' '}
            <code>{createdUser.role}</code>, ID #{createdUser.id}).
          </div>
        )}

        {errorMsg && <div className="alert alert-danger">{errorMsg}</div>}

        <form onSubmit={handleSubmit} noValidate>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="nu-username">Tên đăng nhập (3–50 ký tự) *</label>
              <input
                id="nu-username"
                type="text"
                maxLength={50}
                value={form.username}
                onChange={(e) =>
                  setForm((p) => ({ ...p, username: e.target.value }))
                }
                placeholder="Ví dụ: qlcudan02"
                autoComplete="off"
                disabled={submitting}
              />
              {fieldErrors.username && (
                <span className="field-error">{fieldErrors.username}</span>
              )}
            </div>

            <div className="field">
              <label htmlFor="nu-password">
                Mật khẩu ban đầu (tối thiểu 8 ký tự) *
              </label>
              <input
                id="nu-password"
                type="password"
                value={form.password}
                onChange={(e) =>
                  setForm((p) => ({ ...p, password: e.target.value }))
                }
                placeholder="Nhập mật khẩu ban đầu"
                autoComplete="new-password"
                disabled={submitting}
              />
              {fieldErrors.password && (
                <span className="field-error">{fieldErrors.password}</span>
              )}
            </div>

            <div className="field">
              <label htmlFor="nu-role">Vai trò *</label>
              <select
                id="nu-role"
                value={form.role}
                onChange={(e) =>
                  setForm((p) => ({ ...p, role: e.target.value }))
                }
                disabled={submitting}
              >
                {ROLE_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
              {fieldErrors.role && (
                <span className="field-error">{fieldErrors.role}</span>
              )}
            </div>

            <div className="field">
              <label htmlFor="nu-fullname">Họ và tên (tối đa 100 ký tự) *</label>
              <input
                id="nu-fullname"
                type="text"
                maxLength={100}
                value={form.fullName}
                onChange={(e) =>
                  setForm((p) => ({ ...p, fullName: e.target.value }))
                }
                placeholder="Ví dụ: Lê Minh Anh"
                disabled={submitting}
              />
              {fieldErrors.fullName && (
                <span className="field-error">{fieldErrors.fullName}</span>
              )}
            </div>

            <div className="field">
              <label htmlFor="nu-phone">Số điện thoại (tùy chọn)</label>
              <input
                id="nu-phone"
                type="text"
                maxLength={20}
                value={form.phone}
                onChange={(e) =>
                  setForm((p) => ({ ...p, phone: e.target.value }))
                }
                placeholder="Ví dụ: 0909123456"
                disabled={submitting}
              />
              {fieldErrors.phone && (
                <span className="field-error">{fieldErrors.phone}</span>
              )}
            </div>
          </div>

          <div className="btn-row">
            <button
              type="submit"
              className="btn btn-primary"
              disabled={submitting}
            >
              {submitting ? 'Đang cấp tài khoản...' : 'Cấp tài khoản nội bộ'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
