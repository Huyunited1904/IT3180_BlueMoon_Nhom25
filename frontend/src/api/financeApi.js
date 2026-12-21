import { apiRequest } from './httpClient';

/**
 * Các lời gọi API nghiệp vụ Tài chính (US-09..14) khớp với:
 * - docs/design/api-receivables.md (POST /api/receivables)
 * - docs/design/api-payments.md (POST /api/transactions — requestId UUID trong body)
 * - docs/design/api-voluntary-contributions.md (POST/GET /api/voluntary-contributions — header Idempotency-Key)
 * - docs/design/api-payment-cancellations.md (POST /api/transactions/{id}/cancellations)
 * - docs/design/financial-queries.md (GET /api/receivables, GET /api/transactions)
 * - docs/design/api-documents.md (GET /api/receivables/{id}/notice, GET /api/transactions/{id}/receipt)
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

export function generateUuid() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (ch) => {
    const r = (Math.random() * 16) | 0;
    const v = ch === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

// --- US-09: Khoản phải thu ---
export function fetchReceivables(
  { householdId = '', feeId = '', periodId = '', paymentStatus = '', page = 0, size = 10 } = {},
  { signal } = {}
) {
  const qs = buildQuery({ householdId, feeId, periodId, paymentStatus, page, size });
  return apiRequest(`/api/receivables${qs}`, { method: 'GET', signal });
}

export function createReceivable(
  { householdId, feeId, periodId, note },
  { signal } = {}
) {
  return apiRequest('/api/receivables', {
    method: 'POST',
    body: {
      householdId: Number(householdId),
      feeId: Number(feeId),
      periodId: Number(periodId),
      note: note?.trim() ? note.trim() : null,
    },
    signal,
  });
}

// --- US-10: Ghi nhận thu tiền bắt buộc (requestId UUID trong body) ---
export function recordMandatoryPayment(
  { receivableId, amount, paymentMethod, referenceCode, note, requestId },
  { signal } = {}
) {
  return apiRequest('/api/transactions', {
    method: 'POST',
    body: {
      receivableId: Number(receivableId),
      amount: Number(amount),
      paymentMethod,
      referenceCode: referenceCode?.trim() ? referenceCode.trim() : null,
      note: note?.trim() ? note.trim() : null,
      requestId,
    },
    signal,
  });
}

// --- US-11: Đóng góp tự nguyện (Idempotency-Key ở header, không gửi requestId trong body) ---
export function recordVoluntaryContribution(
  { householdId, feeId, periodId, amount, paymentMethod, referenceCode, note },
  { idempotencyKey, signal } = {}
) {
  return apiRequest('/api/voluntary-contributions', {
    method: 'POST',
    idempotencyKey,
    body: {
      householdId: Number(householdId),
      feeId: Number(feeId),
      periodId: Number(periodId),
      amount: Number(amount),
      paymentMethod,
      referenceCode: referenceCode?.trim() ? referenceCode.trim() : null,
      note: note?.trim() ? note.trim() : null,
    },
    signal,
  });
}

export function fetchVoluntaryContributions(
  { householdId = '', feeId = '', periodId = '', status = '', fromDate = '', toDate = '', page = 0, size = 10 } = {},
  { signal } = {}
) {
  const qs = buildQuery({ householdId, feeId, periodId, status, fromDate, toDate, page, size });
  return apiRequest(`/api/voluntary-contributions${qs}`, { method: 'GET', signal });
}

export function fetchVoluntaryContributionDetail(contributionId, { signal } = {}) {
  return apiRequest(`/api/voluntary-contributions/${contributionId}`, {
    method: 'GET',
    signal,
  });
}

// --- Danh sách giao dịch & US-14: Hủy giao dịch ---
export function fetchTransactions(
  { householdId = '', feeId = '', periodId = '', feeType = '', status = '', fromDate = '', toDate = '', page = 0, size = 10 } = {},
  { signal } = {}
) {
  const qs = buildQuery({ householdId, feeId, periodId, feeType, status, fromDate, toDate, page, size });
  return apiRequest(`/api/transactions${qs}`, { method: 'GET', signal });
}

export function cancelTransaction(transactionId, { reason }, { signal } = {}) {
  return apiRequest(`/api/transactions/${transactionId}/cancellations`, {
    method: 'POST',
    body: { reason: reason.trim() },
    signal,
  });
}

// --- US-12 & US-13: Chứng từ thật (GET JSON, không tạo giao dịch mới) ---
export function fetchPaymentNotice(receivableId, { signal } = {}) {
  return apiRequest(`/api/receivables/${receivableId}/notice`, {
    method: 'GET',
    signal,
  });
}

export function fetchPaymentReceipt(transactionId, { signal } = {}) {
  return apiRequest(`/api/transactions/${transactionId}/receipt`, {
    method: 'GET',
    signal,
  });
}

// --- US-16: Thống kê tài chính ---
export function fetchFinancialStatistics(
  { householdId = '', feeId = '', periodId = '' } = {},
  { signal } = {}
) {
  const qs = buildQuery({ householdId, feeId, periodId });
  return apiRequest(`/api/financial-statistics${qs}`, {
    method: 'GET',
    signal,
  });
}
