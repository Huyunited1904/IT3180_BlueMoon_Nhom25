import { useCallback, useEffect, useRef, useState } from 'react';
import { cancelTransaction, fetchTransactions } from '../../api/financeApi';
import { useAuth } from '../../context/AuthContext';

function formatVnd(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) {
    return '—';
  }
  return `${Number(value).toLocaleString('vi-VN')} đ`;
}

export default function TransactionsPanel({
  refreshSignal,
  onFinanceMutated,
  onOpenReceipt,
}) {
  const { hasAnyPermission } = useAuth();
  const canRead = hasAnyPermission([
    'PAYMENT_RECORD',
    'PAYMENT_CANCEL',
    'REPORT_VIEW',
  ]);
  const canCancel = hasAnyPermission(['PAYMENT_CANCEL']);

  const [filterInputs, setFilterInputs] = useState({
    householdId: '',
    feeType: '',
    status: '',
    fromDate: '',
    toDate: '',
  });
  const [filters, setFilters] = useState({
    householdId: '',
    feeType: '',
    status: '',
    fromDate: '',
    toDate: '',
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

  // Panel hủy giao dịch (US-14: POST /api/transactions/{id}/cancellations)
  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelReason, setCancelReason] = useState('');
  const [cancelFieldErrors, setCancelFieldErrors] = useState({});
  const [cancelError, setCancelError] = useState('');
  const [cancelSuccess, setCancelSuccess] = useState('');
  const [cancelling, setCancelling] = useState(false);

  const loadTransactions = useCallback(async () => {
    if (!canRead) return;
    if (abortRef.current) abortRef.current.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setError('');
    try {
      const { data } = await fetchTransactions(filters, {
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
        err?.message || 'Không thể tải danh sách giao dịch từ backend.'
      );
    } finally {
      if (!controller.signal.aborted) setLoading(false);
    }
  }, [canRead, filters]);

  useEffect(() => {
    loadTransactions();
    return () => {
      if (abortRef.current) abortRef.current.abort();
    };
  }, [loadTransactions, refreshSignal]);

  async function handleConfirmCancel(event) {
    event.preventDefault();
    if (!cancelTarget) return;

    setCancelError('');
    setCancelSuccess('');
    const trimmed = cancelReason.trim();
    if (!trimmed) {
      setCancelFieldErrors({
        reason: 'Vui lòng nhập lý do hủy giao dịch trước khi xác nhận.',
      });
      return;
    }
    if (trimmed.length > 500) {
      setCancelFieldErrors({
        reason: 'Lý do hủy không được vượt quá 500 ký tự.',
      });
      return;
    }

    setCancelling(true);
    try {
      await cancelTransaction(cancelTarget.id, { reason: trimmed });
      setCancelSuccess(
        `Đã hủy giao dịch ${cancelTarget.transactionCode} (#${cancelTarget.id}) và cập nhật lại số dư.`
      );
      setCancelTarget(null);
      setCancelReason('');
      setCancelFieldErrors({});
      await loadTransactions();
      if (onFinanceMutated) onFinanceMutated();
    } catch (err) {
      setCancelFieldErrors(err?.fieldErrors || {});
      setCancelError(err?.message || 'Hủy giao dịch không thành công.');
    } finally {
      setCancelling(false);
    }
  }

  return (
    <div>
      {cancelSuccess && (
        <div className="alert alert-success">{cancelSuccess}</div>
      )}

      {cancelTarget && canCancel && (
        <div className="card">
          <div className="toolbar-row" style={{ marginBottom: 10 }}>
            <h3 style={{ margin: 0 }}>
              Xác nhận hủy giao dịch{' '}
              <code>{cancelTarget.transactionCode}</code> (#{cancelTarget.id})
            </h3>
            <button
              type="button"
              className="btn btn-sm"
              onClick={() => {
                setCancelTarget(null);
                setCancelReason('');
                setCancelError('');
                setCancelFieldErrors({});
              }}
              disabled={cancelling}
            >
              Đóng
            </button>
          </div>

          <p style={{ fontSize: 13, color: '#475569', marginTop: 0 }}>
            Số tiền: <strong>{formatVnd(cancelTarget.amount)}</strong> — Giao
            dịch bị hủy vẫn được giữ nguyên trong lịch sử và tự động hoàn lại số
            còn thiếu (nếu là phí bắt buộc).
          </p>

          {cancelError && <div className="alert alert-danger">{cancelError}</div>}

          <form onSubmit={handleConfirmCancel} noValidate>
            <div className="field">
              <label htmlFor="cancel-reason">
                Lý do hủy giao dịch * (tối đa 500 ký tự)
              </label>
              <input
                id="cancel-reason"
                type="text"
                maxLength={500}
                value={cancelReason}
                onChange={(e) => setCancelReason(e.target.value)}
                placeholder="Ví dụ: Ghi nhận nhầm số tiền hoặc nhầm hộ"
                disabled={cancelling}
              />
              {cancelFieldErrors.reason && (
                <span className="field-error">{cancelFieldErrors.reason}</span>
              )}
            </div>

            <div className="btn-row">
              <button
                type="submit"
                className="btn btn-primary"
                disabled={cancelling}
              >
                {cancelling ? 'Đang hủy giao dịch...' : 'Xác nhận hủy giao dịch'}
              </button>
            </div>
          </form>
        </div>
      )}

      <div className="card">
        <h3>Danh sách giao dịch thu tiền (GET /api/transactions)</h3>

        <form
          className="form-grid"
          onSubmit={(e) => {
            e.preventDefault();
            setFilters({ ...filterInputs, page: 0, size: 10 });
          }}
        >
          <div className="field">
            <label htmlFor="tx-hh">ID Hộ</label>
            <input
              id="tx-hh"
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
            <label htmlFor="tx-type">Loại khoản thu</label>
            <select
              id="tx-type"
              value={filterInputs.feeType}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, feeType: e.target.value }))
              }
            >
              <option value="">Tất cả</option>
              <option value="MANDATORY">Bắt buộc</option>
              <option value="VOLUNTARY">Tự nguyện</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="tx-status">Trạng thái</label>
            <select
              id="tx-status"
              value={filterInputs.status}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, status: e.target.value }))
              }
            >
              <option value="">Tất cả</option>
              <option value="VALID">Còn hiệu lực</option>
              <option value="CANCELLED">Đã hủy</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="tx-from">Từ ngày</label>
            <input
              id="tx-from"
              type="date"
              value={filterInputs.fromDate}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, fromDate: e.target.value }))
              }
            />
          </div>
          <div className="field">
            <label htmlFor="tx-to">Đến ngày</label>
            <input
              id="tx-to"
              type="date"
              value={filterInputs.toDate}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, toDate: e.target.value }))
              }
            />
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
                    feeType: '',
                    status: '',
                    fromDate: '',
                    toDate: '',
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
                onClick={loadTransactions}
              >
                Thử lại
              </button>
            </div>
          </div>
        )}

        {loading ? (
          <p style={{ color: '#475569' }}>Đang tải danh sách giao dịch...</p>
        ) : pageData.items.length === 0 ? (
          <div className="alert alert-warn" style={{ marginBottom: 0 }}>
            Không có giao dịch nào khớp bộ lọc.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table>
                <thead>
                  <tr>
                    <th>Mã GD</th>
                    <th>Hộ</th>
                    <th>Khoản / Kỳ</th>
                    <th>Số tiền</th>
                    <th>Thời điểm thu</th>
                    <th>Trạng thái</th>
                    <th>Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {pageData.items.map((tx) => (
                    <tr key={tx.id}>
                      <td>
                        <code>{tx.transactionCode}</code>
                      </td>
                      <td>
                        <code>{tx.householdCode || `Hộ #${tx.householdId}`}</code>
                      </td>
                      <td>
                        {tx.feeName || `Khoản #${tx.feeId}`}
                        {tx.periodName ? ` — ${tx.periodName}` : ''}
                      </td>
                      <td>
                        <strong>{formatVnd(tx.amount)}</strong>
                      </td>
                      <td>{tx.collectedAt || '—'}</td>
                      <td>
                        <span
                          className={`badge ${
                            tx.status === 'CANCELLED'
                              ? 'badge-danger'
                              : 'badge-success'
                          }`}
                        >
                          {tx.status === 'CANCELLED' ? 'Đã hủy' : 'Còn hiệu lực'}
                        </span>
                      </td>
                      <td>
                        <div className="btn-row">
                          <button
                            type="button"
                            className="btn btn-sm"
                            onClick={() => onOpenReceipt(tx.id)}
                          >
                            Biên nhận
                          </button>
                          {canCancel && tx.status !== 'CANCELLED' && (
                            <button
                              type="button"
                              className="btn btn-sm"
                              onClick={() => {
                                setCancelTarget(tx);
                                setCancelReason('');
                                setCancelError('');
                                setCancelFieldErrors({});
                              }}
                            >
                              Hủy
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
                Tổng: <strong>{pageData.totalElements}</strong> giao dịch —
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
