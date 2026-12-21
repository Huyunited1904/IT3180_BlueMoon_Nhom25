import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchFeePeriods, fetchFees } from '../api/feeApi';
import { fetchHouseholds } from '../api/householdApi';
import { fetchResidents } from '../api/residentApi';

/**
 * Bộ component chọn dữ liệu dùng chung từ API thật (Hộ gia đình, Cư dân, Khoản thu, Kỳ thu).
 * - Hỗ trợ tìm kiếm theo từ khóa và tải thêm trang (không chỉ lấy 20/50 bản ghi đầu).
 * - Hiển thị rõ trạng thái đang tải, lỗi + nút thử lại, và trạng thái không có lựa chọn.
 * - Không âm thầm bỏ qua lỗi tải để chuyển sang nhập ID thủ công.
 */

function PagedEntitySelect({
  id,
  label,
  required = false,
  disabled = false,
  value,
  onChange,
  fetchPage,
  formatOption,
  searchPlaceholder = 'Tìm theo mã hoặc tên...',
  emptyText = 'Không có dữ liệu phù hợp.',
  placeholderText = '-- Chọn một mục --',
  allowEmpty = true,
  error = '',
  depKey = '',
  blockedReason = '',
}) {
  const [searchInput, setSearchInput] = useState('');
  const [appliedSearch, setAppliedSearch] = useState('');
  const [items, setItems] = useState([]);
  const [meta, setMeta] = useState({ page: 0, totalPages: 0, totalElements: 0 });
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState('');
  const abortRef = useRef(null);

  const load = useCallback(
    async ({ page = 0, append = false, keyword = appliedSearch } = {}) => {
      if (blockedReason) {
        setItems([]);
        setMeta({ page: 0, totalPages: 0, totalElements: 0 });
        setLoadError('');
        setLoading(false);
        return;
      }

      if (abortRef.current) abortRef.current.abort();
      const controller = new AbortController();
      abortRef.current = controller;

      setLoading(true);
      setLoadError('');
      try {
        const { data } = await fetchPage(
          { keyword, page, size: 20 },
          { signal: controller.signal }
        );
        if (controller.signal.aborted) return;
        const incoming = Array.isArray(data?.items) ? data.items : [];
        setItems((prev) => {
          if (!append) return incoming;
          const seen = new Set(prev.map((x) => x.id));
          const merged = [...prev];
          incoming.forEach((x) => {
            if (!seen.has(x.id)) merged.push(x);
          });
          return merged;
        });
        setMeta({
          page: data?.page ?? page,
          totalPages: data?.totalPages ?? 0,
          totalElements: data?.totalElements ?? incoming.length,
        });
      } catch (err) {
        if (err?.aborted) return;
        if (!append) setItems([]);
        setLoadError(err?.message || 'Không thể tải danh sách lựa chọn từ máy chủ.');
      } finally {
        if (!controller.signal.aborted) setLoading(false);
      }
    },
    [appliedSearch, blockedReason, fetchPage]
  );

  useEffect(() => {
    setSearchInput('');
    setAppliedSearch('');
  }, [depKey]);

  useEffect(() => {
    load({ page: 0, append: false, keyword: appliedSearch });
    return () => {
      if (abortRef.current) abortRef.current.abort();
    };
  }, [load, appliedSearch, depKey]);

  const hasMore = !blockedReason && meta.page + 1 < meta.totalPages;

  return (
    <div className="field">
      {label && (
        <label htmlFor={id}>
          {label}
          {required ? ' *' : ''}
        </label>
      )}

      {!blockedReason && (
        <div className="selector-search-row">
          <input
            type="text"
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                e.preventDefault();
                setAppliedSearch(searchInput.trim());
              }
            }}
            placeholder={searchPlaceholder}
            disabled={disabled || loading}
          />
          <button
            type="button"
            className="btn btn-sm"
            disabled={disabled || loading}
            onClick={() => setAppliedSearch(searchInput.trim())}
          >
            Tìm
          </button>
          {appliedSearch && (
            <button
              type="button"
              className="btn btn-sm"
              disabled={disabled || loading}
              onClick={() => {
                setSearchInput('');
                setAppliedSearch('');
              }}
            >
              Xóa
            </button>
          )}
        </div>
      )}

      <select
        id={id}
        value={value}
        onChange={(e) => {
          const nextVal = e.target.value;
          const found = items.find((x) => String(x.id) === nextVal) || null;
          onChange(nextVal, found);
        }}
        disabled={disabled || Boolean(blockedReason) || (loading && items.length === 0)}
      >
        {blockedReason ? (
          <option value="">{blockedReason}</option>
        ) : loading && items.length === 0 ? (
          <option value="">Đang tải danh sách...</option>
        ) : items.length === 0 ? (
          <option value="">{emptyText}</option>
        ) : (
          <>
            {allowEmpty && <option value="">{placeholderText}</option>}
            {items.map((item) => (
              <option key={item.id} value={item.id}>
                {formatOption(item)}
              </option>
            ))}
          </>
        )}
      </select>

      <div className="selector-meta-row">
        {loading && (
          <span className="selector-hint">Đang tải dữ liệu từ API...</span>
        )}
        {!loading && !loadError && !blockedReason && items.length === 0 && (
          <span className="selector-hint">{emptyText}</span>
        )}
        {!loading && hasMore && (
          <button
            type="button"
            className="btn btn-sm"
            disabled={disabled}
            onClick={() =>
              load({ page: meta.page + 1, append: true, keyword: appliedSearch })
            }
          >
            Tải thêm ({items.length}/{meta.totalElements})
          </button>
        )}
      </div>

      {loadError && (
        <div className="selector-error-box">
          <span>{loadError}</span>
          <button
            type="button"
            className="btn btn-sm"
            onClick={() =>
              load({ page: 0, append: false, keyword: appliedSearch })
            }
          >
            Thử lại
          </button>
        </div>
      )}

      {error && <span className="field-error">{error}</span>}
    </div>
  );
}

export function HouseholdSelect({
  id = 'select-household',
  label = 'Hộ gia đình',
  status = '',
  value,
  onChange,
  required = false,
  disabled = false,
  allowEmpty = true,
  placeholderText = '-- Chọn hộ gia đình --',
  error = '',
}) {
  const fetchPage = useCallback(
    ({ keyword, page, size }, opts) =>
      fetchHouseholds({ keyword, status, page, size }, opts),
    [status]
  );
  return (
    <PagedEntitySelect
      id={id}
      label={label}
      required={required}
      disabled={disabled}
      value={value}
      onChange={onChange}
      fetchPage={fetchPage}
      formatOption={(h) =>
        `${h.householdCode} — Căn hộ ${h.apartmentCode}${
          h.headOfHouseholdName ? ` (${h.headOfHouseholdName})` : ''
        }`
      }
      searchPlaceholder="Tìm mã hộ, căn hộ, chủ hộ..."
      emptyText="Không có hộ gia đình nào phù hợp."
      placeholderText={placeholderText}
      allowEmpty={allowEmpty}
      error={error}
      depKey={`hh-${status}`}
    />
  );
}

export function ResidentSelect({
  id = 'select-resident',
  label = 'Cư dân',
  householdId = '',
  value,
  onChange,
  required = false,
  disabled = false,
  allowEmpty = true,
  placeholderText = '-- Chọn cư dân --',
  error = '',
}) {
  const fetchPage = useCallback(
    ({ keyword, page, size }, opts) =>
      fetchResidents({ keyword, householdId, page, size }, opts),
    [householdId]
  );
  return (
    <PagedEntitySelect
      id={id}
      label={label}
      required={required}
      disabled={disabled}
      value={value}
      onChange={onChange}
      fetchPage={fetchPage}
      formatOption={(r) =>
        `${r.residentCode} — ${r.fullName}${
          r.householdCode ? ` (${r.householdCode})` : ' (Chưa có hộ)'
        }`
      }
      searchPlaceholder="Tìm mã cư dân hoặc họ tên..."
      emptyText="Không có cư dân nào phù hợp."
      placeholderText={placeholderText}
      allowEmpty={allowEmpty}
      error={error}
      depKey={`res-${householdId}`}
    />
  );
}

export function FeeSelect({
  id = 'select-fee',
  label = 'Khoản thu',
  type = '',
  active = '',
  value,
  onChange,
  required = false,
  disabled = false,
  allowEmpty = true,
  placeholderText = '-- Chọn khoản thu --',
  error = '',
}) {
  const fetchPage = useCallback(
    ({ keyword, page, size }, opts) =>
      fetchFees({ keyword, type, active, page, size }, opts),
    [type, active]
  );
  return (
    <PagedEntitySelect
      id={id}
      label={label}
      required={required}
      disabled={disabled}
      value={value}
      onChange={onChange}
      fetchPage={fetchPage}
      formatOption={(f) =>
        `${f.code} — ${f.name} (${f.type === 'MANDATORY' ? 'Bắt buộc' : 'Tự nguyện'}${
          f.active ? '' : ' • Ngừng hoạt động'
        })`
      }
      searchPlaceholder="Tìm mã hoặc tên khoản thu..."
      emptyText="Không có khoản thu nào phù hợp."
      placeholderText={placeholderText}
      allowEmpty={allowEmpty}
      error={error}
      depKey={`fee-${type}-${active}`}
    />
  );
}

export function FeePeriodSelect({
  id = 'select-period',
  label = 'Kỳ / Đợt thu',
  feeId = '',
  status = '',
  value,
  onChange,
  required = false,
  disabled = false,
  allowEmpty = true,
  placeholderText = '-- Chọn kỳ / đợt thu --',
  error = '',
}) {
  const fetchPage = useCallback(
    ({ keyword, page, size }, opts) =>
      fetchFeePeriods(feeId, { keyword, status, page, size }, opts),
    [feeId, status]
  );
  return (
    <PagedEntitySelect
      id={id}
      label={label}
      required={required}
      disabled={disabled}
      value={value}
      onChange={onChange}
      fetchPage={fetchPage}
      formatOption={(p) => `${p.code} — ${p.name} (${p.status})`}
      searchPlaceholder="Tìm mã hoặc tên kỳ thu..."
      emptyText="Khoản thu này chưa có kỳ/đợt nào phù hợp."
      placeholderText={placeholderText}
      allowEmpty={allowEmpty}
      error={error}
      depKey={`period-${feeId}-${status}`}
      blockedReason={!feeId ? 'Vui lòng chọn khoản thu trước.' : ''}
    />
  );
}
