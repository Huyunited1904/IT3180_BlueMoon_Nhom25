import { useCallback, useEffect, useRef, useState } from 'react';
import {
  createHousehold,
  fetchHouseholdDetail,
  fetchHouseholds,
  updateHousehold,
} from '../api/householdApi';
import { useAuth } from '../context/AuthContext';

const areaFormatter = new Intl.NumberFormat('vi-VN', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
});

function formatArea(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) {
    return '—';
  }
  return `${areaFormatter.format(Number(value))} m²`;
}

function formatRelation(rel) {
  switch (rel) {
    case 'CHU_HO':
      return 'Chủ hộ';
    case 'VO_CHONG':
      return 'Vợ / Chồng';
    case 'CON':
      return 'Con';
    case 'CHA_ME':
      return 'Cha / Mẹ';
    case 'ANH_CHI_EM':
      return 'Anh / Chị / Em';
    case 'KHAC':
      return 'Khác';
    default:
      return rel || '—';
  }
}

export default function HouseholdsPage() {
  const { hasAnyPermission, isMockAuth } = useAuth();
  const canRead = hasAnyPermission(['HOUSEHOLD_READ']);
  const canWrite = hasAnyPermission(['HOUSEHOLD_WRITE']);

  // --- Bộ lọc & danh sách hộ gia đình (GET /api/households) ---
  const [filterInputs, setFilterInputs] = useState({
    keyword: '',
    apartmentCode: '',
    status: '',
  });
  const [filters, setFilters] = useState({
    keyword: '',
    apartmentCode: '',
    status: '',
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

  // --- Chi tiết hộ & danh sách thành viên (GET /api/households/{id}) ---
  const [detail, setDetail] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  // --- Form Tạo / Cập nhật hộ (POST /api/households, PUT /api/households/{id}) ---
  const [editingHousehold, setEditingHousehold] = useState(null);
  const [form, setForm] = useState({
    householdCode: '',
    apartmentCode: '',
    contactPhone: '',
    area: '',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitSuccess, setSubmitSuccess] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadHouseholds = useCallback(async () => {
    if (!canRead) return;
    if (abortRef.current) abortRef.current.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setError('');
    try {
      const { data } = await fetchHouseholds(filters, {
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
      setError(
        err?.message || 'Không thể tải danh sách hộ gia đình từ backend.'
      );
    } finally {
      if (!controller.signal.aborted) setLoading(false);
    }
  }, [canRead, filters]);

  useEffect(() => {
    loadHouseholds();
    return () => {
      if (abortRef.current) abortRef.current.abort();
    };
  }, [loadHouseholds]);

  async function handleViewDetail(householdId) {
    setDetailLoading(true);
    setDetailError('');
    try {
      const { data } = await fetchHouseholdDetail(householdId);
      setDetail(data);
    } catch (err) {
      setDetail(null);
      setDetailError(err?.message || 'Không thể tải chi tiết hộ gia đình.');
    } finally {
      setDetailLoading(false);
    }
  }

  function startEdit(item) {
    setEditingHousehold(item);
    setForm({
      householdCode: item.householdCode || '',
      apartmentCode: item.apartmentCode || '',
      contactPhone: item.contactPhone || '',
      area: item.area !== null && item.area !== undefined ? String(item.area) : '',
    });
    setFieldErrors({});
    setSubmitError('');
    setSubmitSuccess('');
  }

  function resetFormToCreate() {
    setEditingHousehold(null);
    setForm({
      householdCode: '',
      apartmentCode: '',
      contactPhone: '',
      area: '',
    });
    setFieldErrors({});
    setSubmitError('');
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setSubmitError('');
    setSubmitSuccess('');

    const errors = {};
    if (!editingHousehold) {
      if (!form.householdCode.trim()) {
        errors.householdCode = 'Mã hộ không được để trống.';
      } else if (form.householdCode.trim().length > 30) {
        errors.householdCode = 'Mã hộ không được vượt quá 30 ký tự.';
      }
    }
    if (!form.apartmentCode.trim()) {
      errors.apartmentCode = 'Mã căn hộ không được để trống.';
    } else if (form.apartmentCode.trim().length > 30) {
      errors.apartmentCode = 'Mã căn hộ không được vượt quá 30 ký tự.';
    }
    if (!form.contactPhone.trim()) {
      errors.contactPhone = 'Số điện thoại liên hệ không được để trống.';
    }
    const rawArea = String(form.area).trim();
    if (!rawArea) {
      errors.area = 'Diện tích không được để trống.';
    } else if (!/^\d{1,7}(\.\d{1,2})?$/.test(rawArea) || Number(rawArea) <= 0) {
      errors.area =
        'Diện tích phải lớn hơn 0 và có tối đa 2 chữ số thập phân.';
    }

    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      setSubmitError('Vui lòng kiểm tra thông tin hộ gia đình.');
      return;
    }

    setSubmitting(true);
    try {
      if (editingHousehold) {
        const { data } = await updateHousehold(editingHousehold.id, {
          apartmentCode: form.apartmentCode,
          contactPhone: form.contactPhone,
          area: form.area,
        });
        setSubmitSuccess(
          `Đã cập nhật hộ "${data?.householdCode || editingHousehold.householdCode}" thành công.`
        );
        resetFormToCreate();
        if (detail?.id === editingHousehold.id) {
          handleViewDetail(editingHousehold.id);
        }
      } else {
        const { data } = await createHousehold(form);
        setSubmitSuccess(
          `Đã tạo mới hộ "${data?.householdCode}" (Căn hộ ${data?.apartmentCode}) thành công.`
        );
        resetFormToCreate();
      }
      setFilters((p) => ({ ...p, page: 0 }));
      await loadHouseholds();
    } catch (err) {
      setFieldErrors(err?.fieldErrors || {});
      setSubmitError(
        err?.message || 'Lưu thông tin hộ gia đình không thành công.'
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div>
      {isMockAuth && (
        <div className="alert alert-warn">
          <strong>Chế độ Mock Auth đang bật:</strong> Tắt{' '}
          <code>VITE_AUTH_MODE=mock</code> và đăng nhập thật với backend nhánh{' '}
          <code>feature/households-and-residents</code> để gọi API hộ gia đình.
        </div>
      )}

      {canWrite ? (
        <div className="card">
          <div className="toolbar-row" style={{ marginBottom: 12 }}>
            <h3 style={{ margin: 0 }}>
              {editingHousehold
                ? `Cập nhật hộ gia đình ${editingHousehold.householdCode} (PUT /api/households/${editingHousehold.id})`
                : 'Tạo hộ gia đình mới (POST /api/households)'}
            </h3>
            {editingHousehold && (
              <button
                type="button"
                className="btn btn-sm"
                onClick={resetFormToCreate}
                disabled={submitting}
              >
                Hủy sửa / Tạo mới
              </button>
            )}
          </div>

          {editingHousehold && (
            <div className="alert alert-info">
              Lưu ý: Thay đổi diện tích chỉ áp dụng cho kỳ thu mới, không ảnh
              hưởng khoản phải thu đã lập.
            </div>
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
                <label htmlFor="hh-code">Mã hộ *</label>
                <input
                  id="hh-code"
                  type="text"
                  maxLength={30}
                  value={form.householdCode}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, householdCode: e.target.value }))
                  }
                  placeholder="Ví dụ: HD005"
                  disabled={submitting || Boolean(editingHousehold)}
                />
                {fieldErrors.householdCode && (
                  <span className="field-error">
                    {fieldErrors.householdCode}
                  </span>
                )}
              </div>

              <div className="field">
                <label htmlFor="hh-apt">Mã căn hộ *</label>
                <input
                  id="hh-apt"
                  type="text"
                  maxLength={30}
                  value={form.apartmentCode}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, apartmentCode: e.target.value }))
                  }
                  placeholder="Ví dụ: C-301"
                  disabled={submitting}
                />
                {fieldErrors.apartmentCode && (
                  <span className="field-error">
                    {fieldErrors.apartmentCode}
                  </span>
                )}
              </div>

              <div className="field">
                <label htmlFor="hh-phone">Số điện thoại liên hệ *</label>
                <input
                  id="hh-phone"
                  type="text"
                  maxLength={20}
                  value={form.contactPhone}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, contactPhone: e.target.value }))
                  }
                  placeholder="Ví dụ: 0901234567"
                  disabled={submitting}
                />
                {fieldErrors.contactPhone && (
                  <span className="field-error">
                    {fieldErrors.contactPhone}
                  </span>
                )}
              </div>

              <div className="field">
                <label htmlFor="hh-area">
                  Diện tích (m², tối đa 2 chữ số thập phân) *
                </label>
                <input
                  id="hh-area"
                  type="number"
                  min="0.01"
                  step="any"
                  value={form.area}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, area: e.target.value }))
                  }
                  placeholder="Ví dụ: 72.25"
                  disabled={submitting}
                />
                {fieldErrors.area && (
                  <span className="field-error">{fieldErrors.area}</span>
                )}
              </div>
            </div>

            <div className="btn-row">
              <button
                type="submit"
                className="btn btn-primary"
                disabled={submitting}
              >
                {submitting
                  ? 'Đang lưu...'
                  : editingHousehold
                    ? 'Lưu cập nhật hộ'
                    : 'Tạo hộ gia đình'}
              </button>
            </div>
          </form>
        </div>
      ) : (
        <div className="alert alert-info">
          Tài khoản hiện tại chỉ có quyền tra cứu (<code>HOUSEHOLD_READ</code>),
          không có quyền thêm/sửa hộ (<code>HOUSEHOLD_WRITE</code>).
        </div>
      )}

      {(detailLoading || detailError || detail) && (
        <div className="card">
          <div className="toolbar-row" style={{ marginBottom: 12 }}>
            <h3 style={{ margin: 0 }}>
              Chi tiết hộ gia đình{' '}
              {detail ? `${detail.householdCode} (${detail.apartmentCode})` : ''}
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

          {detailLoading && <p>Đang tải chi tiết hộ gia đình...</p>}
          {detailError && (
            <div className="alert alert-danger">{detailError}</div>
          )}

          {detail && (
            <>
              <div className="doc-meta-grid">
                <div>
                  <strong>Mã hộ:</strong> {detail.householdCode}
                </div>
                <div>
                  <strong>Căn hộ:</strong> {detail.apartmentCode}
                </div>
                <div>
                  <strong>Chủ hộ hiện tại:</strong>{' '}
                  {detail.headOfHouseholdName || '—'}
                </div>
                <div>
                  <strong>SĐT liên hệ:</strong> {detail.contactPhone || '—'}
                </div>
                <div>
                  <strong>Diện tích:</strong> {formatArea(detail.area)}
                </div>
                <div>
                  <strong>Trạng thái:</strong>{' '}
                  <span
                    className={`badge ${
                      detail.status === 'DANG_HOAT_DONG'
                        ? 'badge-success'
                        : 'badge-danger'
                    }`}
                  >
                    {detail.status === 'DANG_HOAT_DONG'
                      ? 'Đang hoạt động'
                      : 'Ngừng hoạt động'}
                  </span>
                </div>
              </div>

              <h4>Thành viên hiện tại ({detail.members?.length || 0})</h4>
              {!detail.members || detail.members.length === 0 ? (
                <p style={{ color: '#475569', marginBottom: 0 }}>
                  Hộ gia đình hiện chưa có thành viên nào đang cư trú.
                </p>
              ) : (
                <div className="table-responsive">
                  <table>
                    <thead>
                      <tr>
                        <th>Mã CD</th>
                        <th>Họ và tên</th>
                        <th>Quan hệ với chủ hộ</th>
                      </tr>
                    </thead>
                    <tbody>
                      {detail.members.map((m) => (
                        <tr key={m.id}>
                          <td>
                            <code>{m.residentCode}</code>
                          </td>
                          <td>{m.fullName}</td>
                          <td>{formatRelation(m.relationshipToHead)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}
        </div>
      )}

      <div className="card">
        <h3>Danh sách hộ gia đình (GET /api/households)</h3>

        <form
          className="form-grid"
          onSubmit={(e) => {
            e.preventDefault();
            setFilters({ ...filterInputs, page: 0, size: 10 });
          }}
        >
          <div className="field">
            <label htmlFor="hh-f-kw">Từ khóa (mã hộ, tên chủ hộ)</label>
            <input
              id="hh-f-kw"
              type="text"
              value={filterInputs.keyword}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, keyword: e.target.value }))
              }
              placeholder="Ví dụ: HD001, Nguyễn Văn An"
            />
          </div>
          <div className="field">
            <label htmlFor="hh-f-apt">Mã căn hộ</label>
            <input
              id="hh-f-apt"
              type="text"
              value={filterInputs.apartmentCode}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, apartmentCode: e.target.value }))
              }
              placeholder="Ví dụ: A-101"
            />
          </div>
          <div className="field">
            <label htmlFor="hh-f-status">Trạng thái</label>
            <select
              id="hh-f-status"
              value={filterInputs.status}
              onChange={(e) =>
                setFilterInputs((p) => ({ ...p, status: e.target.value }))
              }
            >
              <option value="">Tất cả</option>
              <option value="DANG_HOAT_DONG">Đang hoạt động</option>
              <option value="NGUNG_HOAT_DONG">Ngừng hoạt động</option>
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
                  const empty = { keyword: '', apartmentCode: '', status: '' };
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
                onClick={loadHouseholds}
              >
                Thử lại
              </button>
            </div>
          </div>
        )}

        {loading ? (
          <p style={{ color: '#475569' }}>Đang tải danh sách hộ gia đình...</p>
        ) : pageData.items.length === 0 ? (
          <div className="alert alert-warn" style={{ marginBottom: 0 }}>
            Không tìm thấy hộ gia đình nào phù hợp với điều kiện lọc.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table>
                <thead>
                  <tr>
                    <th>Mã hộ</th>
                    <th>Căn hộ</th>
                    <th>Chủ hộ hiện tại</th>
                    <th>SĐT liên hệ</th>
                    <th>Diện tích</th>
                    <th>Trạng thái</th>
                    <th>Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {pageData.items.map((item) => (
                    <tr key={item.id}>
                      <td>
                        <code>{item.householdCode}</code>
                      </td>
                      <td>{item.apartmentCode}</td>
                      <td>{item.headOfHouseholdName || '—'}</td>
                      <td>{item.contactPhone}</td>
                      <td>{formatArea(item.area)}</td>
                      <td>
                        <span
                          className={`badge ${
                            item.status === 'DANG_HOAT_DONG'
                              ? 'badge-success'
                              : 'badge-danger'
                          }`}
                        >
                          {item.status === 'DANG_HOAT_DONG'
                            ? 'Đang hoạt động'
                            : 'Ngừng hoạt động'}
                        </span>
                      </td>
                      <td>
                        <div className="btn-row">
                          <button
                            type="button"
                            className="btn btn-sm"
                            onClick={() => handleViewDetail(item.id)}
                          >
                            Chi tiết
                          </button>
                          {canWrite && (
                            <button
                              type="button"
                              className="btn btn-sm"
                              onClick={() => startEdit(item)}
                            >
                              Sửa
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
                Tổng: <strong>{pageData.totalElements}</strong> hộ — Trang{' '}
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
