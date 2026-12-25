/**
 * Module gọi HTTP API dùng chung cho frontend BlueMoon.
 * - Tuân thủ docs/design/architecture.md và docs/design/api.md.
 * - Gửi kèm credentials ('include') cho session cookie HttpOnly.
 * - Hỗ trợ lấy và gửi CSRF token qua GET /api/auth/csrf + header X-XSRF-TOKEN
 *   (khớp SecurityConfig.java trên nhánh feature/auth-and-audit).
 * - Hỗ trợ timeout, hủy request (AbortController), Idempotency-Key và xử lý 401 tập trung.
 * - Không lưu mật khẩu hoặc session token vào localStorage.
 */

export const API_BASE_URL = (
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'
).replace(/\/+$/, '');

export const DEFAULT_TIMEOUT_MS = 10000;

const MUTATING_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

let cachedCsrf = null;
let csrfInFlight = null;
const unauthorizedListeners = new Set();

export class ApiError extends Error {
  constructor({
    status,
    code,
    message,
    fieldErrors = {},
    raw = null,
    aborted = false,
    timedOut = false,
  }) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
    this.raw = raw;
    this.aborted = aborted;
    this.timedOut = timedOut;
  }
}

export function onUnauthorized(listener) {
  unauthorizedListeners.add(listener);
  return () => unauthorizedListeners.delete(listener);
}

function notifyUnauthorized(error) {
  unauthorizedListeners.forEach((listener) => {
    try {
      listener(error);
    } catch {
      // Bỏ qua lỗi từ listener để không che lỗi gốc.
    }
  });
}

function readCookie(name) {
  if (typeof document === 'undefined' || !document.cookie) return null;
  const escaped = name.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const match = document.cookie.match(new RegExp(`(?:^|; )${escaped}=([^;]*)`));
  return match ? decodeURIComponent(match[1]) : null;
}

export function clearCsrfToken() {
  cachedCsrf = null;
}

export async function fetchCsrfToken({ signal, force = false } = {}) {
  if (!force && cachedCsrf?.token) {
    return cachedCsrf;
  }
  if (!force && csrfInFlight) {
    return csrfInFlight;
  }

  const run = async () => {
    const { data } = await apiRequest('/api/auth/csrf', {
      method: 'GET',
      signal,
      skipCsrf: true,
      skipAuthEvent: true,
    });

    if (!data || typeof data !== 'object' || !data.token) {
      throw new ApiError({
        status: 0,
        code: 'CSRF_UNAVAILABLE',
        message:
          'Không nhận được mã bảo vệ CSRF hợp lệ từ backend. Vui lòng kiểm tra endpoint GET /api/auth/csrf.',
        raw: data,
      });
    }

    cachedCsrf = {
      headerName: data.headerName || 'X-XSRF-TOKEN',
      token: data.token,
    };
    return cachedCsrf;
  };

  csrfInFlight = run().finally(() => {
    csrfInFlight = null;
  });

  return csrfInFlight;
}

async function resolveCsrf({ signal }) {
  if (cachedCsrf?.token) {
    return cachedCsrf;
  }
  const cookieToken = readCookie('XSRF-TOKEN');
  if (cookieToken) {
    cachedCsrf = { headerName: 'X-XSRF-TOKEN', token: cookieToken };
    return cachedCsrf;
  }
  return fetchCsrfToken({ signal });
}

function createRequestSignal(externalSignal, timeoutMs) {
  const controller = new AbortController();
  let timedOut = false;

  const onExternalAbort = () => {
    controller.abort(externalSignal?.reason);
  };

  if (externalSignal) {
    if (externalSignal.aborted) {
      controller.abort(externalSignal.reason);
    } else {
      externalSignal.addEventListener('abort', onExternalAbort, { once: true });
    }
  }

  const timerId =
    timeoutMs > 0
      ? setTimeout(() => {
          timedOut = true;
          controller.abort(new Error('REQUEST_TIMEOUT'));
        }, timeoutMs)
      : null;

  return {
    signal: controller.signal,
    wasTimedOut: () => timedOut,
    cleanup: () => {
      if (timerId !== null) clearTimeout(timerId);
      if (externalSignal) {
        externalSignal.removeEventListener('abort', onExternalAbort);
      }
    },
  };
}

export async function apiRequest(path, options = {}) {
  const {
    method = 'GET',
    body,
    headers: customHeaders = {},
    signal: externalSignal,
    timeoutMs = DEFAULT_TIMEOUT_MS,
    skipCsrf = false,
    skipAuthEvent = false,
    idempotencyKey,
    _csrfRetried = false,
    ...restFetchOptions
  } = options;

  const upperMethod = method.toUpperCase();
  const url = `${API_BASE_URL}${path.startsWith('/') ? path : `/${path}`}`;

  const headers = {
    Accept: 'application/json',
    ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
    ...(idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : {}),
    ...customHeaders,
  };

  if (MUTATING_METHODS.has(upperMethod) && !skipCsrf) {
    const csrf = await resolveCsrf({ signal: externalSignal });
    headers[csrf.headerName] = csrf.token;
  }

  const { signal, wasTimedOut, cleanup } = createRequestSignal(
    externalSignal,
    timeoutMs
  );

  let response;
  let data;
  let durationMs;
  const startedAt = performance.now();
  try {
    response = await fetch(url, {
      ...restFetchOptions,
      method: upperMethod,
      body:
        body !== undefined && typeof body !== 'string'
          ? JSON.stringify(body)
          : body,
      headers,
      credentials: 'include',
      signal,
    });

    const contentType = response.headers.get('content-type') || '';
    if (contentType.includes('application/json')) {
      const rawText = await response.text();
      if (rawText) {
        try {
          data = JSON.parse(rawText);
        } catch {
          data = null;
        }
      } else {
        data = null;
      }
    } else {
      data = await response.text();
    }
    durationMs = Math.round(performance.now() - startedAt);
  } catch (err) {
    if (wasTimedOut()) {
      throw new ApiError({
        status: 0,
        code: 'REQUEST_TIMEOUT',
        message:
          'Yêu cầu quá thời gian chờ phản hồi từ máy chủ. Vui lòng kiểm tra kết nối và thử lại.',
        raw: err,
        timedOut: true,
      });
    }
    if (externalSignal?.aborted || err?.name === 'AbortError') {
      throw new ApiError({
        status: 0,
        code: 'REQUEST_ABORTED',
        message: 'Yêu cầu đã bị hủy.',
        raw: err,
        aborted: true,
      });
    }
    throw new ApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      message:
        'Không thể kết nối tới máy chủ backend. Vui lòng kiểm tra backend Spring Boot đã khởi chạy và cấu hình CORS/URL hợp lệ.',
      raw: err,
    });
  } finally {
    cleanup();
  }

  if (!response.ok) {
    const code = data?.code || `HTTP_${response.status}`;

    // Nếu CSRF token cũ/hết hạn, tự động lấy token mới và thử lại đúng 1 lần.
    if (
      response.status === 403 &&
      code === 'CSRF_INVALID' &&
      MUTATING_METHODS.has(upperMethod) &&
      !skipCsrf &&
      !_csrfRetried
    ) {
      clearCsrfToken();
      await fetchCsrfToken({ signal: externalSignal, force: true });
      return apiRequest(path, {
        ...options,
        _csrfRetried: true,
      });
    }

    const apiError = new ApiError({
      status: response.status,
      code,
      message:
        data?.message ||
        (response.status === 401
          ? 'Phiên đăng nhập không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại.'
          : response.status === 403
            ? 'Bạn không có quyền thực hiện thao tác này.'
            : 'Yêu cầu xử lý không thành công. Vui lòng thử lại.'),
      fieldErrors:
        data?.fieldErrors && typeof data.fieldErrors === 'object'
          ? data.fieldErrors
          : {},
      raw: data,
    });

    if (response.status === 401 && !skipAuthEvent) {
      clearCsrfToken();
      notifyUnauthorized(apiError);
    }

    throw apiError;
  }

  return { data, status: response.status, durationMs, url };
}
