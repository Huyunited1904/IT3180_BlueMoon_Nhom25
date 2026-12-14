import { useCallback, useEffect, useRef, useState } from 'react';
import {
  createFee,
  createFeePeriod,
  fetchFeePeriods,
  fetchFees,
} from '../api/feeApi';
import { useAuth } from '../context/AuthContext';

/**
 * Dữ liệu mẫu cho Tab Chứng từ (US-12, US-13) — chờ backend triển khai API chứng từ.
 * Phần Khoản thu (US-08) và Kỳ thu (US-08) đã nối API thật:
 * - GET /api/fees, POST /api/fees
 * - GET /api/fees/{feeId}/periods, POST /api/fees/{feeId}/periods
 */
const MOCK_NOTICE = {
  isSampleData: true,
  documentType: 'PAYMENT_NOTICE',
  generatedAt: '09/12/2026 15:30',
  issuer: {
    name: 'Ban Quản trị Chung cư BlueMoon',
  },
  receivableId: 1,
  household: {
    id: 1,
    householdCode: 'HD001',
    apartmentCode: 'A-101',
    headOfHouseholdName: 'Nguyễn Văn An',
  },
  fee: {
    id: 1,
    name: 'Phí quản lý chung cư',
    type: 'MANDATORY',
  },
  period: {
    id: 1,
    code: '2026-11',
    name: 'Tháng 11/2026',
  },
  calculation: {
    method: 'AREA_BASED',
    areaApplied: 70,
    unitPriceApplied: 10000,
    unit: 'VND/m2',
  },
  amountDue: 700000,
  paidAmount: 300000,
  remainingAmount: 400000,
  dueDate: '15/11/2026',
  paymentStatus: 'PARTIALLY_PAID',
  isOverdue: false,
  preparedBy: 'Cán bộ Thu phí (thuphi01)',
};

const MOCK_RECEIPT = {
  isSampleData: true,
  documentType: 'PAYMENT_RECEIPT',
  generatedAt: '09/12/2026 15:30',
  issuer: {
    name: 'Ban Quản trị Chung cư BlueMoon',
  },
  transactionId: 1,
  transactionCode: 'GD-202611-0001',
  transactionStatus: 'VALID',
  household: {
    id: 1,
    householdCode: 'HD001',
    apartmentCode: 'A-101',
    headOfHouseholdName: 'Nguyễn Văn An',
  },
  fee: {
    id: 1,
    name: 'Phí quản lý chung cư',
    type: 'MANDATORY',
  },
  period: {
    id: 1,
    code: '2026-11',
    name: 'Tháng 11/2026',
  },
  amount: 300000,
  amountInWords: 'Ba trăm nghìn đồng chẵn.',
  paymentMethod: 'CASH',
  collectedAt: '05/11/2026 09:00',
  collectedBy: {
    id: 3,
    username: 'thuphi01',
    fullName: 'Nguyễn Văn Bình',
  },
  receivableSummary: {
    receivableId: 1,
    amountDue: 700000,
    paidAmount: 300000,
    remainingAmount: 400000,
    balanceAsOf: '09/12/2026 15:30',
  },
  cancellation: null,
};

const areaFormatter = new Intl.NumberFormat('vi-VN', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
});

const priceFormatter = new Intl.NumberFormat('vi-VN', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
});

function formatVnd(value) {
  return `${Number(value).toLocaleString('vi-VN')} đ`;
}

function formatPaymentMethod(method) {
  if (method === 'CASH') return 'Tiền mặt';
  if (method === 'BANK_TRANSFER') return 'Chuyển khoản';
  return 'Khác';
}

function formatFeeType(type) {
  if (type === 'MANDATORY') return 'Bắt buộc';
  if (type === 'VOLUNTARY') return 'Tự nguyện';
  return type || '—';
}

function formatCalculationMethod(method) {
  if (method === 'AREA_BASED') return 'Theo diện tích';
  if (method === 'FIXED_PER_HOUSEHOLD') return 'Cố định theo hộ';
  if (method === 'ACTUAL_AMOUNT') return 'Theo số tiền thực tế';
  return method || '—';
}

function formatPeriodStatus(status) {
  if (status === 'DRAFT') return 'Chuẩn bị';
  if (status === 'OPEN') return 'Đang thu';
  if (status === 'CLOSED') return 'Đã kết thúc';
  return status || '—';
}

function getPeriodStatusBadgeClass(status) {
  if (status === 'OPEN') return 'badge badge-success';
  if (status === 'DRAFT') return 'badge badge-warn';
  return 'badge badge-info';
}

function defaultUnitForMethod(calculationMethod) {
  if (calculationMethod === 'AREA_BASED') return 'VND/m2';
  if (calculationMethod === 'FIXED_PER_HOUSEHOLD') return 'VND/ho';
  return '';
}

export default function FeesPage() {
  const { hasAnyPermission, isMockAuth } = useAuth();
  const canConfigFee = hasAnyPermission(['FEE_CONFIG']);
  const canReadFee = hasAnyPermission([
    'FEE_CONFIG',
    'PAYMENT_RECORD',
    'REPORT_VIEW',
  ]);

  const [activeTab, setActiveTab] = useState('fees');

  // --- State: Danh sách khoản thu (GET /api/fees) ---
  const [feeKeywordInput, setFeeKeywordInput] = useState('');
  const [feeFilters, setFeeFilters] = useState({
    keyword: '',
    type: '',
    active: '',
    page: 0,
    size: 10,
  });
  const [feesPageData, setFeesPageData] = useState({
    items: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
  });
  const [feesLoading, setFeesLoading] = useState(false);
  const [feesError, setFeesError] = useState('');
  const feesAbortRef = useRef(null);

  // --- State: Form tạo khoản thu (POST /api/fees) ---
  const [feeForm, setFeeForm] = useState({
    code: '',
    name: '',
    type: 'MANDATORY',
    calculationMethod: 'AREA_BASED',
    description: '',
  });
  const [feeFieldErrors, setFeeFieldErrors] = useState({});
  const [feeSubmitError, setFeeSubmitError] = useState('');
  const [feeSubmitSuccess, setFeeSubmitSuccess] = useState('');
  const [feeSubmitting, setFeeSubmitting] = useState(false);

  // --- State: Dropdown chọn khoản thu cho tab Kỳ thu (có phân trang, không hard-code ID) ---
  const [selectorFees, setSelectorFees] = useState([]);
  const [selectorMeta, setSelectorMeta] = useState({
    page: 0,
    totalPages: 0,
    totalElements: 0,
  });
  const [selectorLoading, setSelectorLoading] = useState(false);
  const [selectorError, setSelectorError] = useState('');
  const [selectedFeeId, setSelectedFeeId] = useState('');
  const selectorAbortRef = useRef(null);

  // --- State: Danh sách kỳ thu (GET /api/fees/{feeId}/periods) ---
  const [periodKeywordInput, setPeriodKeywordInput] = useState('');
  const [periodFilters, setPeriodFilters] = useState({
    keyword: '',
    status: '',
    page: 0,
    size: 10,
  });
  const [periodsPageData, setPeriodsPageData] = useState({
    items: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
  });
  const [periodsLoading, setPeriodsLoading] = useState(false);
  const [periodsError, setPeriodsError] = useState('');
  const periodsAbortRef = useRef(null);

  // --- State: Form tạo kỳ thu (POST /api/fees/{feeId}/periods) ---
  const [periodForm, setPeriodForm] = useState({
    code: '',
    name: '',
    startDate: '',
    endDate: '',
    dueDate: '',
    unitPrice: '',
    unit: 'VND/m2',
    status: 'OPEN',
  });
  const [periodFieldErrors, setPeriodFieldErrors] = useState({});
  const [periodSubmitError, setPeriodSubmitError] = useState('');
  const [periodSubmitSuccess, setPeriodSubmitSuccess] = useState('');
  const [periodSubmitting, setPeriodSubmitting] = useState(false);

  // --- State: Tab Chứng từ mẫu ---
  const [activeDoc, setActiveDoc] = useState('notice');

  const selectedFee =
    selectorFees.find((f) => String(f.id) === String(selectedFeeId)) || null;

  // --- Load danh sách khoản thu ---
  const loadFees = useCallback(async () => {
    if (!canReadFee) return;
    if (feesAbortRef.current) feesAbortRef.current.abort();
    const controller = new AbortController();
    feesAbortRef.current = controller;

    setFeesLoading(true);
    setFeesError('');
    try {
      const { data } = await fetchFees(feeFilters, {
        signal: controller.signal,
      });
      if (controller.signal.aborted) return;
      setFeesPageData({
        items: Array.isArray(data?.items) ? data.items : [],
        page: data?.page ?? feeFilters.page,
        size: data?.size ?? feeFilters.size,
        totalElements: data?.totalElements ?? 0,
        totalPages: data?.totalPages ?? 0,
      });
    } catch (err) {
      if (err?.aborted) return;
      setFeesError(
        err?.message || 'Không thể tải danh sách khoản thu từ backend.'
      );
    } finally {
      if (!controller.signal.aborted) {
        setFeesLoading(false);
      }
    }
  }, [canReadFee, feeFilters]);

  useEffect(() => {
    loadFees();
    return () => {
      if (feesAbortRef.current) feesAbortRef.current.abort();
    };
  }, [loadFees]);

  // --- Load danh sách khoản thu cho dropdown chọn khoản thu ở tab Kỳ thu ---
  const loadSelectorFees = useCallback(
    async ({ page = 0, append = false } = {}) => {
      if (!canReadFee) return;
      if (selectorAbortRef.current) selectorAbortRef.current.abort();
      const controller = new AbortController();
      selectorAbortRef.current = controller;

      setSelectorLoading(true);
      setSelectorError('');
      try {
        const { data } = await fetchFees(
          { page, size: 20 },
          { signal: controller.signal }
        );
        if (controller.signal.aborted) return;
        const incoming = Array.isArray(data?.items) ? data.items : [];
        setSelectorFees((prev) => {
          if (!append) return incoming;
          const seen = new Set(prev.map((item) => item.id));
          const merged = [...prev];
          incoming.forEach((item) => {
            if (!seen.has(item.id)) merged.push(item);
          });
          return merged;
        });
        setSelectorMeta({
          page: data?.page ?? page,
          totalPages: data?.totalPages ?? 0,
          totalElements: data?.totalElements ?? incoming.length,
        });
        setSelectedFeeId((currentId) => {
          if (currentId) return currentId;
          return incoming.length > 0 ? String(incoming[0].id) : '';
        });
      } catch (err) {
        if (err?.aborted) return;
        setSelectorError(
          err?.message || 'Không thể tải danh sách khoản thu để chọn kỳ.'
        );
      } finally {
        if (!controller.signal.aborted) {
          setSelectorLoading(false);
        }
      }
    },
    [canReadFee]
  );

  useEffect(() => {
    loadSelectorFees({ page: 0, append: false });
    return () => {
      if (selectorAbortRef.current) selectorAbortRef.current.abort();
    };
  }, [loadSelectorFees]);

  // Khi đổi khoản thu đang chọn, đồng bộ gợi ý đơn vị & xóa giá trị không hợp lệ cho khoản tự nguyện.
  useEffect(() => {
    if (!selectedFee) return;
    setPeriodFieldErrors({});
    setPeriodSubmitError('');
    setPeriodSubmitSuccess('');
    if (selectedFee.type === 'VOLUNTARY') {
      setPeriodForm((prev) => ({
        ...prev,
        unitPrice: '',
        unit: '',
      }));
    } else {
      setPeriodForm((prev) => ({
        ...prev,
        unit: prev.unit || defaultUnitForMethod(selectedFee.calculationMethod),
      }));
    }
  }, [selectedFee]);

  // --- Load danh sách kỳ thu của khoản thu đang chọn ---
  const loadPeriods = useCallback(async () => {
    if (!canReadFee || !selectedFeeId) {
      setPeriodsPageData({
        items: [],
        page: 0,
        size: 10,
        totalElements: 0,
        totalPages: 0,
      });
      return;
    }
    if (periodsAbortRef.current) periodsAbortRef.current.abort();
    const controller = new AbortController();
    periodsAbortRef.current = controller;

    setPeriodsLoading(true);
    setPeriodsError('');
    try {
      const { data } = await fetchFeePeriods(selectedFeeId, periodFilters, {
        signal: controller.signal,
      });
      if (controller.signal.aborted) return;
      setPeriodsPageData({
        items: Array.isArray(data?.items) ? data.items : [],
        page: data?.page ?? periodFilters.page,
        size: data?.size ?? periodFilters.size,
        totalElements: data?.totalElements ?? 0,
        totalPages: data?.totalPages ?? 0,
      });
    } catch (err) {
      if (err?.aborted) return;
      setPeriodsError(
        err?.message || 'Không thể tải danh sách kỳ thu từ backend.'
      );
    } finally {
      if (!controller.signal.aborted) {
        setPeriodsLoading(false);
      }
    }
  }, [canReadFee, selectedFeeId, periodFilters]);

  useEffect(() => {
    loadPeriods();
    return () => {
      if (periodsAbortRef.current) periodsAbortRef.current.abort();
    };
  }, [loadPeriods]);

  // --- Xử lý đổi loại khoản thu trên Form Tạo khoản thu ---
  function handleFeeTypeChange(nextType) {
    setFeeForm((prev) => ({
      ...prev,
      type: nextType,
      calculationMethod:
        nextType === 'VOLUNTARY'
          ? 'ACTUAL_AMOUNT'
          : prev.calculationMethod === 'ACTUAL_AMOUNT'
            ? 'AREA_BASED'
            : prev.calculationMethod,
    }));
    setFeeFieldErrors((prev) => ({
      ...prev,
      type: undefined,
      calculationMethod: undefined,
    }));
  }

  // --- Submit Form Tạo khoản thu (POST /api/fees) ---
  async function handleCreateFee(event) {
    event.preventDefault();
    setFeeSubmitError('');
    setFeeSubmitSuccess('');

    const trimmedCode = feeForm.code.trim();
    const trimmedName = feeForm.name.trim();
    const trimmedDesc = feeForm.description.trim();
    const errors = {};

    if (!trimmedCode) {
      errors.code = 'Mã khoản thu không được để trống.';
    } else if (trimmedCode.length > 30) {
      errors.code = 'Mã khoản thu không được vượt quá 30 ký tự.';
    }

    if (!trimmedName) {
      errors.name = 'Tên khoản thu không được để trống.';
    } else if (trimmedName.length > 120) {
      errors.name = 'Tên khoản thu không được vượt quá 120 ký tự.';
    }

    if (trimmedDesc.length > 255) {
      errors.description = 'Mô tả không được vượt quá 255 ký tự.';
    }

    if (
      feeForm.type === 'MANDATORY' &&
      !['AREA_BASED', 'FIXED_PER_HOUSEHOLD'].includes(feeForm.calculationMethod)
    ) {
      errors.calculationMethod =
        'Khoản bắt buộc phải tính theo diện tích hoặc cố định theo hộ.';
    }
    if (
      feeForm.type === 'VOLUNTARY' &&
      feeForm.calculationMethod !== 'ACTUAL_AMOUNT'
    ) {
      errors.calculationMethod =
        'Khoản tự nguyện phải sử dụng cách tính theo số tiền thực tế.';
    }

    setFeeFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setFeeSubmitError('Vui lòng kiểm tra thông tin khoản thu.');
      return;
    }

    setFeeSubmitting(true);
    try {
      const { data } = await createFee({
        code: trimmedCode,
        name: trimmedName,
        type: feeForm.type,
        calculationMethod: feeForm.calculationMethod,
        description: trimmedDesc || null,
      });

      setFeeSubmitSuccess(
        `Đã tạo khoản thu "${data?.name || trimmedName}" (${data?.code || trimmedCode}) thành công.`
      );
      setFeeForm({
        code: '',
        name: '',
        type: 'MANDATORY',
        calculationMethod: 'AREA_BASED',
        description: '',
      });
      setFeeFieldErrors({});

      // Làm mới danh sách khoản thu và dropdown chọn khoản thu.
      setFeeFilters((prev) => ({ ...prev, page: 0 }));
      await Promise.all([
        loadFees(),
        loadSelectorFees({ page: 0, append: false }),
      ]);
      if (data?.id) {
        setSelectedFeeId(String(data.id));
      }
    } catch (err) {
      setFeeFieldErrors(err?.fieldErrors || {});
      setFeeSubmitError(
        err?.message || 'Tạo khoản thu không thành công. Vui lòng thử lại.'
      );
    } finally {
      setFeeSubmitting(false);
    }
  }

  // --- Submit Form Tạo kỳ thu (POST /api/fees/{feeId}/periods) ---
  async function handleCreatePeriod(event) {
    event.preventDefault();
    setPeriodSubmitError('');
    setPeriodSubmitSuccess('');

    if (!selectedFee) {
      setPeriodSubmitError('Vui lòng chọn khoản thu trước khi tạo kỳ thu.');
      return;
    }
    if (!selectedFee.active) {
      setPeriodSubmitError(
        'Khoản thu đang chọn đã ngừng hoạt động, không thể tạo kỳ thu mới.'
      );
      return;
    }

    const trimmedCode = periodForm.code.trim();
    const trimmedName = periodForm.name.trim();
    const trimmedUnit = periodForm.unit.trim();
    const isVoluntary = selectedFee.type === 'VOLUNTARY';
    const errors = {};

    if (!trimmedCode) {
      errors.code = 'Mã kỳ không được để trống.';
    } else if (trimmedCode.length > 30) {
      errors.code = 'Mã kỳ không được vượt quá 30 ký tự.';
    }

    if (!trimmedName) {
      errors.name = 'Tên kỳ không được để trống.';
    } else if (trimmedName.length > 120) {
      errors.name = 'Tên kỳ không được vượt quá 120 ký tự.';
    }

    if (!periodForm.startDate) {
      errors.startDate = 'Ngày bắt đầu không được để trống.';
    }
    if (!periodForm.endDate) {
      errors.endDate = 'Ngày kết thúc không được để trống.';
    } else if (periodForm.startDate && periodForm.endDate < periodForm.startDate) {
      errors.endDate = 'Ngày kết thúc không được trước ngày bắt đầu.';
    }

    if (!periodForm.dueDate) {
      errors.dueDate = 'Hạn đóng không được để trống.';
    } else if (periodForm.startDate && periodForm.dueDate < periodForm.startDate) {
      errors.dueDate = 'Hạn đóng không được trước ngày bắt đầu.';
    }

    if (!['DRAFT', 'OPEN'].includes(periodForm.status)) {
      errors.status = 'Khi tạo kỳ, trạng thái phải là Chuẩn bị hoặc Đang thu.';
    }

    let parsedUnitPrice = null;
    if (!isVoluntary) {
      const rawPrice = String(periodForm.unitPrice).trim();
      if (!rawPrice) {
        errors.unitPrice = 'Kỳ thu bắt buộc phải có đơn giá lớn hơn 0.';
      } else if (!/^\d{1,13}(\.\d{1,2})?$/.test(rawPrice)) {
        errors.unitPrice =
          'Đơn giá phải là số dương, tối đa 13 chữ số phần nguyên và 2 chữ số thập phân.';
      } else {
        parsedUnitPrice = Number(rawPrice);
        if (!Number.isFinite(parsedUnitPrice) || parsedUnitPrice <= 0) {
          errors.unitPrice = 'Đơn giá phải lớn hơn 0.';
        }
      }

      if (trimmedUnit.length > 30) {
        errors.unit = 'Đơn vị tính không được vượt quá 30 ký tự.';
      }
    }

    setPeriodFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setPeriodSubmitError('Vui lòng kiểm tra thông tin kỳ thu.');
      return;
    }

    setPeriodSubmitting(true);
    try {
      const { data } = await createFeePeriod(selectedFee.id, {
        code: trimmedCode,
        name: trimmedName,
        startDate: periodForm.startDate,
        endDate: periodForm.endDate,
        dueDate: periodForm.dueDate,
        unitPrice: isVoluntary ? null : parsedUnitPrice,
        unit: isVoluntary ? null : trimmedUnit || null,
        status: periodForm.status,
      });

      setPeriodSubmitSuccess(
        `Đã tạo kỳ thu "${data?.name || trimmedName}" (${data?.code || trimmedCode}) cho khoản "${selectedFee.name}".`
      );
      setPeriodForm({
        code: '',
        name: '',
        startDate: '',
        endDate: '',
        dueDate: '',
        unitPrice: '',
        unit: isVoluntary
          ? ''
          : defaultUnitForMethod(selectedFee.calculationMethod),
        status: 'OPEN',
      });
      setPeriodFieldErrors({});

      setPeriodFilters((prev) => ({ ...prev, page: 0 }));
      await loadPeriods();
    } catch (err) {
      setPeriodFieldErrors(err?.fieldErrors || {});
      setPeriodSubmitError(
        err?.message || 'Tạo kỳ thu không thành công. Vui lòng thử lại.'
      );
    } finally {
      setPeriodSubmitting(false);
    }
  }

  function handleOpenPeriodsForFee(fee) {
    setSelectorFees((prev) =>
      prev.some((item) => item.id === fee.id) ? prev : [fee, ...prev]
    );
    setSelectedFeeId(String(fee.id));
    setPeriodFilters((prev) => ({ ...prev, page: 0 }));
    setActiveTab('periods');
  }

  const notice = MOCK_NOTICE;
  const receipt = MOCK_RECEIPT;

  return (
    <div>
      {isMockAuth && (
        <div className="alert alert-warn no-print">
          <strong>Chế độ Mock Auth đang bật:</strong> Cần tắt{' '}
          <code>VITE_AUTH_MODE=mock</code> và đăng nhập thật với backend nhánh{' '}
          <code>feature/fee-queries</code> để gọi API khoản thu và kỳ thu.
        </div>
      )}

      <div className="card no-print">
        <div className="btn-row">
          <button
            type="button"
            className={`btn ${activeTab === 'fees' ? 'btn-primary' : ''}`}
            onClick={() => setActiveTab('fees')}
          >
            Khoản thu (API thật)
          </button>
          <button
            type="button"
            className={`btn ${activeTab === 'periods' ? 'btn-primary' : ''}`}
            onClick={() => setActiveTab('periods')}
          >
            Kỳ / Đợt thu (API thật)
          </button>
          <button
            type="button"
            className={`btn ${activeTab === 'documents' ? 'btn-primary' : ''}`}
            onClick={() => setActiveTab('documents')}
          >
            Mẫu chứng từ (Mock)
          </button>
        </div>
      </div>

      {/* ==================== TAB 1: KHOẢN THU ==================== */}
      {activeTab === 'fees' && (
        <div>
          {canConfigFee ? (
            <div className="card">
              <h3>Tạo khoản thu mới (POST /api/fees)</h3>
              {feeSubmitSuccess && (
                <div className="alert alert-success">{feeSubmitSuccess}</div>
              )}
              {feeSubmitError && (
                <div className="alert alert-danger">{feeSubmitError}</div>
              )}

              <form onSubmit={handleCreateFee} noValidate>
                <div className="form-grid">
                  <div className="field">
                    <label htmlFor="fee-code">Mã khoản thu *</label>
                    <input
                      id="fee-code"
                      type="text"
                      maxLength={30}
                      value={feeForm.code}
                      onChange={(e) =>
                        setFeeForm((prev) => ({ ...prev, code: e.target.value }))
                      }
                      placeholder="Ví dụ: PHI-QL, QUY-KH"
                      disabled={feeSubmitting}
                    />
                    {feeFieldErrors.code && (
                      <span className="field-error">{feeFieldErrors.code}</span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="fee-name">Tên khoản thu *</label>
                    <input
                      id="fee-name"
                      type="text"
                      maxLength={120}
                      value={feeForm.name}
                      onChange={(e) =>
                        setFeeForm((prev) => ({ ...prev, name: e.target.value }))
                      }
                      placeholder="Ví dụ: Phí quản lý chung cư"
                      disabled={feeSubmitting}
                    />
                    {feeFieldErrors.name && (
                      <span className="field-error">{feeFieldErrors.name}</span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="fee-type">Loại khoản thu *</label>
                    <select
                      id="fee-type"
                      value={feeForm.type}
                      onChange={(e) => handleFeeTypeChange(e.target.value)}
                      disabled={feeSubmitting}
                    >
                      <option value="MANDATORY">Bắt buộc (MANDATORY)</option>
                      <option value="VOLUNTARY">Tự nguyện (VOLUNTARY)</option>
                    </select>
                    {feeFieldErrors.type && (
                      <span className="field-error">{feeFieldErrors.type}</span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="fee-calc">Cách tính *</label>
                    <select
                      id="fee-calc"
                      value={feeForm.calculationMethod}
                      onChange={(e) =>
                        setFeeForm((prev) => ({
                          ...prev,
                          calculationMethod: e.target.value,
                        }))
                      }
                      disabled={feeSubmitting || feeForm.type === 'VOLUNTARY'}
                    >
                      {feeForm.type === 'MANDATORY' ? (
                        <>
                          <option value="AREA_BASED">
                            Theo diện tích (AREA_BASED)
                          </option>
                          <option value="FIXED_PER_HOUSEHOLD">
                            Cố định theo hộ (FIXED_PER_HOUSEHOLD)
                          </option>
                        </>
                      ) : (
                        <option value="ACTUAL_AMOUNT">
                          Theo số tiền thực tế (ACTUAL_AMOUNT)
                        </option>
                      )}
                    </select>
                    {feeFieldErrors.calculationMethod && (
                      <span className="field-error">
                        {feeFieldErrors.calculationMethod}
                      </span>
                    )}
                  </div>
                </div>

                <div className="field">
                  <label htmlFor="fee-desc">Mô tả (tối đa 255 ký tự)</label>
                  <input
                    id="fee-desc"
                    type="text"
                    maxLength={255}
                    value={feeForm.description}
                    onChange={(e) =>
                      setFeeForm((prev) => ({
                        ...prev,
                        description: e.target.value,
                      }))
                    }
                    placeholder="Ghi chú phạm vi hoặc cách áp dụng khoản thu"
                    disabled={feeSubmitting}
                  />
                  {feeFieldErrors.description && (
                    <span className="field-error">
                      {feeFieldErrors.description}
                    </span>
                  )}
                </div>

                <div className="btn-row">
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={feeSubmitting}
                  >
                    {feeSubmitting ? 'Đang tạo khoản thu...' : 'Tạo khoản thu'}
                  </button>
                </div>
              </form>
            </div>
          ) : (
            <div className="alert alert-info">
              Tài khoản hiện tại chỉ có quyền xem danh sách khoản thu, không có
              quyền cấu hình (<code>FEE_CONFIG</code>), nên biểu mẫu tạo khoản
              thu được ẩn.
            </div>
          )}

          <div className="card">
            <h3>Danh sách khoản thu (GET /api/fees)</h3>

            <form
              className="form-grid"
              onSubmit={(e) => {
                e.preventDefault();
                setFeeFilters((prev) => ({
                  ...prev,
                  keyword: feeKeywordInput,
                  page: 0,
                }));
              }}
            >
              <div className="field">
                <label htmlFor="fee-filter-kw">Tìm theo mã hoặc tên</label>
                <input
                  id="fee-filter-kw"
                  type="text"
                  value={feeKeywordInput}
                  onChange={(e) => setFeeKeywordInput(e.target.value)}
                  placeholder="Ví dụ: KT-QL, Phí quản lý"
                />
              </div>

              <div className="field">
                <label htmlFor="fee-filter-type">Loại khoản thu</label>
                <select
                  id="fee-filter-type"
                  value={feeFilters.type}
                  onChange={(e) =>
                    setFeeFilters((prev) => ({
                      ...prev,
                      type: e.target.value,
                      page: 0,
                    }))
                  }
                >
                  <option value="">Tất cả</option>
                  <option value="MANDATORY">Bắt buộc</option>
                  <option value="VOLUNTARY">Tự nguyện</option>
                </select>
              </div>

              <div className="field">
                <label htmlFor="fee-filter-active">Trạng thái</label>
                <select
                  id="fee-filter-active"
                  value={feeFilters.active}
                  onChange={(e) =>
                    setFeeFilters((prev) => ({
                      ...prev,
                      active: e.target.value,
                      page: 0,
                    }))
                  }
                >
                  <option value="">Tất cả</option>
                  <option value="true">Đang hoạt động</option>
                  <option value="false">Ngừng hoạt động</option>
                </select>
              </div>

              <div className="field" style={{ justifyContent: 'flex-end' }}>
                <div className="btn-row">
                  <button type="submit" className="btn btn-primary">
                    Tìm kiếm
                  </button>
                  <button
                    type="button"
                    className="btn"
                    onClick={() => {
                      setFeeKeywordInput('');
                      setFeeFilters({
                        keyword: '',
                        type: '',
                        active: '',
                        page: 0,
                        size: 10,
                      });
                    }}
                  >
                    Đặt lại
                  </button>
                </div>
              </div>
            </form>

            {feesError && (
              <div className="alert alert-danger">
                <div>{feesError}</div>
                <div className="btn-row" style={{ marginTop: 8 }}>
                  <button
                    type="button"
                    className="btn btn-sm btn-primary"
                    onClick={loadFees}
                  >
                    Thử lại
                  </button>
                </div>
              </div>
            )}

            {feesLoading ? (
              <p style={{ color: '#475569' }}>Đang tải danh sách khoản thu...</p>
            ) : feesPageData.items.length === 0 ? (
              <div className="alert alert-warn" style={{ marginBottom: 0 }}>
                Không có khoản thu nào phù hợp với điều kiện lọc hiện tại.
              </div>
            ) : (
              <>
                <div className="table-responsive">
                  <table>
                    <thead>
                      <tr>
                        <th>Mã khoản</th>
                        <th>Tên khoản thu</th>
                        <th>Loại</th>
                        <th>Cách tính</th>
                        <th>Trạng thái</th>
                        <th>Mô tả</th>
                        <th>Thao tác</th>
                      </tr>
                    </thead>
                    <tbody>
                      {feesPageData.items.map((fee) => (
                        <tr key={fee.id}>
                          <td>
                            <code>{fee.code}</code>
                          </td>
                          <td>{fee.name}</td>
                          <td>
                            <span
                              className={`badge ${
                                fee.type === 'MANDATORY'
                                  ? 'badge-info'
                                  : 'badge-success'
                              }`}
                            >
                              {formatFeeType(fee.type)}
                            </span>
                          </td>
                          <td>{formatCalculationMethod(fee.calculationMethod)}</td>
                          <td>
                            <span
                              className={`badge ${
                                fee.active ? 'badge-success' : 'badge-danger'
                              }`}
                            >
                              {fee.active ? 'Đang hoạt động' : 'Ngừng hoạt động'}
                            </span>
                          </td>
                          <td>{fee.description || '—'}</td>
                          <td>
                            <button
                              type="button"
                              className="btn btn-sm"
                              onClick={() => handleOpenPeriodsForFee(fee)}
                            >
                              Kỳ thu
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div className="pagination-row">
                  <span style={{ fontSize: 13, color: '#475569' }}>
                    Tổng: <strong>{feesPageData.totalElements}</strong> khoản thu
                    — Trang {feesPageData.page + 1}/
                    {Math.max(feesPageData.totalPages, 1)}
                  </span>
                  <div className="btn-row">
                    <button
                      type="button"
                      className="btn btn-sm"
                      disabled={feesPageData.page <= 0 || feesLoading}
                      onClick={() =>
                        setFeeFilters((prev) => ({
                          ...prev,
                          page: Math.max(prev.page - 1, 0),
                        }))
                      }
                    >
                      Trước
                    </button>
                    <button
                      type="button"
                      className="btn btn-sm"
                      disabled={
                        feesPageData.page + 1 >= feesPageData.totalPages ||
                        feesLoading
                      }
                      onClick={() =>
                        setFeeFilters((prev) => ({
                          ...prev,
                          page: prev.page + 1,
                        }))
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

      {/* ==================== TAB 2: KỲ THU / ĐỢT THU ==================== */}
      {activeTab === 'periods' && (
        <div>
          <div className="card">
            <h3>Chọn khoản thu (nạp từ GET /api/fees)</h3>

            {selectorError && (
              <div className="alert alert-danger">
                <div>{selectorError}</div>
                <div className="btn-row" style={{ marginTop: 8 }}>
                  <button
                    type="button"
                    className="btn btn-sm btn-primary"
                    onClick={() => loadSelectorFees({ page: 0, append: false })}
                  >
                    Tải lại danh sách khoản thu
                  </button>
                </div>
              </div>
            )}

            <div className="toolbar-row">
              <div
                className="field"
                style={{ flex: 1, minWidth: 260, marginBottom: 0 }}
              >
                <label htmlFor="period-fee-select">Khoản thu áp dụng *</label>
                <select
                  id="period-fee-select"
                  value={selectedFeeId}
                  onChange={(e) => {
                    setSelectedFeeId(e.target.value);
                    setPeriodFilters((prev) => ({ ...prev, page: 0 }));
                  }}
                  disabled={selectorLoading && selectorFees.length === 0}
                >
                  {selectorFees.length === 0 ? (
                    <option value="">
                      {selectorLoading
                        ? 'Đang tải danh sách khoản thu...'
                        : 'Chưa có khoản thu nào'}
                    </option>
                  ) : (
                    selectorFees.map((fee) => (
                      <option key={fee.id} value={fee.id}>
                        {fee.code} — {fee.name} ({formatFeeType(fee.type)}
                        {fee.active ? '' : ' • Ngừng hoạt động'})
                      </option>
                    ))
                  )}
                </select>
              </div>

              <div className="btn-row">
                <button
                  type="button"
                  className="btn"
                  disabled={selectorLoading}
                  onClick={() => loadSelectorFees({ page: 0, append: false })}
                >
                  Làm mới danh sách
                </button>
                {selectorMeta.page + 1 < selectorMeta.totalPages && (
                  <button
                    type="button"
                    className="btn"
                    disabled={selectorLoading}
                    onClick={() =>
                      loadSelectorFees({
                        page: selectorMeta.page + 1,
                        append: true,
                      })
                    }
                  >
                    {selectorLoading
                      ? 'Đang tải thêm...'
                      : `Tải thêm (${selectorFees.length}/${selectorMeta.totalElements})`}
                  </button>
                )}
              </div>
            </div>

            {selectedFee && (
              <div
                className="btn-row"
                style={{ marginTop: 12, fontSize: 13, color: '#475569' }}
              >
                <span
                  className={`badge ${
                    selectedFee.type === 'MANDATORY'
                      ? 'badge-info'
                      : 'badge-success'
                  }`}
                >
                  Loại: {formatFeeType(selectedFee.type)}
                </span>
                <span className="badge badge-info">
                  Cách tính:{' '}
                  {formatCalculationMethod(selectedFee.calculationMethod)}
                </span>
                <span
                  className={`badge ${
                    selectedFee.active ? 'badge-success' : 'badge-danger'
                  }`}
                >
                  {selectedFee.active ? 'Đang hoạt động' : 'Ngừng hoạt động'}
                </span>
              </div>
            )}
          </div>

          {canConfigFee ? (
            <div className="card">
              <h3>
                Tạo kỳ / đợt thu mới{' '}
                {selectedFee
                  ? `(POST /api/fees/${selectedFee.id}/periods)`
                  : ''}
              </h3>

              {selectedFee && !selectedFee.active && (
                <div className="alert alert-danger">
                  Khoản thu <strong>{selectedFee.code}</strong> đã ngừng hoạt
                  động nên không thể tạo kỳ thu mới.
                </div>
              )}

              {selectedFee?.type === 'VOLUNTARY' && (
                <div className="alert alert-info">
                  Đang chọn khoản <strong>Tự nguyện</strong>: hệ thống không thu
                  theo đơn giá cố định và sẽ tự động gửi{' '}
                  <code>unitPrice: null</code>, <code>unit: null</code> theo hợp
                  đồng <code>api-fee-periods.md</code>.
                </div>
              )}

              {periodSubmitSuccess && (
                <div className="alert alert-success">{periodSubmitSuccess}</div>
              )}
              {periodSubmitError && (
                <div className="alert alert-danger">{periodSubmitError}</div>
              )}

              <form onSubmit={handleCreatePeriod} noValidate>
                <div className="form-grid">
                  <div className="field">
                    <label htmlFor="period-code">Mã kỳ / đợt *</label>
                    <input
                      id="period-code"
                      type="text"
                      maxLength={30}
                      value={periodForm.code}
                      onChange={(e) =>
                        setPeriodForm((prev) => ({
                          ...prev,
                          code: e.target.value,
                        }))
                      }
                      placeholder="Ví dụ: 2027-01 hoặc DOT-2027-KH"
                      disabled={periodSubmitting || !selectedFee?.active}
                    />
                    {periodFieldErrors.code && (
                      <span className="field-error">
                        {periodFieldErrors.code}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="period-name">Tên kỳ / đợt *</label>
                    <input
                      id="period-name"
                      type="text"
                      maxLength={120}
                      value={periodForm.name}
                      onChange={(e) =>
                        setPeriodForm((prev) => ({
                          ...prev,
                          name: e.target.value,
                        }))
                      }
                      placeholder="Ví dụ: Phí quản lý tháng 01/2027"
                      disabled={periodSubmitting || !selectedFee?.active}
                    />
                    {periodFieldErrors.name && (
                      <span className="field-error">
                        {periodFieldErrors.name}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="period-status">Trạng thái ban đầu *</label>
                    <select
                      id="period-status"
                      value={periodForm.status}
                      onChange={(e) =>
                        setPeriodForm((prev) => ({
                          ...prev,
                          status: e.target.value,
                        }))
                      }
                      disabled={periodSubmitting || !selectedFee?.active}
                    >
                      <option value="DRAFT">Chuẩn bị (DRAFT)</option>
                      <option value="OPEN">Đang thu (OPEN)</option>
                    </select>
                    {periodFieldErrors.status && (
                      <span className="field-error">
                        {periodFieldErrors.status}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="period-start">Ngày bắt đầu *</label>
                    <input
                      id="period-start"
                      type="date"
                      value={periodForm.startDate}
                      onChange={(e) =>
                        setPeriodForm((prev) => ({
                          ...prev,
                          startDate: e.target.value,
                        }))
                      }
                      disabled={periodSubmitting || !selectedFee?.active}
                    />
                    {periodFieldErrors.startDate && (
                      <span className="field-error">
                        {periodFieldErrors.startDate}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="period-end">Ngày kết thúc *</label>
                    <input
                      id="period-end"
                      type="date"
                      value={periodForm.endDate}
                      onChange={(e) =>
                        setPeriodForm((prev) => ({
                          ...prev,
                          endDate: e.target.value,
                        }))
                      }
                      disabled={periodSubmitting || !selectedFee?.active}
                    />
                    {periodFieldErrors.endDate && (
                      <span className="field-error">
                        {periodFieldErrors.endDate}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="period-due">Hạn đóng *</label>
                    <input
                      id="period-due"
                      type="date"
                      value={periodForm.dueDate}
                      onChange={(e) =>
                        setPeriodForm((prev) => ({
                          ...prev,
                          dueDate: e.target.value,
                        }))
                      }
                      disabled={periodSubmitting || !selectedFee?.active}
                    />
                    {periodFieldErrors.dueDate && (
                      <span className="field-error">
                        {periodFieldErrors.dueDate}
                      </span>
                    )}
                  </div>

                  {selectedFee?.type !== 'VOLUNTARY' && (
                    <>
                      <div className="field">
                        <label htmlFor="period-price">Đơn giá (VND) *</label>
                        <input
                          id="period-price"
                          type="number"
                          min="0.01"
                          step="any"
                          value={periodForm.unitPrice}
                          onChange={(e) =>
                            setPeriodForm((prev) => ({
                              ...prev,
                              unitPrice: e.target.value,
                            }))
                          }
                          placeholder="Ví dụ: 10000"
                          disabled={periodSubmitting || !selectedFee?.active}
                        />
                        {periodFieldErrors.unitPrice && (
                          <span className="field-error">
                            {periodFieldErrors.unitPrice}
                          </span>
                        )}
                      </div>

                      <div className="field">
                        <label htmlFor="period-unit">
                          Đơn vị tính (tối đa 30 ký tự)
                        </label>
                        <input
                          id="period-unit"
                          type="text"
                          maxLength={30}
                          value={periodForm.unit}
                          onChange={(e) =>
                            setPeriodForm((prev) => ({
                              ...prev,
                              unit: e.target.value,
                            }))
                          }
                          placeholder="Ví dụ: VND/m2 hoặc VND/ho"
                          disabled={periodSubmitting || !selectedFee?.active}
                        />
                        {periodFieldErrors.unit && (
                          <span className="field-error">
                            {periodFieldErrors.unit}
                          </span>
                        )}
                      </div>
                    </>
                  )}
                </div>

                <div className="btn-row">
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={periodSubmitting || !selectedFee?.active}
                  >
                    {periodSubmitting ? 'Đang tạo kỳ thu...' : 'Tạo kỳ thu'}
                  </button>
                </div>
              </form>
            </div>
          ) : (
            <div className="alert alert-info">
              Tài khoản hiện tại chỉ có quyền xem danh sách kỳ thu, không có
              quyền cấu hình (<code>FEE_CONFIG</code>), nên biểu mẫu tạo kỳ thu
              được ẩn.
            </div>
          )}

          <div className="card">
            <h3>
              Danh sách kỳ thu{' '}
              {selectedFee
                ? `của "${selectedFee.name}" (GET /api/fees/${selectedFee.id}/periods)`
                : ''}
            </h3>

            <form
              className="form-grid"
              onSubmit={(e) => {
                e.preventDefault();
                setPeriodFilters((prev) => ({
                  ...prev,
                  keyword: periodKeywordInput,
                  page: 0,
                }));
              }}
            >
              <div className="field">
                <label htmlFor="period-filter-kw">Tìm theo mã hoặc tên kỳ</label>
                <input
                  id="period-filter-kw"
                  type="text"
                  value={periodKeywordInput}
                  onChange={(e) => setPeriodKeywordInput(e.target.value)}
                  placeholder="Ví dụ: 2026-11, Tháng 11"
                />
              </div>

              <div className="field">
                <label htmlFor="period-filter-status">Trạng thái kỳ</label>
                <select
                  id="period-filter-status"
                  value={periodFilters.status}
                  onChange={(e) =>
                    setPeriodFilters((prev) => ({
                      ...prev,
                      status: e.target.value,
                      page: 0,
                    }))
                  }
                >
                  <option value="">Tất cả</option>
                  <option value="DRAFT">Chuẩn bị (DRAFT)</option>
                  <option value="OPEN">Đang thu (OPEN)</option>
                  <option value="CLOSED">Đã kết thúc (CLOSED)</option>
                </select>
              </div>

              <div className="field" style={{ justifyContent: 'flex-end' }}>
                <div className="btn-row">
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={!selectedFeeId}
                  >
                    Tìm kiếm
                  </button>
                  <button
                    type="button"
                    className="btn"
                    onClick={() => {
                      setPeriodKeywordInput('');
                      setPeriodFilters({
                        keyword: '',
                        status: '',
                        page: 0,
                        size: 10,
                      });
                    }}
                  >
                    Đặt lại
                  </button>
                </div>
              </div>
            </form>

            {periodsError && (
              <div className="alert alert-danger">
                <div>{periodsError}</div>
                <div className="btn-row" style={{ marginTop: 8 }}>
                  <button
                    type="button"
                    className="btn btn-sm btn-primary"
                    onClick={loadPeriods}
                  >
                    Thử lại
                  </button>
                </div>
              </div>
            )}

            {!selectedFeeId ? (
              <div className="alert alert-warn" style={{ marginBottom: 0 }}>
                Chưa có khoản thu nào được chọn.
              </div>
            ) : periodsLoading ? (
              <p style={{ color: '#475569' }}>Đang tải danh sách kỳ thu...</p>
            ) : periodsPageData.items.length === 0 ? (
              <div className="alert alert-warn" style={{ marginBottom: 0 }}>
                Khoản thu này chưa có kỳ/đợt thu nào khớp bộ lọc.
              </div>
            ) : (
              <>
                <div className="table-responsive">
                  <table>
                    <thead>
                      <tr>
                        <th>Mã kỳ</th>
                        <th>Tên kỳ / đợt</th>
                        <th>Ngày bắt đầu</th>
                        <th>Ngày kết thúc</th>
                        <th>Hạn đóng</th>
                        <th>Đơn giá</th>
                        <th>Trạng thái</th>
                      </tr>
                    </thead>
                    <tbody>
                      {periodsPageData.items.map((p) => (
                        <tr key={p.id}>
                          <td>
                            <code>{p.code}</code>
                          </td>
                          <td>{p.name}</td>
                          <td>{p.startDate}</td>
                          <td>{p.endDate}</td>
                          <td>{p.dueDate}</td>
                          <td>
                            {p.unitPrice !== null && p.unitPrice !== undefined
                              ? `${priceFormatter.format(Number(p.unitPrice))}${p.unit ? ` ${p.unit}` : ' VND'}`
                              : '—'}
                          </td>
                          <td>
                            <span className={getPeriodStatusBadgeClass(p.status)}>
                              {formatPeriodStatus(p.status)}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div className="pagination-row">
                  <span style={{ fontSize: 13, color: '#475569' }}>
                    Tổng: <strong>{periodsPageData.totalElements}</strong> kỳ thu
                    — Trang {periodsPageData.page + 1}/
                    {Math.max(periodsPageData.totalPages, 1)}
                  </span>
                  <div className="btn-row">
                    <button
                      type="button"
                      className="btn btn-sm"
                      disabled={periodsPageData.page <= 0 || periodsLoading}
                      onClick={() =>
                        setPeriodFilters((prev) => ({
                          ...prev,
                          page: Math.max(prev.page - 1, 0),
                        }))
                      }
                    >
                      Trước
                    </button>
                    <button
                      type="button"
                      className="btn btn-sm"
                      disabled={
                        periodsPageData.page + 1 >=
                          periodsPageData.totalPages || periodsLoading
                      }
                      onClick={() =>
                        setPeriodFilters((prev) => ({
                          ...prev,
                          page: prev.page + 1,
                        }))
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

      {/* ==================== TAB 3: MẪU CHỨNG TỪ (MOCK) ==================== */}
      {activeTab === 'documents' && (
        <div>
          <div className="alert alert-warn no-print">
            <strong>Dữ liệu giả lập (Mock Data — Chờ API chứng từ):</strong>{' '}
            Minh họa mẫu xem trước &amp; in Thông báo thu tiền (US-12) và Biên
            nhận thu tiền (US-13) khớp <code>docs/design/api-documents.md</code>
            . In lại biên nhận chỉ gọi <code>GET</code>, không tạo giao dịch
            mới.
          </div>

          <div className="card no-print">
            <div className="btn-row">
              <button
                type="button"
                className={`btn ${activeDoc === 'notice' ? 'btn-primary' : ''}`}
                onClick={() => setActiveDoc('notice')}
              >
                Xem trước Thông báo thu tiền (US-12)
              </button>
              <button
                type="button"
                className={`btn ${activeDoc === 'receipt' ? 'btn-primary' : ''}`}
                onClick={() => setActiveDoc('receipt')}
              >
                Xem trước Biên nhận thu tiền (US-13)
              </button>
              <button
                type="button"
                className="btn"
                onClick={() => window.print()}
              >
                In chứng từ đang xem
              </button>
            </div>
          </div>

          {activeDoc === 'notice' ? (
            <div className="doc-preview">
              {notice.isSampleData && (
                <div className="doc-sample-banner">
                  BẢN MẪU — DỮ LIỆU GIẢ LẬP (KHÔNG CÓ GIÁ TRỊ THANH TOÁN)
                </div>
              )}

              <div className="doc-header">
                <div className="doc-issuer">{notice.issuer.name}</div>
                <h2>THÔNG BÁO THU TIỀN</h2>
                <p className="doc-subtitle">Kỳ thu: {notice.period.name}</p>
              </div>

              <div className="doc-meta-grid">
                <div>
                  <strong>Mã hộ:</strong> {notice.household.householdCode}
                </div>
                <div>
                  <strong>Căn hộ:</strong> {notice.household.apartmentCode}
                </div>
                <div>
                  <strong>Chủ hộ hiện tại:</strong>{' '}
                  {notice.household.headOfHouseholdName || '—'}
                </div>
                <div>
                  <strong>Hạn đóng:</strong> {notice.dueDate}
                </div>
                {notice.calculation.method === 'AREA_BASED' && (
                  <div>
                    <strong>Diện tích áp dụng:</strong>{' '}
                    {areaFormatter.format(notice.calculation.areaApplied)} m²
                  </div>
                )}
                <div>
                  <strong>Thời điểm dựng thông báo:</strong>{' '}
                  {notice.generatedAt}
                </div>
              </div>

              <div className="table-responsive">
                <table>
                  <thead>
                    <tr>
                      <th>Khoản thu</th>
                      <th>Cách tính</th>
                      <th>Phải thu</th>
                      <th>Đã đóng</th>
                      <th>Còn thiếu</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td>{notice.fee.name}</td>
                      <td>
                        {notice.calculation.method === 'AREA_BASED'
                          ? `${areaFormatter.format(notice.calculation.areaApplied)} m² × ${formatVnd(notice.calculation.unitPriceApplied)}/m²`
                          : `Mức cố định theo hộ (${formatVnd(notice.amountDue)})`}
                      </td>
                      <td>{formatVnd(notice.amountDue)}</td>
                      <td>{formatVnd(notice.paidAmount)}</td>
                      <td>
                        <strong>{formatVnd(notice.remainingAmount)}</strong>
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>

              <div className="signature-grid">
                <div className="signature-box">
                  <div className="signature-title">Đại diện hộ gia đình</div>
                  <div className="signature-hint">(Ký, ghi rõ họ tên)</div>
                </div>
                <div className="signature-box">
                  <div className="signature-title">Người lập thông báo</div>
                  <div className="signature-hint">(Ký, ghi rõ họ tên)</div>
                  <div className="signature-name">{notice.preparedBy}</div>
                </div>
              </div>
            </div>
          ) : (
            <div className="doc-preview">
              {receipt.isSampleData && (
                <div className="doc-sample-banner">
                  BẢN MẪU — DỮ LIỆU GIẢ LẬP (KHÔNG CÓ GIÁ TRỊ CHỨNG TỪ)
                </div>
              )}

              {receipt.transactionStatus === 'CANCELLED' && (
                <div className="alert alert-danger">
                  <strong>GIAO DỊCH ĐÃ HỦY</strong>
                  {receipt.cancellation?.reason
                    ? ` — Lý do: ${receipt.cancellation.reason}`
                    : ''}
                </div>
              )}

              <div className="doc-header">
                <div className="doc-issuer">{receipt.issuer.name}</div>
                <h2>BIÊN NHẬN THU TIỀN</h2>
                <p className="doc-subtitle">
                  Mã giao dịch: <strong>{receipt.transactionCode}</strong>
                </p>
              </div>

              <div className="doc-meta-grid">
                <div>
                  <strong>Mã hộ:</strong> {receipt.household.householdCode}
                </div>
                <div>
                  <strong>Căn hộ:</strong> {receipt.household.apartmentCode}
                </div>
                <div>
                  <strong>Chủ hộ hiện tại:</strong>{' '}
                  {receipt.household.headOfHouseholdName || '—'}
                </div>
                <div>
                  <strong>Thời điểm thu:</strong> {receipt.collectedAt}
                </div>
                <div>
                  <strong>Khoản thu:</strong> {receipt.fee.name} —{' '}
                  {receipt.period.name}
                </div>
                <div>
                  <strong>Hình thức thu:</strong>{' '}
                  {formatPaymentMethod(receipt.paymentMethod)}
                </div>
                <div>
                  <strong>Người thu tiền:</strong>{' '}
                  {receipt.collectedBy.fullName} ({receipt.collectedBy.username})
                </div>
              </div>

              <div className="doc-amount-box">
                <div>
                  <strong>Số tiền đã nộp lần này:</strong>{' '}
                  <span className="doc-amount-highlight">
                    {formatVnd(receipt.amount)}
                  </span>
                </div>
                <div>
                  <strong>Bằng chữ:</strong> <em>{receipt.amountInWords}</em>
                </div>
              </div>

              {receipt.fee.type === 'MANDATORY' &&
                receipt.receivableSummary && (
                  <div className="doc-balance-note">
                    <strong>
                      Tình hình thanh toán tại thời điểm tra cứu (
                      {receipt.receivableSummary.balanceAsOf}):
                    </strong>{' '}
                    Phải thu {formatVnd(receipt.receivableSummary.amountDue)} |
                    Tổng đã thu hợp lệ{' '}
                    {formatVnd(receipt.receivableSummary.paidAmount)} | Còn
                    thiếu{' '}
                    <strong>
                      {formatVnd(receipt.receivableSummary.remainingAmount)}
                    </strong>
                    .
                  </div>
                )}

              <div className="signature-grid">
                <div className="signature-box">
                  <div className="signature-title">Người nộp tiền</div>
                  <div className="signature-hint">(Ký, ghi rõ họ tên)</div>
                </div>
                <div className="signature-box">
                  <div className="signature-title">Người thu tiền</div>
                  <div className="signature-hint">(Ký, ghi rõ họ tên)</div>
                  <div className="signature-name">
                    {receipt.collectedBy.fullName}
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
