import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { fetchFinancialStatistics } from '../api/financeApi';
import {
  FeePeriodSelect,
  FeeSelect,
  HouseholdSelect,
} from '../components/EntitySelectors';
import { useAuth } from '../context/AuthContext';

function formatVnd(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) {
    return '—';
  }
  return `${Number(value).toLocaleString('vi-VN')} đ`;
}

export default function DashboardPage() {
  const { user, hasAnyPermission, isMockAuth } = useAuth();
  const canViewReport = hasAnyPermission(['REPORT_VIEW']);

  const [filterInputs, setFilterInputs] = useState({
    householdId: '',
    feeId: '',
    periodId: '',
  });
  const [filters, setFilters] = useState({
    householdId: '',
    feeId: '',
    periodId: '',
  });
  const [stats, setStats] = useState(null);
  const [statsLoading, setStatsLoading] = useState(false);
  const [statsError, setStatsError] = useState('');
  const abortRef = useRef(null);

  const loadStats = useCallback(async () => {
    if (!canViewReport || isMockAuth) return;
    if (abortRef.current) abortRef.current.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setStatsLoading(true);
    setStatsError('');
    try {
      const { data } = await fetchFinancialStatistics(filters, {
        signal: controller.signal,
      });
      if (controller.signal.aborted) return;
      setStats(data);
    } catch (err) {
      if (err?.aborted) return;
      setStats(null);
      setStatsError(
        err?.message ||
          'Không thể tải số liệu thống kê tài chính (GET /api/financial-statistics).'
      );
    } finally {
      if (!controller.signal.aborted) setStatsLoading(false);
    }
  }, [canViewReport, isMockAuth, filters]);

  useEffect(() => {
    loadStats();
    return () => {
      if (abortRef.current) abortRef.current.abort();
    };
  }, [loadStats]);

  return (
    <div>
      <div className="card">
        <h3>Xin chào, {user?.fullName}</h3>
        <p style={{ marginBottom: 12, color: '#475569' }}>
          Vai trò hiện tại: <strong>{user?.role}</strong> — Giao diện chỉ hiển
          thị các chức năng phù hợp với quyền được cấp từ backend.
        </p>

        <div className="btn-row">
          <Link to="/api-test" className="btn btn-primary">
            Kiểm tra kết nối Backend &amp; MySQL
          </Link>
          <Link to="/profile" className="btn">
            Tài khoản &amp; Đổi mật khẩu
          </Link>
          {hasAnyPermission(['USER_MANAGE']) && (
            <Link to="/users" className="btn">
              Cấp tài khoản (Admin)
            </Link>
          )}
          {hasAnyPermission(['HOUSEHOLD_READ', 'HOUSEHOLD_WRITE']) && (
            <Link to="/households" className="btn">
              Hộ gia đình
            </Link>
          )}
          {hasAnyPermission([
            'HOUSEHOLD_READ',
            'HOUSEHOLD_WRITE',
            'RESIDENT_CHANGE_WRITE',
          ]) && (
            <Link to="/residents" className="btn">
              Cư dân &amp; Biến động
            </Link>
          )}
          {hasAnyPermission([
            'FEE_CONFIG',
            'PAYMENT_RECORD',
            'PAYMENT_CANCEL',
            'REPORT_VIEW',
          ]) && (
            <Link to="/fees" className="btn">
              Khoản thu, Thu tiền &amp; Chứng từ
            </Link>
          )}
        </div>
      </div>

      {canViewReport ? (
        <div className="card">
          <h3>Thống kê tài chính (US-16 — GET /api/financial-statistics)</h3>
          <p style={{ fontSize: 13, color: '#475569', marginTop: 0 }}>
            Tổng hợp trực tiếp từ backend (không cộng từ trang danh sách, không
            tính giao dịch đã hủy, tách riêng phí bắt buộc và đóng góp tự
            nguyện).
          </p>

          {isMockAuth ? (
            <div className="alert alert-warn" style={{ marginBottom: 0 }}>
              Đang bật chế độ <strong>Mock Auth</strong> — không hiển thị số
              liệu giả làm dữ liệu thống kê thật. Hãy tắt{' '}
              <code>VITE_AUTH_MODE=mock</code> và đăng nhập thật để xem thống kê
              US-16.
            </div>
          ) : (
            <>
              <form
                className="form-grid"
                onSubmit={(e) => {
                  e.preventDefault();
                  setFilters({ ...filterInputs });
                }}
              >
                <HouseholdSelect
                  id="st-hh"
                  label="Lọc theo hộ gia đình"
                  value={filterInputs.householdId}
                  onChange={(val) =>
                    setFilterInputs((p) => ({ ...p, householdId: val }))
                  }
                  placeholderText="-- Toàn bộ hộ --"
                />

                <FeeSelect
                  id="st-fee"
                  label="Lọc theo khoản thu"
                  value={filterInputs.feeId}
                  onChange={(val) =>
                    // Đổi khoản thu thì xóa kỳ đã chọn ngay
                    setFilterInputs((p) => ({ ...p, feeId: val, periodId: '' }))
                  }
                  placeholderText="-- Toàn bộ khoản thu --"
                />

                <FeePeriodSelect
                  id="st-period"
                  label="Lọc theo kỳ / đợt thu"
                  feeId={filterInputs.feeId}
                  value={filterInputs.periodId}
                  onChange={(val) =>
                    setFilterInputs((p) => ({ ...p, periodId: val }))
                  }
                  placeholderText="-- Toàn bộ kỳ / đợt --"
                />

                <div className="field" style={{ justifyContent: 'flex-end' }}>
                  <div className="btn-row">
                    <button
                      type="submit"
                      className="btn btn-primary"
                      disabled={statsLoading}
                    >
                      {statsLoading ? 'Đang tổng hợp...' : 'Xem thống kê'}
                    </button>
                    <button
                      type="button"
                      className="btn"
                      disabled={statsLoading}
                      onClick={() => {
                        const empty = {
                          householdId: '',
                          feeId: '',
                          periodId: '',
                        };
                        setFilterInputs(empty);
                        setFilters(empty);
                      }}
                    >
                      Đặt lại
                    </button>
                  </div>
                </div>
              </form>

              {statsError && (
                <div className="alert alert-danger">
                  <div>{statsError}</div>
                  <div className="btn-row" style={{ marginTop: 8 }}>
                    <button
                      type="button"
                      className="btn btn-sm btn-primary"
                      onClick={loadStats}
                    >
                      Thử lại
                    </button>
                  </div>
                </div>
              )}

              {statsLoading && !stats && (
                <p style={{ color: '#475569' }}>
                  Đang tải thống kê tài chính từ backend...
                </p>
              )}

              {stats && (
                <>
                  <h4>1. Phí bắt buộc</h4>
                  <div className="grid-cards">
                    <div className="stat-card">
                      <div className="stat-label">Tổng phải thu</div>
                      <div className="stat-value">
                        {formatVnd(stats.mandatory?.amountDue)}
                      </div>
                    </div>
                    <div className="stat-card">
                      <div className="stat-label">Đã thu hợp lệ</div>
                      <div className="stat-value">
                        {formatVnd(stats.mandatory?.paidAmount)}
                      </div>
                    </div>
                    <div className="stat-card">
                      <div className="stat-label">Còn thiếu</div>
                      <div className="stat-value">
                        {formatVnd(stats.mandatory?.remainingAmount)}
                      </div>
                    </div>
                  </div>

                  <h4>2. Đóng góp tự nguyện (tách riêng)</h4>
                  <div className="grid-cards" style={{ marginBottom: 0 }}>
                    <div className="stat-card">
                      <div className="stat-label">
                        Tổng tiền đóng góp hợp lệ
                      </div>
                      <div className="stat-value">
                        {formatVnd(stats.voluntary?.totalAmount)}
                      </div>
                    </div>
                  </div>
                </>
              )}
            </>
          )}
        </div>
      ) : (
        <div className="alert alert-info">
          Thống kê tài chính (US-16) yêu cầu quyền <code>REPORT_VIEW</code>. Bạn
          có thể sử dụng các lối tắt quản lý Hộ gia đình và Cư dân ở trên.
        </div>
      )}
    </div>
  );
}
