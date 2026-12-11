import { apiRequest, clearCsrfToken, fetchCsrfToken } from './httpClient';

/**
 * Các lời gọi API xác thực và tài khoản cá nhân khớp với:
 * - docs/design/api.md
 * - nhánh feature/auth-and-audit (AuthController, UserController, SecurityConfig)
 */

export async function loginApi({ username, password }, { signal } = {}) {
  // Đảm bảo có CSRF token mới nhất trước khi gửi POST /api/auth/login.
  await fetchCsrfToken({ signal, force: true });

  const response = await apiRequest('/api/auth/login', {
    method: 'POST',
    body: { username, password },
    signal,
    skipAuthEvent: true,
  });

  // Session mới sau đăng nhập đã xoay vòng CSRF token → xóa cache và lấy token mới ngay.
  clearCsrfToken();
  await fetchCsrfToken({ signal, force: true }).catch(() => {});
  return response;
}

export async function logoutApi({ signal } = {}) {
  try {
    const response = await apiRequest('/api/auth/logout', {
      method: 'POST',
      signal,
      skipAuthEvent: true,
    });
    return response;
  } finally {
    clearCsrfToken();
    await fetchCsrfToken({ signal, force: true }).catch(() => {});
  }
}

export function fetchCurrentUserApi({ signal } = {}) {
  return apiRequest('/api/users/me', {
    method: 'GET',
    signal,
    skipAuthEvent: true,
  });
}

export function changePasswordApi(
  { currentPassword, newPassword, confirmPassword },
  { signal } = {}
) {
  return apiRequest('/api/users/me/password', {
    method: 'PUT',
    body: { currentPassword, newPassword, confirmPassword },
    signal,
  });
}
