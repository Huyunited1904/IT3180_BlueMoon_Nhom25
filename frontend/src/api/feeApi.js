import { apiRequest } from './httpClient';

/**
 * Các lời gọi API quản lý Khoản thu và Kỳ thu (US-08) khớp với:
 * - docs/design/api-fees.md (POST /api/fees)
 * - docs/design/api-fee-periods.md (POST /api/fees/{feeId}/periods)
 * - docs/design/financial-queries.md (GET /api/fees, GET /api/fees/{feeId}/periods)
 * - Nhánh backend feature/fee-queries (gồm cả feature/receivables)
 */

function buildQuery(params) {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, String(value));
    }
  });
  const qs = search.toString();
  return qs ? `?${qs}` : '';
}

export function fetchFees(
  { keyword = '', type = '', active = '', page = 0, size = 20 } = {},
  { signal } = {}
) {
  const qs = buildQuery({
    keyword: keyword.trim(),
    type,
    active,
    page,
    size,
  });
  return apiRequest(`/api/fees${qs}`, {
    method: 'GET',
    signal,
  });
}

export function createFee(
  { code, name, type, calculationMethod, description },
  { signal } = {}
) {
  return apiRequest('/api/fees', {
    method: 'POST',
    body: {
      code,
      name,
      type,
      calculationMethod,
      description: description || null,
    },
    signal,
  });
}

export function fetchFeePeriods(
  feeId,
  { keyword = '', status = '', page = 0, size = 20 } = {},
  { signal } = {}
) {
  const qs = buildQuery({
    keyword: keyword.trim(),
    status,
    page,
    size,
  });
  return apiRequest(`/api/fees/${feeId}/periods${qs}`, {
    method: 'GET',
    signal,
  });
}

export function createFeePeriod(
  feeId,
  { code, name, startDate, endDate, dueDate, unitPrice, unit, status },
  { signal } = {}
) {
  return apiRequest(`/api/fees/${feeId}/periods`, {
    method: 'POST',
    body: {
      code,
      name,
      startDate,
      endDate,
      dueDate,
      unitPrice,
      unit,
      status,
    },
    signal,
  });
}
