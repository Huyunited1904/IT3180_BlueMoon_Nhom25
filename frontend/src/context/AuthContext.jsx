import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react';
import {
  fetchCurrentUserApi,
  loginApi,
  logoutApi,
} from '../api/authApi';
import { onUnauthorized } from '../api/httpClient';

const AuthContext = createContext(null);

/**
 * Chế độ xác thực:
 * - Mặc định 'api': gọi trực tiếp backend (POST /api/auth/login, GET /api/users/me, POST /api/auth/logout).
 * - Chỉ chuyển sang 'mock' khi cấu hình tường minh VITE_AUTH_MODE=mock (phục vụ xem UI khi chưa bật backend).
 * Tuyệt đối không lưu mật khẩu hay mã phiên vào localStorage.
 */
export const AUTH_MODE =
  (import.meta.env.VITE_AUTH_MODE || 'api').toLowerCase() === 'mock'
    ? 'mock'
    : 'api';

const MOCK_USERS = {
  admin: {
    id: 1,
    username: 'admin',
    fullName: 'Quản trị viên (Mock)',
    phone: '0901000001',
    role: 'ADMIN',
    permissions: [
      'USER_MANAGE',
      'HOUSEHOLD_READ',
      'HOUSEHOLD_WRITE',
      'RESIDENT_CHANGE_WRITE',
      'FEE_CONFIG',
      'PAYMENT_RECORD',
      'PAYMENT_CANCEL',
      'REPORT_VIEW',
      'AUDIT_LOG_VIEW',
    ],
  },
  qlcudan01: {
    id: 2,
    username: 'qlcudan01',
    fullName: 'Cán bộ Quản lý Cư dân (Mock)',
    phone: '0901000002',
    role: 'RESIDENT_MANAGER',
    permissions: ['HOUSEHOLD_READ', 'HOUSEHOLD_WRITE', 'RESIDENT_CHANGE_WRITE'],
  },
  thuphi01: {
    id: 3,
    username: 'thuphi01',
    fullName: 'Cán bộ Thu phí (Mock)',
    phone: '0901000003',
    role: 'FEE_COLLECTOR',
    permissions: [
      'HOUSEHOLD_READ',
      'FEE_CONFIG',
      'PAYMENT_RECORD',
      'PAYMENT_CANCEL',
      'REPORT_VIEW',
    ],
  },
};

function normalizeUser(rawUser) {
  if (!rawUser || typeof rawUser !== 'object' || !rawUser.username) {
    return null;
  }
  return {
    id: rawUser.id ?? null,
    username: rawUser.username,
    fullName: rawUser.fullName || rawUser.username,
    phone: rawUser.phone || null,
    role: rawUser.role || '',
    permissions: Array.isArray(rawUser.permissions) ? rawUser.permissions : [],
  };
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [checkingSession, setCheckingSession] = useState(AUTH_MODE === 'api');
  const [sessionMessage, setSessionMessage] = useState('');

  const refreshSession = useCallback(async ({ signal } = {}) => {
    if (AUTH_MODE === 'mock') {
      setCheckingSession(false);
      return null;
    }

    setCheckingSession(true);
    try {
      const { data } = await fetchCurrentUserApi({ signal });
      const normalized = normalizeUser(data);
      setUser(normalized);
      return normalized;
    } catch (err) {
      if (err?.aborted) {
        return null;
      }
      setUser(null);
      if (err?.status === 0) {
        setSessionMessage(
          'Không thể kiểm tra phiên đăng nhập do mất kết nối tới backend.'
        );
      }
      return null;
    } finally {
      if (!signal?.aborted) {
        setCheckingSession(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    refreshSession({ signal: controller.signal });
    return () => controller.abort();
  }, [refreshSession]);

  useEffect(() => {
    return onUnauthorized((err) => {
      setUser(null);
      setSessionMessage(
        err?.message ||
          'Phiên đăng nhập không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại.'
      );
    });
  }, []);

  const login = useCallback(async ({ username, password }) => {
    setSessionMessage('');

    if (AUTH_MODE === 'mock') {
      const key = username.trim().toLowerCase();
      const mockUser = MOCK_USERS[key] || MOCK_USERS.qlcudan01;
      const normalized = normalizeUser({
        ...mockUser,
        username: username.trim(),
      });
      setUser(normalized);
      return normalized;
    }

    const { data } = await loginApi({ username, password });
    const normalized = normalizeUser(data?.user || data);
    if (!normalized) {
      throw new Error(
        'Phản hồi đăng nhập từ backend không đúng định dạng mong đợi.'
      );
    }
    setUser(normalized);
    return normalized;
  }, []);

  const logout = useCallback(async () => {
    setSessionMessage('');
    if (AUTH_MODE === 'mock') {
      setUser(null);
      return;
    }

    try {
      await logoutApi();
      setUser(null);
    } catch (err) {
      if (err?.status === 401) {
        // Phiên trên backend đã hết hiệu lực trước đó.
        setUser(null);
        return;
      }
      // Giữ nguyên trạng thái đăng nhập nếu API đăng xuất thất bại để tránh
      // giao diện báo đã thoát trong khi session server vẫn còn hiệu lực.
      throw err;
    }
  }, []);

  const hasAnyPermission = useCallback(
    (requiredPermissions) => {
      if (!requiredPermissions || requiredPermissions.length === 0) {
        return true;
      }
      if (!user) return false;
      if (user.role === 'ADMIN') return true;
      return requiredPermissions.some((perm) =>
        user.permissions.includes(perm)
      );
    },
    [user]
  );

  const value = useMemo(
    () => ({
      authMode: AUTH_MODE,
      isMockAuth: AUTH_MODE === 'mock',
      user,
      isAuthenticated: Boolean(user),
      checkingSession,
      sessionMessage,
      clearSessionMessage: () => setSessionMessage(''),
      login,
      logout,
      refreshSession,
      hasAnyPermission,
    }),
    [
      user,
      checkingSession,
      sessionMessage,
      login,
      logout,
      refreshSession,
      hasAnyPermission,
    ]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth phải được sử dụng bên trong AuthProvider.');
  }
  return ctx;
}
