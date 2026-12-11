import { apiRequest } from './httpClient';

/**
 * Gọi API kiểm tra trạng thái backend Spring Boot và kết nối MySQL.
 * Endpoint được cung cấp bởi HealthController (GET /api/health).
 */
export function fetchBackendHealth({ signal } = {}) {
  return apiRequest('/api/health', {
    method: 'GET',
    signal,
    skipAuthEvent: true,
  });
}
