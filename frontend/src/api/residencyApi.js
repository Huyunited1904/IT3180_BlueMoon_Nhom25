import { apiRequest } from './httpClient';

/**
 * Các lời gọi API Biến động cư trú (US-06, US-07, US-15) khớp với:
 * - docs/residency/residence-movements-handover.md (nhánh feature/residence-history)
 * - docs/residency/temporary-residences-handover.md
 * - docs/residency/residence-history-handover.md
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

// --- US-06: Chuyển đến / Chuyển đi ---
export function recordMoveIn(
  residentId,
  { householdId, effectiveDate, relationshipToHead, note },
  { signal } = {}
) {
  return apiRequest(`/api/residents/${residentId}/move-ins`, {
    method: 'POST',
    body: {
      householdId: Number(householdId),
      effectiveDate,
      relationshipToHead,
      note: note?.trim() ? note.trim() : null,
    },
    signal,
  });
}

export function recordMoveOut(
  residentId,
  { householdId, effectiveDate, note },
  { signal } = {}
) {
  return apiRequest(`/api/residents/${residentId}/move-outs`, {
    method: 'POST',
    body: {
      householdId: Number(householdId),
      effectiveDate,
      note: note?.trim() ? note.trim() : null,
    },
    signal,
  });
}

// --- US-07: Tạm trú / Tạm vắng ---
export function fetchTemporaryResidences(
  {
    residentId = '',
    householdId = '',
    recordType = '',
    fromDate = '',
    toDate = '',
    page = 0,
    size = 10,
  } = {},
  { signal } = {}
) {
  const qs = buildQuery({
    residentId,
    householdId,
    recordType,
    fromDate,
    toDate,
    page,
    size,
  });
  return apiRequest(`/api/temporary-residences${qs}`, {
    method: 'GET',
    signal,
  });
}

export function fetchTemporaryResidenceDetail(registrationId, { signal } = {}) {
  return apiRequest(`/api/temporary-residences/${registrationId}`, {
    method: 'GET',
    signal,
  });
}

export function createTemporaryResidence(
  {
    residentId,
    householdId,
    recordType,
    startDate,
    endDate,
    locationAddress,
    reason,
  },
  { signal } = {}
) {
  return apiRequest('/api/temporary-residences', {
    method: 'POST',
    body: {
      residentId: Number(residentId),
      householdId: Number(householdId),
      recordType,
      startDate,
      endDate: endDate || null,
      locationAddress: locationAddress?.trim() ? locationAddress.trim() : null,
      reason: reason?.trim() ? reason.trim() : null,
    },
    signal,
  });
}

export function updateTemporaryResidence(
  registrationId,
  { endDate, locationAddress, reason, version },
  { signal } = {}
) {
  return apiRequest(`/api/temporary-residences/${registrationId}`, {
    method: 'PUT',
    body: {
      endDate: endDate || null,
      locationAddress: locationAddress?.trim() ? locationAddress.trim() : null,
      reason: reason?.trim() ? reason.trim() : null,
      version: Number(version),
    },
    signal,
  });
}

// --- US-15: Lịch sử biến động cư trú ---
export function fetchResidentHistory(
  residentId,
  { eventType = '', fromDate = '', toDate = '', page = 0, size = 10 } = {},
  { signal } = {}
) {
  const qs = buildQuery({ eventType, fromDate, toDate, page, size });
  return apiRequest(`/api/residents/${residentId}/residence-history${qs}`, {
    method: 'GET',
    signal,
  });
}

export function fetchHouseholdHistory(
  householdId,
  { eventType = '', fromDate = '', toDate = '', page = 0, size = 10 } = {},
  { signal } = {}
) {
  const qs = buildQuery({ eventType, fromDate, toDate, page, size });
  return apiRequest(`/api/households/${householdId}/residence-history${qs}`, {
    method: 'GET',
    signal,
  });
}
