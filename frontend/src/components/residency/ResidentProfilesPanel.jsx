import { useCallback, useEffect, useRef, useState } from 'react';
import {
  createResident,
  fetchResidentDetail,
  fetchResidents,
  updateResident,
} from '../../api/residentApi';
import { useAuth } from '../../context/AuthContext';
import { HouseholdSelect } from '../EntitySelectors';

const RELATIONSHIP_OPTIONS = [
  { value: 'CHU_HO', label: 'Chủ hộ (CHU_HO)' },
  { value: 'VO_CHONG', label: 'Vợ / Chồng (VO_CHONG)' },
  { value: 'CON', label: 'Con (CON)' },
  { value: 'CHA_ME', label: 'Cha / Mẹ (CHA_ME)' },
  { value: 'ANH_CHI_EM', label: 'Anh / Chị / Em (ANH_CHI_EM)' },
  { value: 'KHAC', label: 'Khác (KHAC)' },
];

function formatRelation(rel) {
  const found = RELATIONSHIP_OPTIONS.find((x) => x.value === rel);
  return found ? found.label : rel || '—';
}

export default function ResidentProfilesPanel({ onOpenHistoryForResident }) {
  const { hasAnyPermission } = useAuth();
  const canRead = hasAnyPermission(['HOUSEHOLD_READ']);
  const canWrite = hasAnyPermission(['HOUSEHOLD_WRITE']);

  // --- Danh sách cư dân (GET /api/residents) ---
  const [filterInputs, setFilterInputs] = useState({
    keyword: '',
    householdId: '',
  });
  const [filters, setFilters] = useState({
    keyword: '',
    householdId: '',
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

  // --- Chi tiết cư dân (GET /api/residents/{id}) ---
  const [detail, setDetail] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  // --- Form tạo / sửa cư dân (POST /api/residents, PUT /api/residents/{id}) ---
  const [editingResident, setEditingResident] = useState(null);
  const [form, setForm] = useState({
    residentCode: '',
    fullName: '',
    householdId: '',
    relationshipToHead: '',
    moveInDate: '',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitSuccess, setSubmitSuccess] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadResidents = useCallback(async () => {
    if (!canRead) return;
    if (abortRef.current) abortRef.current.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setError('');
    try {
      const { data } = await fetchResidents(filters, {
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
      setPageData({
        items: [],
        page: 0,
        size: filters.size,
        totalElements: 0,
        totalPages: 0,
      });
      setError(err?.message || 'Không thể tải danh sách cư dân từ backend.');
    } finally {
      if (!controller.signal.aborted) setLoading(false);
    }
  }, [canRead, filters]);

  useEffect(() => {
    loadResidents();
    return () => {
      if (abortRef.current) abortRef.current.abort();
    };
  }, [loadResidents]);

  async function handleViewDetail(residentId) {
    setDetailLoading(true);
    setDetailError('');
    try {
      const { data } = await fetchResidentDetail(residentId);
      setDetail(data);
    } catch (err) {
      setDetail(null);
      setDetailError(err?.message || 'Không thể tải chi tiết cư dân.');
    } finally {
      setDetailLoading(false);
    }
  }

  function startEdit(res) {
    setEditingResident(res);
    setForm({
      residentCode: res.residentCode || '',
      fullName: res.fullName || '',
      householdId: res.householdId ? String(res.householdId) : '',
      relationshipToHead: res.relationshipToHead || '',
      moveInDate: '',
    });
    setFieldErrors({});
    setSubmitError('');
    setSubmitSuccess('');
  }

  function resetForm() {
    setEditingResident(null);
    setForm({
      residentCode: '',
      fullName: '',
      householdId: '',
      relationshipToHead: '',
      moveInDate: '',
    });
    setFieldErrors({});
    setSubmitError('');
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setSubmitError('');
    setSubmitSuccess('');

    const errors = {};
    if (!editingResident) {
      if (!form.residentCode.trim()) {
        errors.residentCode = 'Mã cư dân không được để trống.';
      } else if (form.residentCode.trim().length > 30) {
        errors.residentCode = 'Mã cư dân không được vượt quá 30 ký tự.';
      }
      if (form.householdId && !form.relationshipToHead) {
        errors.relationshipToHead =
          'Khi gán hộ cư trú chính, cần chọn quan hệ với chủ hộ.';
      }
    }
    if (!form.fullName.trim()) {
      errors.fullName = 'Họ và tên không được để trống.';
    } else if (form.fullName.trim().length > 120) {
      errors.fullName = 'Họ và tên không được vượt quá 120 ký tự.';
    }

    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setSubmitError('Vui lòng kiểm tra thông tin hồ sơ cư dân.');
      return;
    }

    setSubmitting(true);
    try {
      if (editingResident) {
        const payload = { fullName: form.fullName };
        if (editingResident.householdId && form.relationshipToHead) {
          payload.relationshipToHead = form.relationshipToHead;
        }
        const { data } = await updateResident(editingResident.id, payload);
        setSubmitSuccess(
          `Đã cập nhật hồ sơ cư dân ${data?.residentCode} — ${data?.fullName}.`
        );
        resetForm();
        if (detail?.id === editingResident.id) {
          handleViewDetail(editingResident.id);
        }
      } else {
        const { data } = await createResident(form);
        setSubmitSuccess(
          `Đã tạo hồ sơ cư dân ${data?.residentCode} — ${data?.fullName}${
            data?.householdCode ? ` (thuộc ${data.householdCode})` : ' (chưa gán hộ chính)'
          }.`
        );
        resetForm();
      }
      setFilters((p) => ({ ...p, page: 0 }));
      await loadResidents();
    } catch (err) {
      setFieldErrors(err?.fieldErrors || {});
      setSubmitError(err?.message || 'Lưu hồ sơ cư dân không thành công.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div>
      {canWrite ? (
        <div className="card">
          <div className="toolbar-row" style={{ marginBottom: 12 }}>
            <h3 style={{ margin: 0 }}>
              {editingResident
                ? `Cập nhật cư dân ${editingResident.residentCode} (PUT /api/residents/${editingResident.id})`
                : 'Tạo hồ sơ cư dân mới (POST /api/residents)'}
            </h3>
            {editingResident && (
              <button
                type="button"
                className="btn btn-sm"
                onClick={resetForm}
                disabled={submitting}
              >
                Hủy sửa / Tạo mới
              </button>
            )}
          </div>

          {!editingResident && (
            <p style={{ fontSize: 13, color: '#475569', marginTop: 0 }}>
              Có thể để trống Hộ gia đình để tạo hồ sơ nhân thân chưa có hộ cư
              trú chính (phục vụ đăng ký Tạm trú US-07).
            </p>
          )}

          {submitSuccess && (
            <div className="alert alert-success">{submitSuccess}</div>
          )}
          {submitError && (
            <div className="alert alert-danger">{submitError}</div>
          )}

          <form onSubmit={handleSubmit} noValidate>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="res-code">Mã cư dân *</label>
                <input
                  id="res-code"
                  type="text"
                  maxLength={30}
                  value={form.residentCode}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, residentCode: e.target.value }))
                  }
                  placeholder="Ví dụ: CD007"
                  disabled={submitting || Boolean(editingResident)}
                />
                {fieldErrors.residentCode && (
                  <span className="field-error">
                    {fieldErrors.residentCode}
                  </span>
                )}
              </div>

              <div className="field">
                <label htmlFor="res-name">Họ và tên *</label>
                <input
                  id="res-name"
                  type="text"
                  maxLength={120}
                  value={form.fullName}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, fullName: e.target.value }))
                  }
                  placeholder="Ví dụ: Nguyễn Minh Quân"
                  disabled={submitting}
                />
                {fieldErrors.fullName && (
                  <span className="field-error">{fieldErrors.fullName}</span>
                )}
              </div>

              {!editingResident && (
                <HouseholdSelect
                  id="res-hh"
                  label="Hộ cư trú chính (tùy chọn)"
                  status="DANG_HOAT_DONG"
                  value={form.householdId}
                  onChange={(val) =>
                    setForm((p) => ({
                      ...p,
                      householdId: val,
                      relationshipToHead: val ? p.relationshipToHead || 'CON' : '',
                    }))
                  }
                  placeholderText="-- Chưa gán hộ cư trú chính --"
                  disabled={submitting}
                  error={fieldErrors.householdId}
                />
              )}

              {(editingResident ? Boolean(editingResident.householdId) : Boolean(form.householdId)) && (
                <div className="field">
                  <label htmlFor="res-rel">Quan hệ với chủ hộ *</label>
                  <select
                    id="res-rel"
                    value={form.relationshipToHead}
                    onChange={(e) =>
                      setForm((p) => ({
                        ...p,
                        relationshipToHead: e.target.value,
                      }))
                    }
                    disabled={submitting}
                  >
                    <option value="">-- Chọn quan hệ --</option>
                    {RELATIONSHIP_OPTIONS.map((opt) => (
                      <option key={opt.value} value={opt.value}>
                        {opt.label}
                      </option>
                    ))}
                  </select>
                  {fieldErrors.relationshipToHead && (
                    <span className="field-error">
                      {fieldErrors.relationshipToHead}
                    </span>
                  )}
                </div>
              )}

              {!editingResident && Boolean(form.householdId) && (
                <div className="field">
                  <label htmlFor="res-movein">
                    Ngày chuyển đến ban đầu (tùy chọn)
                  </label>
                  <input
                    id="res-movein"
                    type="date"
                    value={form.moveInDate}
                    onChange={(e) =>
                      setForm((p) => ({ ...p, moveInDate: e.target.value }))
                    }
                    disabled={submitting}
                  />
                  {fieldErrors.moveInDate && (
                    <span className="field-error">
                      {fieldErrors.moveInDate}
                    </span>
                  )}
                </div>
              )}
            </div>

            <div className="btn-row">
              <button
                type="submit"
                className="btn btn-primary"
                disabled={submitting}
              >
                {submitting
                  ? 'Đang lưu...'
                  : editingResident
                    ? 'Lưu cập nhật cư dân'
                    : 'Tạo hồ sơ cư dân'}
              </button>
            </div>
          </form>
        </div>
      ) : (
        <div className="alert alert-info">
          Tài khoản hiện tại chỉ có quyền tra cứu (<code>HOUSEHOLD_READ</code>),
          không có quyền tạo/sửa cư dân (<code>HOUSEHOLD_WRITE</code>).
        </div>
      )}

      {(detailLoading || detailError || detail) && (
        <div className="card">
          <div className="toolbar-row" style={{ marginBottom: 12 }}>
            <h3 style={{ margin: 0 }}>
              Chi tiết cư dân{' '}
              {detail ? `${detail.residentCode} — ${detail.fullName}` : ''}
            </h3>
            <button
              type="button"
              className="btn btn-sm"
              onClick={() => {
                setDetail(null);
                setDetailError('');
              }}
            >
              Đóng
            </button>
          </div>
          {detailLoading && <p>Đang tải chi tiết cư dân...</p>}
          {detailError && (
            <div className="alert alert-danger">{detailError}</div>
          )}
          {detail && (
            <div className="doc-meta-grid">
              <div>
                <strong>Mã cư dân:</strong> {detail.residentCode}
              </div>
              <div>
                <strong>Họ và tên:</strong> {detail.fullName}
              </div>
              <div>
                <strong>Hộ hiện tại:</strong>{' '}
                {detail.household
                  ? `${detail.household.householdCode} (Căn hộ ${detail.household.apartmentCode})`
                  : 'Chưa có hộ cư trú chính'}
              </div>
              <div>
                <strong>Quan hệ với chủ hộ:</strong>{' '}
                {formatRelation(detail.relationshipToHead)}
              </div>
            </div>
          )}
        </div>
      )}

      <div className="card">
        <h3>Danh sách cư dân (GET /api/residents)</h3>

        <form
          className="form-grid"
          onSubmit={(e) => {
            e.preventDefault();
            setFilters({ ...filterInputs, page: 0, size: 10 });
          }}
        >
          <div className="field">
            <label htmlFor="rf-kw">Tìm theo mã cư dân hoặc họ tên</label>
            <input
              id="rf-kw"
              type="text"
              value={filterInputs.keyword}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, keyword: e.target.value }))
              }
              placeholder="Ví dụ: CD001, Nguyễn Văn An"
            />
          </div>

          <HouseholdSelect
            id="rf-hh-sel"
            label="Lọc theo hộ gia đình"
            value={filterInputs.householdId}
            onChange={(val) =>
              setFilterInputs((p) => ({ ...p, householdId: val }))
            }
            placeholderText="-- Tất cả hộ gia đình --"
          />

          <div className="field" style={{ justifyContent: 'flex-end' }}>
            <div className="btn-row">
              <button type="submit" className="btn btn-primary">
                Tìm kiếm
              </button>
              <button
                type="button"
                className="btn"
                onClick={() => {
                  const empty = { keyword: '', householdId: '' };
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
                onClick={loadResidents}
              >
                Thử lại
              </button>
            </div>
          </div>
        )}

        {loading ? (
          <p style={{ color: '#475569' }}>Đang tải danh sách cư dân...</p>
        ) : pageData.items.length === 0 ? (
          <div className="alert alert-warn" style={{ marginBottom: 0 }}>
            Không tìm thấy cư dân nào phù hợp.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table>
                <thead>
                  <tr>
                    <th>Mã CD</th>
                    <th>Họ và tên</th>
                    <th>Hộ hiện tại</th>
                    <th>Quan hệ</th>
                    <th>Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {pageData.items.map((r) => (
                    <tr key={r.id}>
                      <td>
                        <code>{r.residentCode}</code>
                      </td>
                      <td>{r.fullName}</td>
                      <td>
                        {r.householdCode ? (
                          <code>{r.householdCode}</code>
                        ) : (
                          'Chưa có hộ'
                        )}
                      </td>
                      <td>{formatRelation(r.relationshipToHead)}</td>
                      <td>
                        <div className="btn-row">
                          <button
                            type="button"
                            className="btn btn-sm"
                            onClick={() => handleViewDetail(r.id)}
                          >
                            Chi tiết
                          </button>
                          {canWrite && (
                            <button
                              type="button"
                              className="btn btn-sm"
                              onClick={() => startEdit(r)}
                            >
                              Sửa
                            </button>
                          )}
                          {onOpenHistoryForResident && (
                            <button
                              type="button"
                              className="btn btn-sm"
                              onClick={() => onOpenHistoryForResident(r.id)}
                            >
                              Lịch sử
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
                Tổng: <strong>{pageData.totalElements}</strong> cư dân — Trang{' '}
                {pageData.page + 1}/{Math.max(pageData.totalPages, 1)}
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
