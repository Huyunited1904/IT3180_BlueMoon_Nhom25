import { apiRequest } from './httpClient';

/**
 * Các lời gọi API Quản lý Hộ gia đình (US-04, US-15) khớp với:
 * - docs/design/api-households.md
 * - docs/design/api-search.md
 * - Nhánh feature/households-and-residents (HouseholdController)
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

export function fetchHouseholds(
  { keyword = '', apartmentCode = '', status = '', page = 0, size = 20 } = {},
  { signal } = {}
) {
  const qs = buildQuery({
    keyword: keyword.trim(),
    apartmentCode: apartmentCode.trim(),
    status,
    page,
    size,
  });
  return apiRequest(`/api/households${qs}`, { method: 'GET', signal });
}

export function fetchHouseholdDetail(householdId, { signal } = {}) {
  return apiRequest(`/api/households/${householdId}`, {
    method: 'GET',
    signal,
  });
}

export function createHousehold(
  { householdCode, apartmentCode, contactPhone, area },
  { signal } = {}
) {
  return apiRequest('/api/households', {
    method: 'POST',
    body: {
      householdCode: householdCode.trim(),
      apartmentCode: apartmentCode.trim(),
      contactPhone: contactPhone.trim(),
      area: Number(area),
    },
    signal,
  });
}

export function updateHousehold(
  householdId,
  { apartmentCode, contactPhone, area },
  { signal } = {}
) {
  return apiRequest(`/api/households/${householdId}`, {
    method: 'PUT',
    body: {
      apartmentCode: apartmentCode.trim(),
      contactPhone: contactPhone.trim(),
      area: Number(area),
    },
    signal,
  });
}
