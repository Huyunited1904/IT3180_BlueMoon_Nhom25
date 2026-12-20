import { useCallback, useEffect, useRef, useState } from 'react';
import {
  createTemporaryResidence,
  fetchHouseholdHistory,
  fetchResidentHistory,
  fetchTemporaryResidenceDetail,
  fetchTemporaryResidences,
  recordMoveIn,
  recordMoveOut,
  updateTemporaryResidence,
} from '../api/residencyApi';
import { useAuth } from '../context/AuthContext';

const TEMPORARY_EVENT_TYPES = new Set([
  'TEMPORARY_RESIDENCE',
  'TEMPORARY_ABSENCE',
]);

const RELATIONSHIP_OPTIONS = [
  { value: 'CHU_HO', label: 'Chủ hộ (CHU_HO)' },
  { value: 'VO_CHONG', label: 'Vợ / Chồng (VO_CHONG)' },
  { value: 'CON', label: 'Con (CON)' },
  { value: 'CHA_ME', label: 'Cha / Mẹ (CHA_ME)' },
  { value: 'ANH_CHI_EM', label: 'Anh / Chị / Em (ANH_CHI_EM)' },
  { value: 'KHAC', label: 'Khác (KHAC)' },
];

function formatEventTypeLabel(type) {
  switch (type) {
    case 'MOVE_IN':
      return 'Chuyển đến';
    case 'MOVE_OUT':
      return 'Chuyển đi';
    case 'TEMPORARY_RESIDENCE':
      return 'Tạm trú';
    case 'TEMPORARY_ABSENCE':
      return 'Tạm vắng';
    default:
      return type || '—';
  }
}

function formatHistoryEndDate(eventType, endDate) {
  if (!TEMPORARY_EVENT_TYPES.has(eventType)) {
    return '—';
  }
  return endDate || 'Chưa xác định';
}

function isPositiveIntString(value) {
  return /^\d+$/.test(String(value).trim()) && Number(value) > 0;
}

export default function ResidentsPage() {
  const { hasAnyPermission, isMockAuth } = useAuth();
  const canRead = hasAnyPermission(['HOUSEHOLD_READ']);
  const canWrite = hasAnyPermission(['RESIDENT_CHANGE_WRITE']);

  const [activeTab, setActiveTab] = useState('temporary');

  // ==================== TAB 1: TẠM TRÚ / TẠM VẮNG (US-07) ====================
  const [tempFilterInputs, setTempFilterInputs] = useState({
    residentId: '',
    householdId: '',
    recordType: '',
    fromDate: '',
    toDate: '',
  });
  const [tempFilters, setTempFilters] = useState({
    residentId: '',
    householdId: '',
    recordType: '',
    fromDate: '',
    toDate: '',
    page: 0,
    size: 10,
  });
  const [tempPageData, setTempPageData] = useState({
    items: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
  });
  const [tempLoading, setTempLoading] = useState(false);
  const [tempError, setTempError] = useState('');
  const tempAbortRef = useRef(null);

  // Form tạo tạm trú/tạm vắng
  const [tempForm, setTempForm] = useState({
    residentId: '1',
    householdId: '1',
    recordType: 'TEMPORARY_ABSENCE',
    startDate: '',
    endDate: '',
    locationAddress: '',
    reason: '',
  });
  const [tempFieldErrors, setTempFieldErrors] = useState({});
  const [tempSubmitError, setTempSubmitError] = useState('');
  const [tempSubmitSuccess, setTempSubmitSuccess] = useState('');
  const [tempSubmitting, setTempSubmitting] = useState(false);

  // Panel chi tiết & cập nhật tạm trú/tạm vắng (kèm version)
  const [editDetail, setEditDetail] = useState(null);
  const [editForm, setEditForm] = useState({
    endDate: '',
    locationAddress: '',
    reason: '',
  });
  const [editLoading, setEditLoading] = useState(false);
  const [editLoadError, setEditLoadError] = useState('');
  const [editFieldErrors, setEditFieldErrors] = useState({});
  const [editSubmitError, setEditSubmitError] = useState('');
  const [editSubmitSuccess, setEditSubmitSuccess] = useState('');
  const [editConflict, setEditConflict] = useState(false);
  const [editSubmitting, setEditSubmitting] = useState(false);

  // ==================== TAB 2: CHUYỂN ĐẾN / CHUYỂN ĐI (US-06) ====================
  const [moveMode, setMoveMode] = useState('move-in');
  const [moveForm, setMoveForm] = useState({
    residentId: '3',
    householdId: '3',
    effectiveDate: '',
    relationshipToHead: 'CON',
    note: '',
  });
  const [moveFieldErrors, setMoveFieldErrors] = useState({});
  const [moveSubmitError, setMoveSubmitError] = useState('');
  const [moveSubmitSuccess, setMoveSubmitSuccess] = useState('');
  const [lastMovedResidentId, setLastMovedResidentId] = useState('');
  const [moveSubmitting, setMoveSubmitting] = useState(false);

  // ==================== TAB 3: LỊCH SỬ BIẾN ĐỘNG CƯ TRÚ (US-15) ====================
  const [historyScope, setHistoryScope] = useState('household');
  const [historyTargetInput, setHistoryTargetInput] = useState('1');
  const [historyFilterInputs, setHistoryFilterInputs] = useState({
    eventType: '',
    fromDate: '',
    toDate: '',
  });
  const [historyQuery, setHistoryQuery] = useState({
    scope: 'household',
    targetId: '1',
    eventType: '',
    fromDate: '',
    toDate: '',
    page: 0,
    size: 10,
  });
  const [historyPageData, setHistoryPageData] = useState({
    items: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
  });
  const [historyLoading, setHistoryLoading] = useState(false);
  const [historyError, setHistoryError] = useState('');
  const historyAbortRef = useRef(null);

  // --- Load danh sách tạm trú/tạm vắng ---
  const loadTemporaryList = useCallback(async () => {
    if (!canRead) return;
    if (tempAbortRef.current) tempAbortRef.current.abort();
    const controller = new AbortController();
    tempAbortRef.current = controller;

    setTempLoading(true);
    setTempError('');
    try {
      const { data } = await fetchTemporaryResidences(tempFilters, {
        signal: controller.signal,
      });
      if (controller.signal.aborted) return;
      setTempPageData({
        items: Array.isArray(data?.items) ? data.items : [],
        page: data?.page ?? tempFilters.page,
        size: data?.size ?? tempFilters.size,
        totalElements: data?.totalElements ?? 0,
        totalPages: data?.totalPages ?? 0,
      });
    } catch (err) {
      if (err?.aborted) return;
      setTempError(
        err?.message || 'Không thể tải danh sách tạm trú/tạm vắng.'
      );
    } finally {
      if (!controller.signal.aborted) {
        setTempLoading(false);
      }
    }
  }, [canRead, tempFilters]);

  useEffect(() => {
    loadTemporaryList();
    return () => {
      if (tempAbortRef.current) tempAbortRef.current.abort();
    };
  }, [loadTemporaryList]);

  // --- Load lịch sử biến động cư trú ---
  const loadHistory = useCallback(async () => {
    if (!canRead || !isPositiveIntString(historyQuery.targetId)) return;
    if (historyAbortRef.current) historyAbortRef.current.abort();
    const controller = new AbortController();
    historyAbortRef.current = controller;

    setHistoryLoading(true);
    setHistoryError('');
    try {
      const params = {
        eventType: historyQuery.eventType,
        fromDate: historyQuery.fromDate,
        toDate: historyQuery.toDate,
        page: historyQuery.page,
        size: historyQuery.size,
      };
      const { data } =
        historyQuery.scope === 'resident'
          ? await fetchResidentHistory(historyQuery.targetId, params, {
              signal: controller.signal,
            })
          : await fetchHouseholdHistory(historyQuery.targetId, params, {
              signal: controller.signal,
            });
      if (controller.signal.aborted) return;
      setHistoryPageData({
        items: Array.isArray(data?.items) ? data.items : [],
        page: data?.page ?? historyQuery.page,
        size: data?.size ?? historyQuery.size,
        totalElements: data?.totalElements ?? 0,
        totalPages: data?.totalPages ?? 0,
      });
    } catch (err) {
      if (err?.aborted) return;
      setHistoryPageData({
        items: [],
        page: 0,
        size: historyQuery.size,
        totalElements: 0,
        totalPages: 0,
      });
      setHistoryError(
        err?.message || 'Không thể tải lịch sử biến động cư trú.'
      );
    } finally {
      if (!controller.signal.aborted) {
        setHistoryLoading(false);
      }
    }
  }, [canRead, historyQuery]);

  useEffect(() => {
    loadHistory();
    return () => {
      if (historyAbortRef.current) historyAbortRef.current.abort();
    };
  }, [loadHistory]);

  // --- Mở chi tiết & form sửa tạm trú/tạm vắng (GET /api/temporary-residences/{id}) ---
  const openEditRegistration = useCallback(async (registrationId) => {
    setActiveTab('temporary');
    setEditLoading(true);
    setEditLoadError('');
    setEditSubmitError('');
    setEditSubmitSuccess('');
    setEditFieldErrors({});
    setEditConflict(false);
    try {
      const { data } = await fetchTemporaryResidenceDetail(registrationId);
      setEditDetail(data);
      setEditForm({
        endDate: data?.endDate || '',
        locationAddress: data?.locationAddress || '',
        reason: data?.reason || '',
      });
    } catch (err) {
      setEditDetail(null);
      setEditLoadError(
        err?.message || 'Không thể tải chi tiết đăng ký tạm trú/tạm vắng.'
      );
    } finally {
      setEditLoading(false);
    }
  }, []);

  // --- Tạo tạm trú/tạm vắng (POST /api/temporary-residences) ---
  async function handleCreateTemporary(event) {
    event.preventDefault();
    setTempSubmitError('');
    setTempSubmitSuccess('');

    const errors = {};
    if (!isPositiveIntString(tempForm.residentId)) {
      errors.residentId = 'Vui lòng nhập ID cư dân hợp lệ (số nguyên > 0).';
    }
    if (!isPositiveIntString(tempForm.householdId)) {
      errors.householdId = 'Vui lòng nhập ID hộ hợp lệ (số nguyên > 0).';
    }
    if (!tempForm.startDate) {
      errors.startDate = 'Ngày bắt đầu không được để trống.';
    }
    if (tempForm.endDate && tempForm.startDate && tempForm.endDate < tempForm.startDate) {
      errors.endDate = 'Ngày kết thúc không được nhỏ hơn ngày bắt đầu.';
    }
    if (tempForm.locationAddress.trim().length > 255) {
      errors.locationAddress = 'Địa chỉ liên quan không được vượt quá 255 ký tự.';
    }
    if (tempForm.reason.trim().length > 255) {
      errors.reason = 'Lý do đăng ký không được vượt quá 255 ký tự.';
    }

    setTempFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setTempSubmitError('Vui lòng kiểm tra lại thông tin đăng ký.');
      return;
    }

    setTempSubmitting(true);
    try {
      const { data } = await createTemporaryResidence(tempForm);
      setTempSubmitSuccess(
        `Đã tạo đăng ký #${data?.id} (${formatEventTypeLabel(data?.recordType)}) cho ${data?.residentFullName || `CD#${data?.residentId}`} tại ${data?.householdCode || `Hộ #${data?.householdId}`}.`
      );
      setTempForm((prev) => ({
        ...prev,
        startDate: '',
        endDate: '',
        locationAddress: '',
        reason: '',
      }));
      setTempFieldErrors({});
      setTempFilters((prev) => ({ ...prev, page: 0 }));
      await Promise.all([loadTemporaryList(), loadHistory()]);
    } catch (err) {
      setTempFieldErrors(err?.fieldErrors || {});
      setTempSubmitError(
        err?.message || 'Tạo đăng ký tạm trú/tạm vắng không thành công.'
      );
    } finally {
      setTempSubmitting(false);
    }
  }

  // --- Cập nhật tạm trú/tạm vắng (PUT /api/temporary-residences/{id} kèm version) ---
  async function handleUpdateTemporary(event) {
    event.preventDefault();
    if (!editDetail) return;

    setEditSubmitError('');
    setEditSubmitSuccess('');
    setEditConflict(false);

    const errors = {};
    if (editForm.endDate && editForm.endDate < editDetail.startDate) {
      errors.endDate = `Ngày kết thúc không được trước ngày bắt đầu (${editDetail.startDate}).`;
    }
    if (editForm.locationAddress.trim().length > 255) {
      errors.locationAddress = 'Địa chỉ liên quan không được vượt quá 255 ký tự.';
    }
    if (editForm.reason.trim().length > 255) {
      errors.reason = 'Lý do đăng ký không được vượt quá 255 ký tự.';
    }

    setEditFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setEditSubmitError('Vui lòng kiểm tra thông tin cập nhật.');
      return;
    }

    setEditSubmitting(true);
    try {
      const { data } = await updateTemporaryResidence(editDetail.id, {
        endDate: editForm.endDate || null,
        locationAddress: editForm.locationAddress,
        reason: editForm.reason,
        version: editDetail.version,
      });
      setEditDetail(data);
      setEditForm({
        endDate: data?.endDate || '',
        locationAddress: data?.locationAddress || '',
        reason: data?.reason || '',
      });
      setEditFieldErrors({});
      setEditSubmitSuccess(
        `Đã cập nhật đăng ký #${data?.id} thành công (phiên bản mới: v${data?.version}).`
      );
      await Promise.all([loadTemporaryList(), loadHistory()]);
    } catch (err) {
      setEditFieldErrors(err?.fieldErrors || {});
      if (err?.status === 409 && err?.code === 'CONCURRENT_MODIFICATION') {
        setEditConflict(true);
        setEditSubmitError(
          err?.message ||
            'Dữ liệu đã thay đổi do thao tác khác. Vui lòng tải lại bản ghi mới nhất trước khi lưu.'
        );
      } else {
        setEditSubmitError(err?.message || 'Cập nhật đăng ký không thành công.');
      }
    } finally {
      setEditSubmitting(false);
    }
  }

  // --- Ghi nhận chuyển đến / chuyển đi (US-06) ---
  async function handleRecordMovement(event) {
    event.preventDefault();
    setMoveSubmitError('');
    setMoveSubmitSuccess('');

    const errors = {};
    if (!isPositiveIntString(moveForm.residentId)) {
      errors.residentId = 'Vui lòng nhập ID cư dân hợp lệ (số nguyên > 0).';
    }
    if (!isPositiveIntString(moveForm.householdId)) {
      errors.householdId = 'Vui lòng nhập ID hộ hợp lệ (số nguyên > 0).';
    }
    if (!moveForm.effectiveDate) {
      errors.effectiveDate = 'Ngày hiệu lực không được để trống.';
    }
    if (moveMode === 'move-in' && !moveForm.relationshipToHead) {
      errors.relationshipToHead = 'Vui lòng chọn quan hệ với chủ hộ.';
    }
    if (moveForm.note.trim().length > 255) {
      errors.note = 'Ghi chú không được vượt quá 255 ký tự.';
    }

    setMoveFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setMoveSubmitError('Vui lòng kiểm tra thông tin biến động cư trú.');
      return;
    }

    setMoveSubmitting(true);
    try {
      const { data } =
        moveMode === 'move-in'
          ? await recordMoveIn(moveForm.residentId, {
              householdId: moveForm.householdId,
              effectiveDate: moveForm.effectiveDate,
              relationshipToHead: moveForm.relationshipToHead,
              note: moveForm.note,
            })
          : await recordMoveOut(moveForm.residentId, {
              householdId: moveForm.householdId,
              effectiveDate: moveForm.effectiveDate,
              note: moveForm.note,
            });

      setLastMovedResidentId(String(data?.residentId || moveForm.residentId));
      setMoveSubmitSuccess(
        `Đã ghi nhận ${formatEventTypeLabel(data?.eventType)} thành công (eventId #${data?.eventId}, cư dân #${data?.residentId}, hộ #${data?.householdId}, ngày hiệu lực ${data?.effectiveDate}).`
      );
      setMoveFieldErrors({});
      setMoveForm((prev) => ({ ...prev, note: '' }));
      await loadHistory();
    } catch (err) {
      setMoveFieldErrors(err?.fieldErrors || {});
      setMoveSubmitError(
        err?.message || 'Ghi nhận biến động cư trú không thành công.'
      );
    } finally {
      setMoveSubmitting(false);
    }
  }

  return (
    <div>
      {isMockAuth && (
        <div className="alert alert-warn">
          <strong>Chế độ Mock Auth đang bật:</strong> Cần tắt{' '}
          <code>VITE_AUTH_MODE=mock</code> và đăng nhập thật với backend nhánh{' '}
          <code>feature/residence-history</code> để gọi các API cư trú.
        </div>
      )}

      <div className="card">
        <div className="btn-row">
          <button
            type="button"
            className={`btn ${activeTab === 'temporary' ? 'btn-primary' : ''}`}
            onClick={() => setActiveTab('temporary')}
          >
            Tạm trú / Tạm vắng (US-07)
          </button>
          <button
            type="button"
            className={`btn ${activeTab === 'movements' ? 'btn-primary' : ''}`}
            onClick={() => setActiveTab('movements')}
          >
            Chuyển đến / Chuyển đi (US-06)
          </button>
          <button
            type="button"
            className={`btn ${activeTab === 'history' ? 'btn-primary' : ''}`}
            onClick={() => setActiveTab('history')}
          >
            Lịch sử cư trú (US-15)
          </button>
        </div>
      </div>

      {/* ==================== TAB 1: TẠM TRÚ / TẠM VẮNG (US-07) ==================== */}
      {activeTab === 'temporary' && (
        <div>
          {(editLoading || editLoadError || editDetail) && (
            <div className="card">
              <div className="toolbar-row" style={{ marginBottom: 12 }}>
                <h3 style={{ margin: 0 }}>
                  Chi tiết &amp; Cập nhật đăng ký Tạm trú / Tạm vắng
                  {editDetail ? ` #${editDetail.id} (v${editDetail.version})` : ''}
                </h3>
                <button
                  type="button"
                  className="btn btn-sm"
                  onClick={() => {
                    setEditDetail(null);
                    setEditLoadError('');
                    setEditSubmitError('');
                    setEditSubmitSuccess('');
                  }}
                >
                  Đóng
                </button>
              </div>

              {editLoading && <p>Đang tải chi tiết đăng ký...</p>}
              {editLoadError && (
                <div className="alert alert-danger">{editLoadError}</div>
              )}

              {editDetail && (
                <>
                  <div className="doc-meta-grid" style={{ marginBottom: 14 }}>
                    <div>
                      <strong>Cư dân:</strong> {editDetail.residentCode} —{' '}
                      {editDetail.residentFullName} (ID: {editDetail.residentId})
                    </div>
                    <div>
                      <strong>Hộ liên quan:</strong> {editDetail.householdCode} —
                      Căn hộ {editDetail.apartmentCode} (ID:{' '}
                      {editDetail.householdId})
                    </div>
                    <div>
                      <strong>Loại đăng ký:</strong>{' '}
                      <span className="badge badge-info">
                        {formatEventTypeLabel(editDetail.recordType)}
                      </span>
                    </div>
                    <div>
                      <strong>Ngày bắt đầu (chỉ đọc):</strong>{' '}
                      {editDetail.startDate}
                    </div>
                  </div>

                  {editSubmitSuccess && (
                    <div className="alert alert-success">
                      {editSubmitSuccess}
                    </div>
                  )}
                  {editSubmitError && (
                    <div className="alert alert-danger">
                      <div>{editSubmitError}</div>
                      {editConflict && (
                        <div className="btn-row" style={{ marginTop: 8 }}>
                          <button
                            type="button"
                            className="btn btn-sm btn-primary"
                            onClick={() => openEditRegistration(editDetail.id)}
                          >
                            Tải lại bản ghi mới nhất
                          </button>
                        </div>
                      )}
                    </div>
                  )}

                  {canWrite ? (
                    <form onSubmit={handleUpdateTemporary} noValidate>
                      <div className="form-grid">
                        <div className="field">
                          <label htmlFor="edit-end">
                            Ngày kết thúc (để trống = Chưa xác định)
                          </label>
                          <input
                            id="edit-end"
                            type="date"
                            value={editForm.endDate}
                            onChange={(e) =>
                              setEditForm((prev) => ({
                                ...prev,
                                endDate: e.target.value,
                              }))
                            }
                            disabled={editSubmitting}
                          />
                          {editFieldErrors.endDate && (
                            <span className="field-error">
                              {editFieldErrors.endDate}
                            </span>
                          )}
                        </div>

                        <div className="field">
                          <label htmlFor="edit-loc">
                            Địa chỉ liên quan (tối đa 255 ký tự)
                          </label>
                          <input
                            id="edit-loc"
                            type="text"
                            maxLength={255}
                            value={editForm.locationAddress}
                            onChange={(e) =>
                              setEditForm((prev) => ({
                                ...prev,
                                locationAddress: e.target.value,
                              }))
                            }
                            disabled={editSubmitting}
                          />
                          {editFieldErrors.locationAddress && (
                            <span className="field-error">
                              {editFieldErrors.locationAddress}
                            </span>
                          )}
                        </div>

                        <div className="field">
                          <label htmlFor="edit-reason">
                            Lý do (tối đa 255 ký tự)
                          </label>
                          <input
                            id="edit-reason"
                            type="text"
                            maxLength={255}
                            value={editForm.reason}
                            onChange={(e) =>
                              setEditForm((prev) => ({
                                ...prev,
                                reason: e.target.value,
                              }))
                            }
                            disabled={editSubmitting}
                          />
                          {editFieldErrors.reason && (
                            <span className="field-error">
                              {editFieldErrors.reason}
                            </span>
                          )}
                        </div>
                      </div>

                      <div className="btn-row">
                        <button
                          type="submit"
                          className="btn btn-primary"
                          disabled={editSubmitting}
                        >
                          {editSubmitting
                            ? 'Đang lưu cập nhật...'
                            : `Lưu cập nhật (version ${editDetail.version})`}
                        </button>
                      </div>
                    </form>
                  ) : (
                    <div className="alert alert-info" style={{ marginBottom: 0 }}>
                      Tài khoản hiện tại chỉ có quyền đọc (
                      <code>HOUSEHOLD_READ</code>), không có quyền sửa đăng ký (
                      <code>RESIDENT_CHANGE_WRITE</code>).
                    </div>
                  )}
                </>
              )}
            </div>
          )}

          {canWrite ? (
            <div className="card">
              <h3>Tạo đăng ký Tạm trú / Tạm vắng (POST /api/temporary-residences)</h3>
              <p style={{ fontSize: 13, color: '#475569', marginTop: 0 }}>
                Nhập ID cư dân và ID hộ từ dữ liệu hệ thống (seed mẫu: Cư dân{' '}
                <code>1..6</code>, Hộ <code>1, 3, 4</code> — sẽ nối dropdown khi
                backend hoàn thiện danh sách hộ/cư dân).
              </p>

              {tempSubmitSuccess && (
                <div className="alert alert-success">{tempSubmitSuccess}</div>
              )}
              {tempSubmitError && (
                <div className="alert alert-danger">{tempSubmitError}</div>
              )}

              <form onSubmit={handleCreateTemporary} noValidate>
                <div className="form-grid">
                  <div className="field">
                    <label htmlFor="tr-res-id">ID Cư dân *</label>
                    <input
                      id="tr-res-id"
                      type="number"
                      min="1"
                      value={tempForm.residentId}
                      onChange={(e) =>
                        setTempForm((prev) => ({
                          ...prev,
                          residentId: e.target.value,
                        }))
                      }
                      disabled={tempSubmitting}
                    />
                    {tempFieldErrors.residentId && (
                      <span className="field-error">
                        {tempFieldErrors.residentId}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="tr-hh-id">ID Hộ liên quan *</label>
                    <input
                      id="tr-hh-id"
                      type="number"
                      min="1"
                      value={tempForm.householdId}
                      onChange={(e) =>
                        setTempForm((prev) => ({
                          ...prev,
                          householdId: e.target.value,
                        }))
                      }
                      disabled={tempSubmitting}
                    />
                    {tempFieldErrors.householdId && (
                      <span className="field-error">
                        {tempFieldErrors.householdId}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="tr-type">Loại đăng ký *</label>
                    <select
                      id="tr-type"
                      value={tempForm.recordType}
                      onChange={(e) =>
                        setTempForm((prev) => ({
                          ...prev,
                          recordType: e.target.value,
                        }))
                      }
                      disabled={tempSubmitting}
                    >
                      <option value="TEMPORARY_RESIDENCE">
                        Tạm trú (TEMPORARY_RESIDENCE)
                      </option>
                      <option value="TEMPORARY_ABSENCE">
                        Tạm vắng (TEMPORARY_ABSENCE)
                      </option>
                    </select>
                    {tempFieldErrors.recordType && (
                      <span className="field-error">
                        {tempFieldErrors.recordType}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="tr-start">Ngày bắt đầu *</label>
                    <input
                      id="tr-start"
                      type="date"
                      value={tempForm.startDate}
                      onChange={(e) =>
                        setTempForm((prev) => ({
                          ...prev,
                          startDate: e.target.value,
                        }))
                      }
                      disabled={tempSubmitting}
                    />
                    {tempFieldErrors.startDate && (
                      <span className="field-error">
                        {tempFieldErrors.startDate}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="tr-end">Ngày kết thúc (nếu có)</label>
                    <input
                      id="tr-end"
                      type="date"
                      value={tempForm.endDate}
                      onChange={(e) =>
                        setTempForm((prev) => ({
                          ...prev,
                          endDate: e.target.value,
                        }))
                      }
                      disabled={tempSubmitting}
                    />
                    {tempFieldErrors.endDate && (
                      <span className="field-error">
                        {tempFieldErrors.endDate}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="tr-loc">
                      Địa chỉ liên quan (tối đa 255 ký tự)
                    </label>
                    <input
                      id="tr-loc"
                      type="text"
                      maxLength={255}
                      value={tempForm.locationAddress}
                      onChange={(e) =>
                        setTempForm((prev) => ({
                          ...prev,
                          locationAddress: e.target.value,
                        }))
                      }
                      placeholder="Ví dụ: Đà Nẵng"
                      disabled={tempSubmitting}
                    />
                    {tempFieldErrors.locationAddress && (
                      <span className="field-error">
                        {tempFieldErrors.locationAddress}
                      </span>
                    )}
                  </div>
                </div>

                <div className="field">
                  <label htmlFor="tr-reason">Lý do (tối đa 255 ký tự)</label>
                  <input
                    id="tr-reason"
                    type="text"
                    maxLength={255}
                    value={tempForm.reason}
                    onChange={(e) =>
                      setTempForm((prev) => ({
                        ...prev,
                        reason: e.target.value,
                      }))
                    }
                    placeholder="Ví dụ: Đi công tác ngắn ngày"
                    disabled={tempSubmitting}
                  />
                  {tempFieldErrors.reason && (
                    <span className="field-error">
                      {tempFieldErrors.reason}
                    </span>
                  )}
                </div>

                <div className="btn-row">
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={tempSubmitting}
                  >
                    {tempSubmitting ? 'Đang lưu...' : 'Tạo đăng ký'}
                  </button>
                </div>
              </form>
            </div>
          ) : (
            <div className="alert alert-info">
              Tài khoản hiện tại chỉ có quyền tra cứu (
              <code>HOUSEHOLD_READ</code>), không có quyền ghi biến động (
              <code>RESIDENT_CHANGE_WRITE</code>), nên biểu mẫu tạo mới được ẩn.
            </div>
          )}

          <div className="card">
            <h3>Danh sách Tạm trú / Tạm vắng (GET /api/temporary-residences)</h3>

            <form
              className="form-grid"
              onSubmit={(e) => {
                e.preventDefault();
                setTempFilters({
                  ...tempFilterInputs,
                  page: 0,
                  size: 10,
                });
              }}
            >
              <div className="field">
                <label htmlFor="tf-res">ID Cư dân</label>
                <input
                  id="tf-res"
                  type="number"
                  min="1"
                  value={tempFilterInputs.residentId}
                  onChange={(e) =>
                    setTempFilterInputs((prev) => ({
                      ...prev,
                      residentId: e.target.value,
                    }))
                  }
                  placeholder="Tất cả"
                />
              </div>
              <div className="field">
                <label htmlFor="tf-hh">ID Hộ</label>
                <input
                  id="tf-hh"
                  type="number"
                  min="1"
                  value={tempFilterInputs.householdId}
                  onChange={(e) =>
                    setTempFilterInputs((prev) => ({
                      ...prev,
                      householdId: e.target.value,
                    }))
                  }
                  placeholder="Tất cả"
                />
              </div>
              <div className="field">
                <label htmlFor="tf-type">Loại đăng ký</label>
                <select
                  id="tf-type"
                  value={tempFilterInputs.recordType}
                  onChange={(e) =>
                    setTempFilterInputs((prev) => ({
                      ...prev,
                      recordType: e.target.value,
                    }))
                  }
                >
                  <option value="">Tất cả</option>
                  <option value="TEMPORARY_RESIDENCE">Tạm trú</option>
                  <option value="TEMPORARY_ABSENCE">Tạm vắng</option>
                </select>
              </div>
              <div className="field">
                <label htmlFor="tf-from">Từ ngày</label>
                <input
                  id="tf-from"
                  type="date"
                  value={tempFilterInputs.fromDate}
                  onChange={(e) =>
                    setTempFilterInputs((prev) => ({
                      ...prev,
                      fromDate: e.target.value,
                    }))
                  }
                />
              </div>
              <div className="field">
                <label htmlFor="tf-to">Đến ngày</label>
                <input
                  id="tf-to"
                  type="date"
                  value={tempFilterInputs.toDate}
                  onChange={(e) =>
                    setTempFilterInputs((prev) => ({
                      ...prev,
                      toDate: e.target.value,
                    }))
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
                        residentId: '',
                        householdId: '',
                        recordType: '',
                        fromDate: '',
                        toDate: '',
                      };
                      setTempFilterInputs(empty);
                      setTempFilters({ ...empty, page: 0, size: 10 });
                    }}
                  >
                    Đặt lại
                  </button>
                </div>
              </div>
            </form>

            {tempError && (
              <div className="alert alert-danger">
                <div>{tempError}</div>
                <div className="btn-row" style={{ marginTop: 8 }}>
                  <button
                    type="button"
                    className="btn btn-sm btn-primary"
                    onClick={loadTemporaryList}
                  >
                    Thử lại
                  </button>
                </div>
              </div>
            )}

            {tempLoading ? (
              <p style={{ color: '#475569' }}>
                Đang tải danh sách tạm trú/tạm vắng...
              </p>
            ) : tempPageData.items.length === 0 ? (
              <div className="alert alert-warn" style={{ marginBottom: 0 }}>
                Chưa có bản ghi tạm trú/tạm vắng nào khớp điều kiện lọc.
              </div>
            ) : (
              <>
                <div className="table-responsive">
                  <table>
                    <thead>
                      <tr>
                        <th>ID</th>
                        <th>Cư dân</th>
                        <th>Hộ / Căn hộ</th>
                        <th>Loại</th>
                        <th>Bắt đầu</th>
                        <th>Kết thúc</th>
                        <th>Địa chỉ / Lý do</th>
                        <th>Thao tác</th>
                      </tr>
                    </thead>
                    <tbody>
                      {tempPageData.items.map((item) => (
                        <tr key={item.id}>
                          <td>#{item.id}</td>
                          <td>
                            <code>{item.residentCode}</code> —{' '}
                            {item.residentFullName}
                          </td>
                          <td>
                            <code>{item.householdCode}</code> (
                            {item.apartmentCode})
                          </td>
                          <td>
                            <span className="badge badge-info">
                              {formatEventTypeLabel(item.recordType)}
                            </span>
                          </td>
                          <td>{item.startDate}</td>
                          <td>{item.endDate || 'Chưa xác định'}</td>
                          <td>
                            {item.locationAddress || '—'}
                            {item.reason ? ` • ${item.reason}` : ''}
                          </td>
                          <td>
                            <button
                              type="button"
                              className="btn btn-sm"
                              onClick={() => openEditRegistration(item.id)}
                            >
                              {canWrite ? 'Chi tiết / Sửa' : 'Xem chi tiết'}
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div className="pagination-row">
                  <span style={{ fontSize: 13, color: '#475569' }}>
                    Tổng: <strong>{tempPageData.totalElements}</strong> bản ghi —
                    Trang {tempPageData.page + 1}/
                    {Math.max(tempPageData.totalPages, 1)}
                  </span>
                  <div className="btn-row">
                    <button
                      type="button"
                      className="btn btn-sm"
                      disabled={tempPageData.page <= 0 || tempLoading}
                      onClick={() =>
                        setTempFilters((prev) => ({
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
                        tempPageData.page + 1 >= tempPageData.totalPages ||
                        tempLoading
                      }
                      onClick={() =>
                        setTempFilters((prev) => ({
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

      {/* ==================== TAB 2: CHUYỂN ĐẾN / CHUYỂN ĐI (US-06) ==================== */}
      {activeTab === 'movements' && (
        <div>
          {!canWrite ? (
            <div className="alert alert-info">
              Tài khoản hiện tại không có quyền ghi biến động cư trú (
              <code>RESIDENT_CHANGE_WRITE</code>), nên không thể ghi nhận chuyển
              đến hoặc chuyển đi.
            </div>
          ) : (
            <div className="card">
              <h3>
                Ghi nhận Chuyển đến / Chuyển đi (US-06 —{' '}
                <code>
                  POST /api/residents/{'{residentId}'}/
                  {moveMode === 'move-in' ? 'move-ins' : 'move-outs'}
                </code>
                )
              </h3>

              <div className="btn-row" style={{ marginBottom: 14 }}>
                <button
                  type="button"
                  className={`btn ${moveMode === 'move-in' ? 'btn-primary' : ''}`}
                  onClick={() => {
                    setMoveMode('move-in');
                    setMoveFieldErrors({});
                    setMoveSubmitError('');
                    setMoveSubmitSuccess('');
                  }}
                >
                  Chuyển đến (MOVE_IN)
                </button>
                <button
                  type="button"
                  className={`btn ${moveMode === 'move-out' ? 'btn-primary' : ''}`}
                  onClick={() => {
                    setMoveMode('move-out');
                    setMoveFieldErrors({});
                    setMoveSubmitError('');
                    setMoveSubmitSuccess('');
                  }}
                >
                  Chuyển đi (MOVE_OUT)
                </button>
              </div>

              <p style={{ fontSize: 13, color: '#475569', marginTop: 0 }}>
                Ngày hiệu lực dùng định dạng <code>YYYY-MM-DD</code>, không ở
                tương lai. Chuyển đi phải có ngày lớn hơn ngày chuyển đến của
                cùng lượt cư trú; rời hộ cũ rồi đến hộ mới có thể thực hiện cùng
                ngày bằng 2 thao tác độc lập.
              </p>

              {moveSubmitSuccess && (
                <div className="alert alert-success">
                  <div>{moveSubmitSuccess}</div>
                  {lastMovedResidentId && (
                    <div className="btn-row" style={{ marginTop: 8 }}>
                      <button
                        type="button"
                        className="btn btn-sm"
                        onClick={() => {
                          setHistoryScope('resident');
                          setHistoryTargetInput(lastMovedResidentId);
                          setHistoryQuery({
                            scope: 'resident',
                            targetId: lastMovedResidentId,
                            eventType: '',
                            fromDate: '',
                            toDate: '',
                            page: 0,
                            size: 10,
                          });
                          setActiveTab('history');
                        }}
                      >
                        Xem lịch sử cư dân #{lastMovedResidentId}
                      </button>
                    </div>
                  )}
                </div>
              )}
              {moveSubmitError && (
                <div className="alert alert-danger">{moveSubmitError}</div>
              )}

              <form onSubmit={handleRecordMovement} noValidate>
                <div className="form-grid">
                  <div className="field">
                    <label htmlFor="mv-res-id">ID Cư dân *</label>
                    <input
                      id="mv-res-id"
                      type="number"
                      min="1"
                      value={moveForm.residentId}
                      onChange={(e) =>
                        setMoveForm((prev) => ({
                          ...prev,
                          residentId: e.target.value,
                        }))
                      }
                      disabled={moveSubmitting}
                    />
                    {moveFieldErrors.residentId && (
                      <span className="field-error">
                        {moveFieldErrors.residentId}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="mv-hh-id">
                      {moveMode === 'move-in'
                        ? 'ID Hộ chuyển đến *'
                        : 'ID Hộ hiện tại cần rời đi *'}
                    </label>
                    <input
                      id="mv-hh-id"
                      type="number"
                      min="1"
                      value={moveForm.householdId}
                      onChange={(e) =>
                        setMoveForm((prev) => ({
                          ...prev,
                          householdId: e.target.value,
                        }))
                      }
                      disabled={moveSubmitting}
                    />
                    {moveFieldErrors.householdId && (
                      <span className="field-error">
                        {moveFieldErrors.householdId}
                      </span>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="mv-date">Ngày hiệu lực *</label>
                    <input
                      id="mv-date"
                      type="date"
                      value={moveForm.effectiveDate}
                      onChange={(e) =>
                        setMoveForm((prev) => ({
                          ...prev,
                          effectiveDate: e.target.value,
                        }))
                      }
                      disabled={moveSubmitting}
                    />
                    {moveFieldErrors.effectiveDate && (
                      <span className="field-error">
                        {moveFieldErrors.effectiveDate}
                      </span>
                    )}
                  </div>

                  {moveMode === 'move-in' && (
                    <div className="field">
                      <label htmlFor="mv-rel">Quan hệ với chủ hộ *</label>
                      <select
                        id="mv-rel"
                        value={moveForm.relationshipToHead}
                        onChange={(e) =>
                          setMoveForm((prev) => ({
                            ...prev,
                            relationshipToHead: e.target.value,
                          }))
                        }
                        disabled={moveSubmitting}
                      >
                        {RELATIONSHIP_OPTIONS.map((opt) => (
                          <option key={opt.value} value={opt.value}>
                            {opt.label}
                          </option>
                        ))}
                      </select>
                      {moveFieldErrors.relationshipToHead && (
                        <span className="field-error">
                          {moveFieldErrors.relationshipToHead}
                        </span>
                      )}
                    </div>
                  )}
                </div>

                <div className="field">
                  <label htmlFor="mv-note">Ghi chú (tối đa 255 ký tự)</label>
                  <input
                    id="mv-note"
                    type="text"
                    maxLength={255}
                    value={moveForm.note}
                    onChange={(e) =>
                      setMoveForm((prev) => ({ ...prev, note: e.target.value }))
                    }
                    placeholder={
                      moveMode === 'move-in'
                        ? 'Ví dụ: Chuyển đến sinh sống cùng gia đình'
                        : 'Ví dụ: Chuyển công tác hoặc chuyển sang hộ khác'
                    }
                    disabled={moveSubmitting}
                  />
                  {moveFieldErrors.note && (
                    <span className="field-error">{moveFieldErrors.note}</span>
                  )}
                </div>

                <div className="btn-row">
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={moveSubmitting}
                  >
                    {moveSubmitting
                      ? 'Đang ghi nhận...'
                      : moveMode === 'move-in'
                        ? 'Ghi nhận chuyển đến'
                        : 'Ghi nhận chuyển đi'}
                  </button>
                </div>
              </form>
            </div>
          )}
        </div>
      )}

      {/* ==================== TAB 3: LỊCH SỬ BIẾN ĐỘNG CƯ TRÚ (US-15) ==================== */}
      {activeTab === 'history' && (
        <div className="card">
          <h3>
            Lịch sử biến động cư trú (US-15 —{' '}
            <code>
              GET /api/{historyQuery.scope === 'resident' ? 'residents' : 'households'}/
              {historyQuery.targetId}/residence-history
            </code>
            )
          </h3>

          <form
            className="form-grid"
            onSubmit={(e) => {
              e.preventDefault();
              if (!isPositiveIntString(historyTargetInput)) {
                setHistoryError('Vui lòng nhập ID hợp lệ (số nguyên > 0).');
                return;
              }
              setHistoryQuery({
                scope: historyScope,
                targetId: historyTargetInput.trim(),
                eventType: historyFilterInputs.eventType,
                fromDate: historyFilterInputs.fromDate,
                toDate: historyFilterInputs.toDate,
                page: 0,
                size: 10,
              });
            }}
          >
            <div className="field">
              <label htmlFor="hist-scope">Tra cứu theo</label>
              <select
                id="hist-scope"
                value={historyScope}
                onChange={(e) => setHistoryScope(e.target.value)}
              >
                <option value="household">Hộ gia đình</option>
                <option value="resident">Cư dân</option>
              </select>
            </div>

            <div className="field">
              <label htmlFor="hist-target">
                {historyScope === 'resident' ? 'ID Cư dân *' : 'ID Hộ *'}
              </label>
              <input
                id="hist-target"
                type="number"
                min="1"
                value={historyTargetInput}
                onChange={(e) => setHistoryTargetInput(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="hist-type">Loại biến động</label>
              <select
                id="hist-type"
                value={historyFilterInputs.eventType}
                onChange={(e) =>
                  setHistoryFilterInputs((prev) => ({
                    ...prev,
                    eventType: e.target.value,
                  }))
                }
              >
                <option value="">Tất cả</option>
                <option value="MOVE_IN">Chuyển đến (MOVE_IN)</option>
                <option value="MOVE_OUT">Chuyển đi (MOVE_OUT)</option>
                <option value="TEMPORARY_RESIDENCE">
                  Tạm trú (TEMPORARY_RESIDENCE)
                </option>
                <option value="TEMPORARY_ABSENCE">
                  Tạm vắng (TEMPORARY_ABSENCE)
                </option>
              </select>
            </div>

            <div className="field">
              <label htmlFor="hist-from">Từ ngày</label>
              <input
                id="hist-from"
                type="date"
                value={historyFilterInputs.fromDate}
                onChange={(e) =>
                  setHistoryFilterInputs((prev) => ({
                    ...prev,
                    fromDate: e.target.value,
                  }))
                }
              />
            </div>

            <div className="field">
              <label htmlFor="hist-to">Đến ngày</label>
              <input
                id="hist-to"
                type="date"
                value={historyFilterInputs.toDate}
                onChange={(e) =>
                  setHistoryFilterInputs((prev) => ({
                    ...prev,
                    toDate: e.target.value,
                  }))
                }
              />
            </div>

            <div className="field" style={{ justifyContent: 'flex-end' }}>
              <div className="btn-row">
                <button type="submit" className="btn btn-primary">
                  Tra cứu
                </button>
                <button
                  type="button"
                  className="btn"
                  onClick={() => {
                    setHistoryFilterInputs({
                      eventType: '',
                      fromDate: '',
                      toDate: '',
                    });
                    setHistoryQuery((prev) => ({
                      ...prev,
                      eventType: '',
                      fromDate: '',
                      toDate: '',
                      page: 0,
                    }));
                  }}
                >
                  Đặt lại
                </button>
              </div>
            </div>
          </form>

          {historyError && (
            <div className="alert alert-danger">
              <div>{historyError}</div>
              <div className="btn-row" style={{ marginTop: 8 }}>
                <button
                  type="button"
                  className="btn btn-sm btn-primary"
                  onClick={loadHistory}
                >
                  Thử lại
                </button>
              </div>
            </div>
          )}

          {historyLoading ? (
            <p style={{ color: '#475569' }}>Đang tải lịch sử cư trú...</p>
          ) : historyPageData.items.length === 0 ? (
            <div className="alert alert-warn" style={{ marginBottom: 0 }}>
              Không tìm thấy sự kiện biến động cư trú nào phù hợp.
            </div>
          ) : (
            <>
              <div className="table-responsive">
                <table>
                  <thead>
                    <tr>
                      <th>Mã CD</th>
                      <th>Họ và tên</th>
                      <th>Hộ liên quan</th>
                      <th>Loại biến động</th>
                      <th>Ngày hiệu lực / Bắt đầu</th>
                      <th>Ngày kết thúc</th>
                      <th>Thao tác</th>
                    </tr>
                  </thead>
                  <tbody>
                    {historyPageData.items.map((ev) => (
                      <tr key={`${ev.eventType}-${ev.eventId}`}>
                        <td>
                          <code>{ev.residentCode}</code>
                        </td>
                        <td>{ev.fullName}</td>
                        <td>
                          <code>{ev.householdCode}</code>
                        </td>
                        <td>
                          <span
                            className={`badge ${
                              TEMPORARY_EVENT_TYPES.has(ev.eventType)
                                ? 'badge-info'
                                : 'badge-success'
                            }`}
                          >
                            {formatEventTypeLabel(ev.eventType)}
                          </span>
                        </td>
                        <td>{ev.effectiveDate}</td>
                        <td>{formatHistoryEndDate(ev.eventType, ev.endDate)}</td>
                        <td>
                          {TEMPORARY_EVENT_TYPES.has(ev.eventType) ? (
                            <button
                              type="button"
                              className="btn btn-sm"
                              onClick={() => openEditRegistration(ev.eventId)}
                            >
                              {canWrite ? 'Sửa đăng ký' : 'Chi tiết'}
                            </button>
                          ) : (
                            '—'
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="pagination-row">
                <span style={{ fontSize: 13, color: '#475569' }}>
                  Tổng: <strong>{historyPageData.totalElements}</strong> sự kiện
                  — Trang {historyPageData.page + 1}/
                  {Math.max(historyPageData.totalPages, 1)}
                </span>
                <div className="btn-row">
                  <button
                    type="button"
                    className="btn btn-sm"
                    disabled={historyPageData.page <= 0 || historyLoading}
                    onClick={() =>
                      setHistoryQuery((prev) => ({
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
                      historyPageData.page + 1 >= historyPageData.totalPages ||
                      historyLoading
                    }
                    onClick={() =>
                      setHistoryQuery((prev) => ({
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
      )}
    </div>
  );
}
