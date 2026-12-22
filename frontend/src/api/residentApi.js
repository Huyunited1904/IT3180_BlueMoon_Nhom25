import { apiRequest } from './httpClient';

/**
 * Các lời gọi API Quản lý Cư dân (US-05, US-15) khớp với:
 * - docs/design/api-residents.md
 * - docs/design/api-search.md
 * - Nhánh feature/households-and-residents (ResidentController)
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

export function fetchResidents(
  { keyword = '', householdId = '', page = 0, size = 20 } = {},
  { signal } = {}
) {
  const qs = buildQuery({
    keyword: keyword.trim(),
    householdId,
    page,
    size,
  });
  return apiRequest(`/api/residents${qs}`, { method: 'GET', signal });
}

export function fetchResidentDetail(residentId, { signal } = {}) {
  return apiRequest(`/api/residents/${residentId}`, {
    method: 'GET',
    signal,
  });
}

export function createResident(
  { residentCode, fullName, householdId, relationshipToHead, moveInDate },
  { signal } = {}
) {
  const hasHousehold =
    householdId !== '' && householdId !== null && householdId !== undefined;
  return apiRequest('/api/residents', {
    method: 'POST',
    body: {
      residentCode: residentCode.trim(),
      fullName: fullName.trim(),
      householdId: hasHousehold ? Number(householdId) : null,
      relationshipToHead: hasHousehold ? relationshipToHead : null,
      ...(hasHousehold && moveInDate ? { moveInDate } : {}),
    },
    signal,
  });
}

export function updateResident(
  residentId,
  { fullName, relationshipToHead },
  { signal } = {}
) {
  const body = { fullName: fullName.trim() };
  if (relationshipToHead !== undefined) {
    body.relationshipToHead = relationshipToHead || null;
  }
  return apiRequest(`/api/residents/${residentId}`, {
    method: 'PUT',
    body,
    signal,
  });
}
