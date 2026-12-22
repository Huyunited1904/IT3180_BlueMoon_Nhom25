import { useCallback, useEffect, useRef, useState } from 'react';
import {
  fetchVoluntaryContributions,
  generateUuid,
  recordMandatoryPayment,
  recordVoluntaryContribution,
} from '../../api/financeApi';
import { useAuth } from '../../context/AuthContext';
import {
  FeePeriodSelect,
  FeeSelect,
  HouseholdSelect,
} from '../EntitySelectors';

function formatVnd(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) {
    return '—';
  }
  return `${Number(value).toLocaleString('vi-VN')} đ`;
}

function isPositiveInt(val) {
  return /^\d+$/.test(String(val).trim()) && Number(val) > 0;
}

function isPositiveIntegerVnd(val) {
  const s = String(val).trim();
  return /^\d{1,13}$/.test(s) && Number(s) > 0;
}

function isUncertainOutcomeError(err) {
  if (!err) return true;
  if (err.status === 0 || err.timedOut || err.aborted) return true;
  if (typeof err.status === 'number' && err.status >= 500) return true;
  return false;
}

export default function PaymentsPanel({
  preselectedReceivable,
  refreshSignal,
  onFinanceMutated,
  onOpenReceipt,
}) {
  const { hasAnyPermission } = useAuth();
  const canRecord = hasAnyPermission(['PAYMENT_RECORD']);
  const canReadVoluntary = hasAnyPermission(['PAYMENT_RECORD', 'REPORT_VIEW']);

  const [paySubTab, setPaySubTab] = useState('mandatory');

  // ==================== THU BẮT BUỘC (US-10: POST /api/transactions) ====================
  const [mandForm, setMandForm] = useState({
    receivableId: '',
    amount: '',
    paymentMethod: 'CASH',
    referenceCode: '',
    note: '',
  });
  const [mandRequestId, setMandRequestId] = useState(() => generateUuid());
  const [mandUncertain, setMandUncertain] = useState(false);
  const [mandVerifiedToReset, setMandVerifiedToReset] = useState(false);
  const [mandFieldErrors, setMandFieldErrors] = useState({});
  const [mandError, setMandError] = useState('');
  const [mandSuccess, setMandSuccess] = useState(null);
  const [mandSubmitting, setMandSubmitting] = useState(false);

  useEffect(() => {
    if (preselectedReceivable && !mandUncertain) {
      setPaySubTab('mandatory');
      setMandForm((prev) => ({
        ...prev,
        receivableId: String(preselectedReceivable.id),
        amount: preselectedReceivable.remainingAmount
          ? String(Math.floor(Number(preselectedReceivable.remainingAmount)))
          : prev.amount,
      }));
      setMandRequestId(generateUuid());
      setMandError('');
      setMandSuccess(null);
      setMandFieldErrors({});
    }
  }, [preselectedReceivable, mandUncertain]);

  async function handleMandatorySubmit(event) {
    event.preventDefault();
    setMandError('');
    setMandSuccess(null);

    const errors = {};
    if (!isPositiveInt(mandForm.receivableId)) {
      errors.receivableId =
        'Vui lòng chọn khoản phải thu từ tab Khoản phải thu hoặc nhập ID hợp lệ.';
    }
    if (!isPositiveIntegerVnd(mandForm.amount)) {
      errors.amount =
        'Số tiền thu bắt buộc phải là số nguyên đồng (> 0, tối đa 13 chữ số, không có phần thập phân).';
    }
    if (mandForm.referenceCode.trim().length > 80) {
      errors.referenceCode = 'Mã tham chiếu không được vượt quá 80 ký tự.';
    }
    if (mandForm.note.trim().length > 255) {
      errors.note = 'Ghi chú không được vượt quá 255 ký tự.';
    }

    setMandFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setMandError('Vui lòng kiểm tra thông tin ghi thu.');
      return;
    }

    setMandSubmitting(true);
    try {
      const { data } = await recordMandatoryPayment({
        ...mandForm,
        requestId: mandRequestId,
      });
      setMandSuccess(data);
      setMandUncertain(false);
      setMandVerifiedToReset(false);
      setMandRequestId(generateUuid());
      setMandForm((prev) => ({
        ...prev,
        amount: '',
        referenceCode: '',
        note: '',
      }));
      setMandFieldErrors({});
      if (onFinanceMutated) onFinanceMutated();
    } catch (err) {
      setMandFieldErrors(err?.fieldErrors || {});
      if (isUncertainOutcomeError(err)) {
        // Timeout / mất kết nối / 5xx: giữ nguyên khóa và dữ liệu, cấm tạo khóa mới ngay!
        setMandUncertain(true);
        setMandVerifiedToReset(false);
        setMandError(
          `${err?.message || 'Mất kết nối hoặc quá thời gian chờ.'} Giao dịch trước chưa rõ kết quả — hệ thống đang khóa dữ liệu và giữ nguyên requestId để bạn thử gửi lại an toàn mà không thu trùng.`
        );
      } else {
        setMandError(
          err?.message || 'Ghi nhận thu tiền không thành công. Vui lòng kiểm tra lại.'
        );
      }
    } finally {
      setMandSubmitting(false);
    }
  }

  function handleResetMandatoryAfterVerify() {
    if (!mandVerifiedToReset) return;
    setMandUncertain(false);
    setMandVerifiedToReset(false);
    setMandRequestId(generateUuid());
    setMandError('');
    setMandFieldErrors({});
  }

  // ==================== ĐÓNG GÓP TỰ NGUYỆN (US-11: POST/GET /api/voluntary-contributions) ====================
  const [volForm, setVolForm] = useState({
    householdId: '',
    feeId: '',
    periodId: '',
    amount: '',
    paymentMethod: 'CASH',
    referenceCode: '',
    note: '',
  });
  const [volIdempotencyKey, setVolIdempotencyKey] = useState(() =>
    generateUuid()
  );
  const [volUncertain, setVolUncertain] = useState(false);
  const [volVerifiedToReset, setVolVerifiedToReset] = useState(false);
  const [volFieldErrors, setVolFieldErrors] = useState({});
  const [volError, setVolError] = useState('');
  const [volSuccess, setVolSuccess] = useState(null);
  const [volSubmitting, setVolSubmitting] = useState(false);

  // Danh sách đóng góp tự nguyện (GET /api/voluntary-contributions)
  const [volFilters, setVolFilters] = useState({
    householdId: '',
    status: '',
    page: 0,
    size: 10,
  });
  const [volPageData, setVolPageData] = useState({
    items: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
  });
  const [volLoading, setVolLoading] = useState(false);
  const [volListError, setVolListError] = useState('');
  const volAbortRef = useRef(null);

  const loadVoluntaryList = useCallback(async () => {
    if (!canReadVoluntary) return;
    if (volAbortRef.current) volAbortRef.current.abort();
    const controller = new AbortController();
    volAbortRef.current = controller;

    setVolLoading(true);
    setVolListError('');
    try {
      const { data } = await fetchVoluntaryContributions(volFilters, {
        signal: controller.signal,
      });
      if (controller.signal.aborted) return;
      setVolPageData({
        items: Array.isArray(data?.items) ? data.items : [],
        page: data?.page ?? volFilters.page,
        size: data?.size ?? volFilters.size,
        totalElements: data?.totalElements ?? 0,
        totalPages: data?.totalPages ?? 0,
      });
    } catch (err) {
      if (err?.aborted) return;
      setVolListError(
        err?.message || 'Không thể tải danh sách đóng góp tự nguyện.'
      );
    } finally {
      if (!controller.signal.aborted) setVolLoading(false);
    }
  }, [canReadVoluntary, volFilters]);

  useEffect(() => {
    loadVoluntaryList();
    return () => {
      if (volAbortRef.current) volAbortRef.current.abort();
    };
  }, [loadVoluntaryList, refreshSignal]);

  async function handleVoluntarySubmit(event) {
    event.preventDefault();
    setVolError('');
    setVolSuccess(null);

    const errors = {};
    if (!isPositiveInt(volForm.householdId)) {
      errors.householdId = 'Vui lòng chọn hộ gia đình.';
    }
    if (!isPositiveInt(volForm.feeId)) {
      errors.feeId = 'Vui lòng chọn khoản thu tự nguyện.';
    }
    if (!isPositiveInt(volForm.periodId)) {
      errors.periodId = 'Vui lòng chọn đợt vận động đang mở.';
    }
    if (!isPositiveIntegerVnd(volForm.amount)) {
      errors.amount =
        'Số tiền đóng góp phải là số nguyên đồng (> 0, tối đa 13 chữ số, không có phần thập phân).';
    }
    if (volForm.referenceCode.trim().length > 80) {
      errors.referenceCode = 'Mã tham chiếu không được vượt quá 80 ký tự.';
    }
    if (volForm.note.trim().length > 255) {
      errors.note = 'Ghi chú không được vượt quá 255 ký tự.';
    }

    setVolFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setVolError('Vui lòng kiểm tra thông tin đóng góp tự nguyện.');
      return;
    }

    setVolSubmitting(true);
    try {
      const { data } = await recordVoluntaryContribution(volForm, {
        idempotencyKey: volIdempotencyKey,
      });
      setVolSuccess(data);
      setVolUncertain(false);
      setVolVerifiedToReset(false);
      setVolIdempotencyKey(generateUuid());
      setVolForm((prev) => ({
        ...prev,
        amount: '',
        referenceCode: '',
        note: '',
      }));
      setVolFieldErrors({});
      await loadVoluntaryList();
      if (onFinanceMutated) onFinanceMutated();
    } catch (err) {
      setVolFieldErrors(err?.fieldErrors || {});
      if (isUncertainOutcomeError(err)) {
        setVolUncertain(true);
        setVolVerifiedToReset(false);
        setVolError(
          `${err?.message || 'Mất kết nối hoặc quá thời gian chờ.'} Giao dịch trước chưa rõ kết quả — hệ thống đang khóa dữ liệu và giữ nguyên Idempotency-Key để bạn thử lại an toàn mà không thu trùng.`
        );
      } else {
        setVolError(
          err?.message ||
            'Ghi nhận đóng góp không thành công. Vui lòng kiểm tra lại.'
        );
      }
    } finally {
      setVolSubmitting(false);
    }
  }

  function handleResetVoluntaryAfterVerify() {
    if (!volVerifiedToReset) return;
    setVolUncertain(false);
    setVolVerifiedToReset(false);
    setVolIdempotencyKey(generateUuid());
    setVolError('');
    setVolFieldErrors({});
  }

  return (
    <div>
      <div className="card">
        <div className="btn-row">
          <button
            type="button"
            className={`btn ${paySubTab === 'mandatory' ? 'btn-primary' : ''}`}
            onClick={() => setPaySubTab('mandatory')}
          >
            Thu phí bắt buộc (US-10)
          </button>
          <button
            type="button"
            className={`btn ${paySubTab === 'voluntary' ? 'btn-primary' : ''}`}
            onClick={() => setPaySubTab('voluntary')}
          >
            Đóng góp tự nguyện (US-11)
          </button>
        </div>
      </div>

      {paySubTab === 'mandatory' && (
        <div className="card">
          <h3>Ghi nhận thu phí bắt buộc (POST /api/transactions)</h3>
          {!canRecord ? (
            <div className="alert alert-info" style={{ marginBottom: 0 }}>
              Tài khoản hiện tại không có quyền ghi nhận thu tiền (
              <code>PAYMENT_RECORD</code>).
            </div>
          ) : (
            <>
              <p style={{ fontSize: 13, color: '#475569', marginTop: 0 }}>
                Chỉ nhận <strong>số nguyên đồng VND</strong>. Khóa{' '}
                <code>requestId</code> hiện tại: <code>{mandRequestId}</code>.
              </p>

              {mandSuccess && (
                <div className="alert alert-success">
                  <div>
                    Đã ghi nhận giao dịch{' '}
                    <strong>{mandSuccess.transactionCode}</strong> (ID #
                    {mandSuccess.id}) — Số tiền:{' '}
                    <strong>{formatVnd(mandSuccess.amount)}</strong>.
                  </div>
                  <div className="btn-row" style={{ marginTop: 8 }}>
                    <button
                      type="button"
                      className="btn btn-sm btn-primary"
                      onClick={() => onOpenReceipt(mandSuccess.id)}
                    >
                      Mở biên nhận giao dịch #{mandSuccess.id}
                    </button>
                  </div>
                </div>
              )}

              {mandError && (
                <div className="alert alert-danger">{mandError}</div>
              )}

              {mandUncertain && (
                <div className="alert alert-warn">
                  <div style={{ marginBottom: 8 }}>
                    <strong>Chế độ chống gửi trùng đang bật:</strong> Bấm{' '}
                    <strong>Thử gửi lại cùng khóa</strong> để xác minh kết quả
                    lần gửi trước, hoặc kiểm tra tab{' '}
                    <strong>Giao dịch &amp; Hủy</strong> trước khi bắt đầu giao
                    dịch mới.
                  </div>
                  <label
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: 8,
                      fontSize: 13,
                      marginBottom: 8,
                    }}
                  >
                    <input
                      type="checkbox"
                      checked={mandVerifiedToReset}
                      onChange={(e) => setMandVerifiedToReset(e.target.checked)}
                    />
                    Tôi đã kiểm tra danh sách giao dịch và xác nhận kết quả lần
                    gửi trước.
                  </label>
                  <button
                    type="button"
                    className="btn btn-sm"
                    disabled={!mandVerifiedToReset || mandSubmitting}
                    onClick={handleResetMandatoryAfterVerify}
                  >
                    Mở khóa &amp; bắt đầu lần thu mới
                  </button>
                </div>
              )}

              <form onSubmit={handleMandatorySubmit} noValidate>
                <div className="form-grid">
                  <div className="field">
                    <label htmlFor="mp-rec-id">
                      ID Khoản phải thu * (nên chọn từ nút Ghi thu ở tab Khoản
                      phải thu)
                    </label>
                    <input
                      id="mp-rec-id"
                      type="number"
                      min="1"
                      value={mandForm.receivableId}
                      onChange={(e) =>
                        setMandForm((p) => ({
                          ...p,
                          receivableId: e.target.value,
                        }))
                      }
                      disabled={mandSubmitting || mandUncertain}
                    />
                    {mandFieldErrors.receivableId && (
                      <span className="field-error">
                        {mandFieldErrors.receivableId}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="mp-amount">
                      Số tiền thu (số nguyên đồng VND) *
                    </label>
                    <input
                      id="mp-amount"
                      type="number"
                      min="1"
                      step="1"
                      value={mandForm.amount}
                      onChange={(e) =>
                        setMandForm((p) => ({ ...p, amount: e.target.value }))
                      }
                      placeholder="Ví dụ: 300000"
                      disabled={mandSubmitting || mandUncertain}
                    />
                    {mandFieldErrors.amount && (
                      <span className="field-error">
                        {mandFieldErrors.amount}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="mp-method">Hình thức thu *</label>
                    <select
                      id="mp-method"
                      value={mandForm.paymentMethod}
                      onChange={(e) =>
                        setMandForm((p) => ({
                          ...p,
                          paymentMethod: e.target.value,
                        }))
                      }
                      disabled={mandSubmitting || mandUncertain}
                    >
                      <option value="CASH">Tiền mặt (CASH)</option>
                      <option value="BANK_TRANSFER">
                        Chuyển khoản (BANK_TRANSFER)
                      </option>
                      <option value="OTHER">Khác (OTHER)</option>
                    </select>
                  </div>

                  <div className="field">
                    <label htmlFor="mp-ref">Mã tham chiếu (tùy chọn)</label>
                    <input
                      id="mp-ref"
                      type="text"
                      maxLength={80}
                      value={mandForm.referenceCode}
                      onChange={(e) =>
                        setMandForm((p) => ({
                          ...p,
                          referenceCode: e.target.value,
                        }))
                      }
                      placeholder="Để trống nếu không có"
                      disabled={mandSubmitting || mandUncertain}
                    />
                    {mandFieldErrors.referenceCode && (
                      <span className="field-error">
                        {mandFieldErrors.referenceCode}
                      </span>
                    )}
                  </div>
                </div>

                <div className="field">
                  <label htmlFor="mp-note">Ghi chú (tối đa 255 ký tự)</label>
                  <input
                    id="mp-note"
                    type="text"
                    maxLength={255}
                    value={mandForm.note}
                    onChange={(e) =>
                      setMandForm((p) => ({ ...p, note: e.target.value }))
                    }
                    disabled={mandSubmitting || mandUncertain}
                  />
                  {mandFieldErrors.note && (
                    <span className="field-error">{mandFieldErrors.note}</span>
                  )}
                </div>

                <div className="btn-row">
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={mandSubmitting}
                  >
                    {mandSubmitting
                      ? 'Đang ghi thu...'
                      : mandUncertain
                        ? 'Thử gửi lại cùng khóa'
                        : 'Ghi nhận thu tiền'}
                  </button>
                </div>
              </form>
            </>
          )}
        </div>
      )}

      {paySubTab === 'voluntary' && (
        <div>
          <div className="card">
            <h3>
              Ghi nhận đóng góp tự nguyện (POST /api/voluntary-contributions)
            </h3>
            {!canRecord ? (
              <div className="alert alert-info" style={{ marginBottom: 0 }}>
                Tài khoản hiện tại không có quyền ghi nhận đóng góp (
                <code>PAYMENT_RECORD</code>).
              </div>
            ) : (
              <>
                <p style={{ fontSize: 13, color: '#475569', marginTop: 0 }}>
                  Chỉ nhận <strong>số nguyên đồng VND</strong>; gửi khóa qua
                  header <code>Idempotency-Key: {volIdempotencyKey}</code>{' '}
                  (không gửi <code>requestId</code> trong body).
                </p>

                {volSuccess && (
                  <div className="alert alert-success">
                    <div>
                      Đã ghi nhận đóng góp{' '}
                      <strong>{volSuccess.transactionCode}</strong> (ID #
                      {volSuccess.id}) — Số tiền:{' '}
                      <strong>{formatVnd(volSuccess.amount)}</strong>.
                    </div>
                    <div className="btn-row" style={{ marginTop: 8 }}>
                      <button
                        type="button"
                        className="btn btn-sm btn-primary"
                        onClick={() => onOpenReceipt(volSuccess.id)}
                      >
                        Mở biên nhận #{volSuccess.id}
                      </button>
                    </div>
                  </div>
                )}

                {volError && (
                  <div className="alert alert-danger">{volError}</div>
                )}

                {volUncertain && (
                  <div className="alert alert-warn">
                    <div style={{ marginBottom: 8 }}>
                      <strong>Chế độ chống gửi trùng đang bật:</strong> Bấm{' '}
                      <strong>Thử gửi lại cùng khóa</strong> hoặc tải lại danh
                      sách đóng góp bên dưới để xác minh kết quả trước khi mở
                      khóa tạo lần đóng góp mới.
                    </div>
                    <div className="btn-row" style={{ marginBottom: 8 }}>
                      <button
                        type="button"
                        className="btn btn-sm"
                        onClick={loadVoluntaryList}
                      >
                        Tải lại danh sách đóng góp để kiểm tra
                      </button>
                    </div>
                    <label
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        gap: 8,
                        fontSize: 13,
                        marginBottom: 8,
                      }}
                    >
                      <input
                        type="checkbox"
                        checked={volVerifiedToReset}
                        onChange={(e) =>
                          setVolVerifiedToReset(e.target.checked)
                        }
                      />
                      Tôi đã kiểm tra danh sách đóng góp và xác nhận kết quả lần
                      gửi trước.
                    </label>
                    <button
                      type="button"
                      className="btn btn-sm"
                      disabled={!volVerifiedToReset || volSubmitting}
                      onClick={handleResetVoluntaryAfterVerify}
                    >
                      Mở khóa &amp; bắt đầu lần đóng góp mới
                    </button>
                  </div>
                )}

                <form onSubmit={handleVoluntarySubmit} noValidate>
                  <div className="form-grid">
                    <HouseholdSelect
                      id="vc-hh-sel"
                      label="Hộ gia đình"
                      status="DANG_HOAT_DONG"
                      required
                      value={volForm.householdId}
                      onChange={(val) =>
                        setVolForm((p) => ({ ...p, householdId: val }))
                      }
                      disabled={volSubmitting || volUncertain}
                      error={volFieldErrors.householdId}
                    />

                    <FeeSelect
                      id="vc-fee-sel"
                      label="Khoản thu tự nguyện"
                      type="VOLUNTARY"
                      active="true"
                      required
                      value={volForm.feeId}
                      onChange={(val) =>
                        // Đổi khoản thu thì xóa đợt đã chọn ngay
                        setVolForm((p) => ({ ...p, feeId: val, periodId: '' }))
                      }
                      disabled={volSubmitting || volUncertain}
                      error={volFieldErrors.feeId}
                    />

                    <FeePeriodSelect
                      id="vc-period-sel"
                      label="Đợt vận động (OPEN)"
                      feeId={volForm.feeId}
                      status="OPEN"
                      required
                      value={volForm.periodId}
                      onChange={(val) =>
                        setVolForm((p) => ({ ...p, periodId: val }))
                      }
                      disabled={volSubmitting || volUncertain}
                      error={volFieldErrors.periodId}
                    />

                    <div className="field">
                      <label htmlFor="vc-amount">
                        Số tiền đóng góp (số nguyên đồng VND) *
                      </label>
                      <input
                        id="vc-amount"
                        type="number"
                        min="1"
                        step="1"
                        value={volForm.amount}
                        onChange={(e) =>
                          setVolForm((p) => ({ ...p, amount: e.target.value }))
                        }
                        placeholder="Ví dụ: 100000"
                        disabled={volSubmitting || volUncertain}
                      />
                      {volFieldErrors.amount && (
                        <span className="field-error">
                          {volFieldErrors.amount}
                        </span>
                      )}
                    </div>

                    <div className="field">
                      <label htmlFor="vc-method">Hình thức thu *</label>
                      <select
                        id="vc-method"
                        value={volForm.paymentMethod}
                        onChange={(e) =>
                          setVolForm((p) => ({
                            ...p,
                            paymentMethod: e.target.value,
                          }))
                        }
                        disabled={volSubmitting || volUncertain}
                      >
                        <option value="CASH">Tiền mặt (CASH)</option>
                        <option value="BANK_TRANSFER">
                          Chuyển khoản (BANK_TRANSFER)
                        </option>
                        <option value="OTHER">Khác (OTHER)</option>
                      </select>
                    </div>

                    <div className="field">
                      <label htmlFor="vc-ref">Mã tham chiếu (tùy chọn)</label>
                      <input
                        id="vc-ref"
                        type="text"
                        maxLength={80}
                        value={volForm.referenceCode}
                        onChange={(e) =>
                          setVolForm((p) => ({
                            ...p,
                            referenceCode: e.target.value,
                          }))
                        }
                        disabled={volSubmitting || volUncertain}
                      />
                      {volFieldErrors.referenceCode && (
                        <span className="field-error">
                          {volFieldErrors.referenceCode}
                        </span>
                      )}
                    </div>
                  </div>

                  <div className="field">
                    <label htmlFor="vc-note">Ghi chú (tối đa 255 ký tự)</label>
                    <input
                      id="vc-note"
                      type="text"
                      maxLength={255}
                      value={volForm.note}
                      onChange={(e) =>
                        setVolForm((p) => ({ ...p, note: e.target.value }))
                      }
                      disabled={volSubmitting || volUncertain}
                    />
                    {volFieldErrors.note && (
                      <span className="field-error">{volFieldErrors.note}</span>
                    )}
                  </div>

                  <div className="btn-row">
                    <button
                      type="submit"
                      className="btn btn-primary"
                      disabled={volSubmitting}
                    >
                      {volSubmitting
                        ? 'Đang ghi nhận đóng góp...'
                        : volUncertain
                          ? 'Thử gửi lại cùng khóa'
                          : 'Ghi nhận đóng góp tự nguyện'}
                    </button>
                  </div>
                </form>
              </>
            )}
          </div>

          <div className="card">
            <h3>
              Danh sách đóng góp tự nguyện (GET /api/voluntary-contributions)
            </h3>

            {volListError && (
              <div className="alert alert-danger">
                <div>{volListError}</div>
                <div className="btn-row" style={{ marginTop: 8 }}>
                  <button
                    type="button"
                    className="btn btn-sm btn-primary"
                    onClick={loadVoluntaryList}
                  >
                    Thử lại
                  </button>
                </div>
              </div>
            )}

            {volLoading ? (
              <p style={{ color: '#475569' }}>
                Đang tải danh sách đóng góp tự nguyện...
              </p>
            ) : volPageData.items.length === 0 ? (
              <div className="alert alert-warn" style={{ marginBottom: 0 }}>
                Chưa có giao dịch đóng góp tự nguyện nào.
              </div>
            ) : (
              <>
                <div className="table-responsive">
                  <table>
                    <thead>
                      <tr>
                        <th>Mã GD</th>
                        <th>Hộ / Căn hộ</th>
                        <th>Khoản / Đợt</th>
                        <th>Số tiền</th>
                        <th>Người thu</th>
                        <th>Trạng thái</th>
                        <th>Thao tác</th>
                      </tr>
                    </thead>
                    <tbody>
                      {volPageData.items.map((item) => (
                        <tr key={item.id}>
                          <td>
                            <code>{item.transactionCode}</code>
                          </td>
                          <td>
                            <code>
                              {item.householdCode || `Hộ #${item.householdId}`}
                            </code>
                            {item.apartmentCode
                              ? ` (${item.apartmentCode})`
                              : ''}
                          </td>
                          <td>
                            {item.feeName || `Khoản #${item.feeId}`}
                            {item.periodName ? ` — ${item.periodName}` : ''}
                          </td>
                          <td>
                            <strong>{formatVnd(item.amount)}</strong>
                          </td>
                          <td>
                            {item.collectedBy?.fullName ||
                              item.collectedBy?.username ||
                              '—'}
                          </td>
                          <td>
                            <span
                              className={`badge ${
                                item.status === 'CANCELLED'
                                  ? 'badge-danger'
                                  : 'badge-success'
                              }`}
                            >
                              {item.status === 'CANCELLED'
                                ? 'Đã hủy'
                                : 'Còn hiệu lực'}
                            </span>
                          </td>
                          <td>
                            <button
                              type="button"
                              className="btn btn-sm"
                              onClick={() => onOpenReceipt(item.id)}
                            >
                              Biên nhận
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div className="pagination-row">
                  <span style={{ fontSize: 13, color: '#475569' }}>
                    Tổng: <strong>{volPageData.totalElements}</strong> lần đóng
                    góp — Trang {volPageData.page + 1}/
                    {Math.max(volPageData.totalPages, 1)}
                  </span>
                  <div className="btn-row">
                    <button
                      type="button"
                      className="btn btn-sm"
                      disabled={volPageData.page <= 0 || volLoading}
                      onClick={() =>
                        setVolFilters((p) => ({
                          ...p,
                          page: Math.max(p.page - 1, 0),
                        }))
                      }
                    >
                      Trước
                    </button>
                    <button
                      type="button"
                      className="btn btn-sm"
                      disabled={
                        volPageData.page + 1 >= volPageData.totalPages ||
                        volLoading
                      }
                      onClick={() =>
                        setVolFilters((p) => ({ ...p, page: p.page + 1 }))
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
      )}
    </div>
  );
}
