import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchFeePeriods, fetchFees } from '../../api/feeApi';
import { createReceivable, fetchReceivables } from '../../api/financeApi';
import { useAuth } from '../../context/AuthContext';

function formatVnd(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) {
    return '—';
  }
  return `${Number(value).toLocaleString('vi-VN')} đ`;
}

function formatPaymentStatus(status) {
  switch (status) {
    case 'UNPAID':
      return 'Chưa đóng';
    case 'PARTIALLY_PAID':
      return 'Đóng một phần';
    case 'PAID':
      return 'Đã đóng đủ';
    case 'OVERPAID':
      return 'Thu vượt (cần kiểm tra)';
    default:
      return status || '—';
  }
}

function paymentStatusBadgeClass(status) {
  if (status === 'PAID') return 'badge badge-success';
  if (status === 'PARTIALLY_PAID') return 'badge badge-warn';
  if (status === 'OVERPAID') return 'badge badge-danger';
  return 'badge badge-info';
}

function isPositiveInt(val) {
  return /^\d+$/.test(String(val).trim()) && Number(val) > 0;
}

export default function ReceivablesPanel({
  refreshSignal,
  onOpenNotice,
  onOpenMandatoryPay,
}) {
  const { hasAnyPermission } = useAuth();
  const canConfig = hasAnyPermission(['FEE_CONFIG']);
  const canRecordPay = hasAnyPermission(['PAYMENT_RECORD']);
  const canRead = hasAnyPermission([
    'FEE_CONFIG',
    'PAYMENT_RECORD',
    'REPORT_VIEW',
  ]);

  // --- Danh sách khoản phải thu (GET /api/receivables) ---
  const [filterInputs, setFilterInputs] = useState({
    householdId: '',
    feeId: '',
    periodId: '',
    paymentStatus: '',
  });
  const [filters, setFilters] = useState({
    householdId: '',
    feeId: '',
    periodId: '',
    paymentStatus: '',
    page: 0,
    size: 10,
  });
  const [pageData, setPageData] = useState({
    items: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const abortRef = useRef(null);

  // --- Form lập khoản phải thu (POST /api/receivables) ---
  const [mandatoryFees, setMandatoryFees] = useState([]);
  const [periods, setPeriods] = useState([]);
  const [form, setForm] = useState({
    householdId: '1',
    feeId: '',
    periodId: '',
    note: '',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitSuccess, setSubmitSuccess] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadReceivables = useCallback(async () => {
    if (!canRead) return;
    if (abortRef.current) abortRef.current.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setError('');
    try {
      const { data } = await fetchReceivables(filters, {
        signal: controller.signal,
      });
      if (controller.signal.aborted) return;
      setPageData({
        items: Array.isArray(data?.items) ? data.items : [],
        page: data?.page ?? filters.page,
        size: data?.size ?? filters.size,
        totalElements: data?.totalElements ?? 0,
        totalPages: data?.totalPages ?? 0,
      });
    } catch (err) {
      if (err?.aborted) return;
      setError(
        err?.message || 'Không thể tải danh sách khoản phải thu từ backend.'
      );
    } finally {
      if (!controller.signal.aborted) setLoading(false);
    }
  }, [canRead, filters]);

  useEffect(() => {
    loadReceivables();
    return () => {
      if (abortRef.current) abortRef.current.abort();
    };
  }, [loadReceivables, refreshSignal]);

  // Nạp dropdown khoản bắt buộc (nếu backend có GET /api/fees)
  useEffect(() => {
    if (!canConfig) return;
    const controller = new AbortController();
    fetchFees(
      { type: 'MANDATORY', active: 'true', page: 0, size: 50 },
      { signal: controller.signal }
    )
      .then(({ data }) => {
        const items = Array.isArray(data?.items) ? data.items : [];
        setMandatoryFees(items);
        if (items.length > 0) {
          setForm((prev) =>
            prev.feeId ? prev : { ...prev, feeId: String(items[0].id) }
          );
        }
      })
      .catch(() => {
        // Nếu nhánh backend hiện tại chưa có GET /api/fees, người dùng vẫn nhập được ID trực tiếp.
      });
    return () => controller.abort();
  }, [canConfig]);

  // Nạp dropdown kỳ thu khi chọn khoản thu
  useEffect(() => {
    if (!canConfig || !isPositiveInt(form.feeId)) {
      setPeriods([]);
      return;
    }
    const controller = new AbortController();
    fetchFeePeriods(
      form.feeId,
      { page: 0, size: 50 },
      { signal: controller.signal }
    )
      .then(({ data }) => {
        const items = Array.isArray(data?.items) ? data.items : [];
        setPeriods(items);
        if (items.length > 0) {
          setForm((prev) => ({ ...prev, periodId: String(items[0].id) }));
        }
      })
      .catch(() => {
        setPeriods([]);
      });
    return () => controller.abort();
  }, [canConfig, form.feeId]);

  async function handleCreate(event) {
    event.preventDefault();
    setSubmitError('');
    setSubmitSuccess('');

    const errors = {};
    if (!isPositiveInt(form.householdId)) {
      errors.householdId = 'ID hộ gia đình phải là số nguyên dương.';
    }
    if (!isPositiveInt(form.feeId)) {
      errors.feeId = 'Vui lòng chọn hoặc nhập ID khoản thu hợp lệ.';
    }
    if (!isPositiveInt(form.periodId)) {
      errors.periodId = 'Vui lòng chọn hoặc nhập ID kỳ thu hợp lệ.';
    }
    if (form.note.trim().length > 255) {
      errors.note = 'Ghi chú không được vượt quá 255 ký tự.';
    }

    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setSubmitError('Vui lòng kiểm tra thông tin lập khoản phải thu.');
      return;
    }

    setSubmitting(true);
    try {
      const { data } = await createReceivable(form);
      setSubmitSuccess(
        `Đã lập khoản phải thu #${data?.id} — Số tiền phải thu: ${formatVnd(data?.amountDue)}.`
      );
      setForm((prev) => ({ ...prev, note: '' }));
      setFieldErrors({});
      setFilters((prev) => ({ ...prev, page: 0 }));
      await loadReceivables();
    } catch (err) {
      setFieldErrors(err?.fieldErrors || {});
      setSubmitError(
        err?.message || 'Lập khoản phải thu không thành công. Vui lòng thử lại.'
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div>
      {canConfig ? (
        <div className="card">
          <h3>Lập khoản phải thu mới (POST /api/receivables)</h3>
          {submitSuccess && (
            <div className="alert alert-success">{submitSuccess}</div>
          )}
          {submitError && (
            <div className="alert alert-danger">{submitError}</div>
          )}

          <form onSubmit={handleCreate} noValidate>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="rec-hh-id">ID Hộ gia đình *</label>
                <input
                  id="rec-hh-id"
                  type="number"
                  min="1"
                  value={form.householdId}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, householdId: e.target.value }))
                  }
                  disabled={submitting}
                />
                {fieldErrors.householdId && (
                  <span className="field-error">{fieldErrors.householdId}</span>
                )}
              </div>

              <div className="field">
                <label htmlFor="rec-fee-id">Khoản thu bắt buộc *</label>
                {mandatoryFees.length > 0 ? (
                  <select
                    id="rec-fee-id"
                    value={form.feeId}
                    onChange={(e) =>
                      setForm((prev) => ({
                        ...prev,
                        feeId: e.target.value,
                        periodId: '',
                      }))
                    }
                    disabled={submitting}
                  >
                    <option value="">-- Chọn khoản thu --</option>
                    {mandatoryFees.map((f) => (
                      <option key={f.id} value={f.id}>
                        {f.code} — {f.name} (ID: {f.id})
                      </option>
                    ))}
                  </select>
                ) : (
                  <input
                    id="rec-fee-id"
                    type="number"
                    min="1"
                    value={form.feeId}
                    onChange={(e) =>
                      setForm((prev) => ({ ...prev, feeId: e.target.value }))
                    }
                    placeholder="Nhập ID khoản thu"
                    disabled={submitting}
                  />
                )}
                {fieldErrors.feeId && (
                  <span className="field-error">{fieldErrors.feeId}</span>
                )}
              </div>

              <div className="field">
                <label htmlFor="rec-period-id">Kỳ thu *</label>
                {periods.length > 0 ? (
                  <select
                    id="rec-period-id"
                    value={form.periodId}
                    onChange={(e) =>
                      setForm((prev) => ({ ...prev, periodId: e.target.value }))
                    }
                    disabled={submitting}
                  >
                    <option value="">-- Chọn kỳ thu --</option>
                    {periods.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.code} — {p.name} ({p.status})
                      </option>
                    ))}
                  </select>
                ) : (
                  <input
                    id="rec-period-id"
                    type="number"
                    min="1"
                    value={form.periodId}
                    onChange={(e) =>
                      setForm((prev) => ({ ...prev, periodId: e.target.value }))
                    }
                    placeholder="Nhập ID kỳ thu"
                    disabled={submitting}
                  />
                )}
                {fieldErrors.periodId && (
                  <span className="field-error">{fieldErrors.periodId}</span>
                )}
              </div>

              <div className="field">
                <label htmlFor="rec-note">Ghi chú (tối đa 255 ký tự)</label>
                <input
                  id="rec-note"
                  type="text"
                  maxLength={255}
                  value={form.note}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, note: e.target.value }))
                  }
                  disabled={submitting}
                />
                {fieldErrors.note && (
                  <span className="field-error">{fieldErrors.note}</span>
                )}
              </div>
            </div>

            <div className="btn-row">
              <button
                type="submit"
                className="btn btn-primary"
                disabled={submitting}
              >
                {submitting ? 'Đang lập khoản phải thu...' : 'Lập khoản phải thu'}
              </button>
            </div>
          </form>
        </div>
      ) : (
        <div className="alert alert-info">
          Tài khoản hiện tại không có quyền <code>FEE_CONFIG</code> nên ẩn biểu
          mẫu lập khoản phải thu.
        </div>
      )}

      <div className="card">
        <h3>Danh sách khoản phải thu (GET /api/receivables)</h3>

        <form
          className="form-grid"
          onSubmit={(e) => {
            e.preventDefault();
            setFilters({ ...filterInputs, page: 0, size: 10 });
          }}
        >
          <div className="field">
            <label htmlFor="rf-hh">ID Hộ</label>
            <input
              id="rf-hh"
              type="number"
              min="1"
              value={filterInputs.householdId}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, householdId: e.target.value }))
              }
              placeholder="Tất cả"
            />
          </div>
          <div className="field">
            <label htmlFor="rf-fee">ID Khoản thu</label>
            <input
              id="rf-fee"
              type="number"
              min="1"
              value={filterInputs.feeId}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, feeId: e.target.value }))
              }
              placeholder="Tất cả"
            />
          </div>
          <div className="field">
            <label htmlFor="rf-period">ID Kỳ thu</label>
            <input
              id="rf-period"
              type="number"
              min="1"
              value={filterInputs.periodId}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, periodId: e.target.value }))
              }
              placeholder="Tất cả"
            />
          </div>
          <div className="field">
            <label htmlFor="rf-status">Trạng thái thanh toán</label>
            <select
              id="rf-status"
              value={filterInputs.paymentStatus}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, paymentStatus: e.target.value }))
              }
            >
              <option value="">Tất cả</option>
              <option value="UNPAID">Chưa đóng</option>
              <option value="PARTIALLY_PAID">Đóng một phần</option>
              <option value="PAID">Đã đóng đủ</option>
              <option value="OVERPAID">Thu vượt</option>
            </select>
          </div>
          <div className="field" style={{ justifyContent: 'flex-end' }}>
            <div className="btn-row">
              <button type="submit" className="btn btn-primary">
                Lọc
              </button>
              <button
                type="button"
                className="btn"
                onClick={() => {
                  const empty = {
                    householdId: '',
                    feeId: '',
                    periodId: '',
                    paymentStatus: '',
                  };
                  setFilterInputs(empty);
                  setFilters({ ...empty, page: 0, size: 10 });
                }}
              >
                Đặt lại
              </button>
            </div>
          </div>
        </form>

        {error && (
          <div className="alert alert-danger">
            <div>{error}</div>
            <div className="btn-row" style={{ marginTop: 8 }}>
              <button
                type="button"
                className="btn btn-sm btn-primary"
                onClick={loadReceivables}
              >
                Thử lại
              </button>
            </div>
          </div>
        )}

        {loading ? (
          <p style={{ color: '#475569' }}>Đang tải danh sách khoản phải thu...</p>
        ) : pageData.items.length === 0 ? (
          <div className="alert alert-warn" style={{ marginBottom: 0 }}>
            Chưa có khoản phải thu nào khớp bộ lọc.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table>
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Hộ / Căn hộ</th>
                    <th>Khoản thu / Kỳ</th>
                    <th>Phải thu</th>
                    <th>Đã thu</th>
                    <th>Còn thiếu</th>
                    <th>Hạn đóng</th>
                    <th>Trạng thái</th>
                    <th>Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {pageData.items.map((item) => (
                    <tr key={item.id}>
                      <td>#{item.id}</td>
                      <td>
                        <code>{item.householdCode || `Hộ #${item.householdId}`}</code>
                        {item.apartmentCode ? ` (${item.apartmentCode})` : ''}
                      </td>
                      <td>
                        {item.feeName || `Khoản #${item.feeId}`}
                        {item.periodName ? ` — ${item.periodName}` : ''}
                      </td>
                      <td>{formatVnd(item.amountDue)}</td>
                      <td>{formatVnd(item.paidAmount)}</td>
                      <td>
                        <strong>{formatVnd(item.remainingAmount)}</strong>
                      </td>
                      <td>{item.dueDate || '—'}</td>
                      <td>
                        <span
                          className={paymentStatusBadgeClass(item.paymentStatus)}
                        >
                          {formatPaymentStatus(item.paymentStatus)}
                        </span>
                      </td>
                      <td>
                        <div className="btn-row">
                          <button
                            type="button"
                            className="btn btn-sm"
                            onClick={() => onOpenNotice(item.id)}
                          >
                            Thông báo
                          </button>
                          {canRecordPay && Number(item.remainingAmount) > 0 && (
                            <button
                              type="button"
                              className="btn btn-sm btn-primary"
                              onClick={() => onOpenMandatoryPay(item)}
                            >
                              Ghi thu
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="pagination-row">
              <span style={{ fontSize: 13, color: '#475569' }}>
                Tổng: <strong>{pageData.totalElements}</strong> khoản phải thu —
                Trang {pageData.page + 1}/{Math.max(pageData.totalPages, 1)}
              </span>
              <div className="btn-row">
                <button
                  type="button"
                  className="btn btn-sm"
                  disabled={pageData.page <= 0 || loading}
                  onClick={() =>
                    setFilters((p) => ({ ...p, page: Math.max(p.page - 1, 0) }))
                  }
                >
                  Trước
                </button>
                <button
                  type="button"
                  className="btn btn-sm"
                  disabled={pageData.page + 1 >= pageData.totalPages || loading}
                  onClick={() =>
                    setFilters((p) => ({ ...p, page: p.page + 1 }))
                  }
                >
                  Sau
                </button>
              </div>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
