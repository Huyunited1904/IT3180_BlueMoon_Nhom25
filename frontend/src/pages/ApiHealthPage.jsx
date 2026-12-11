import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchBackendHealth } from '../api/healthApi';
import { API_BASE_URL } from '../api/httpClient';

function evaluateHealthPayload(data) {
  if (!data || typeof data !== 'object' || Array.isArray(data)) {
    return {
      ok: false,
      reason:
        'Phản hồi từ /api/health không phải đối tượng JSON hợp lệ nên không thể xác nhận kết nối.',
      backendStatus: null,
      databaseStatus: null,
    };
  }

  const backendStatus =
    typeof data.status === 'string' && data.status.trim()
      ? data.status.trim()
      : null;
  const databaseStatus =
    typeof data.database === 'string' && data.database.trim()
      ? data.database.trim()
      : null;

  const missingFields = [];
  if (!backendStatus) missingFields.push('status');
  if (!databaseStatus) missingFields.push('database');

  if (missingFields.length > 0) {
    return {
      ok: false,
      reason: `Phản hồi HTTP 200 nhưng thiếu trường bắt buộc (${missingFields.join(', ')}). Không mặc định đánh dấu UP.`,
      backendStatus,
      databaseStatus,
    };
  }

  if (backendStatus !== 'UP' || databaseStatus !== 'UP') {
    return {
      ok: false,
      reason: `Backend hoặc MySQL chưa ở trạng thái UP (status=${backendStatus}, database=${databaseStatus}).`,
      backendStatus,
      databaseStatus,
    };
  }

  return {
    ok: true,
    reason: null,
    backendStatus,
    databaseStatus,
  };
}

function getStatusBadgeClass(statusValue) {
  if (statusValue === 'UP') return 'badge badge-success';
  if (!statusValue) return 'badge badge-warn';
  return 'badge badge-danger';
}

export default function ApiHealthPage() {
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const abortRef = useRef(null);

  const runHealthCheck = useCallback(async () => {
    if (abortRef.current) {
      abortRef.current.abort();
    }
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setError(null);
    try {
      const response = await fetchBackendHealth({ signal: controller.signal });
      if (controller.signal.aborted) return;
      setResult(response);
    } catch (err) {
      if (err?.aborted) return;
      setResult(null);
      setError(err);
    } finally {
      if (!controller.signal.aborted) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    runHealthCheck();
    return () => {
      if (abortRef.current) {
        abortRef.current.abort();
      }
    };
  }, [runHealthCheck]);

  const evaluation = result ? evaluateHealthPayload(result.data) : null;

  return (
    <div>
      <div className="card">
        <h2>Thử gọi API kết nối Backend &amp; MySQL</h2>
        <p>
          Màn hình này gọi trực tiếp endpoint thật{' '}
          <code>GET {API_BASE_URL}/api/health</code> để xác nhận kết nối{' '}
          <strong>React → Spring Boot → MySQL</strong> (có hỗ trợ timeout và hủy
          request). Chỉ báo kết nối thành công khi phản hồi trả đủ{' '}
          <code>status: &quot;UP&quot;</code> và{' '}
          <code>database: &quot;UP&quot;</code>.
        </p>

        <div className="btn-row">
          <button
            type="button"
            className="btn btn-primary"
            onClick={runHealthCheck}
            disabled={loading}
          >
            {loading ? 'Đang kiểm tra...' : 'Gọi lại GET /api/health'}
          </button>
          {loading && (
            <button
              type="button"
              className="btn"
              onClick={() => {
                if (abortRef.current) abortRef.current.abort();
                setLoading(false);
              }}
            >
              Hủy yêu cầu
            </button>
          )}
        </div>
      </div>

      {loading && !result && !error && (
        <div className="card">
          <p style={{ margin: 0 }}>
            Đang gửi yêu cầu tới <code>{API_BASE_URL}/api/health</code>...
          </p>
        </div>
      )}

      {result && evaluation && (
        <div className="card">
          {evaluation.ok ? (
            <div className="alert alert-success">
              Kết nối thành công tới Spring Boot và MySQL (HTTP {result.status},{' '}
              {result.durationMs} ms).
            </div>
          ) : (
            <div className="alert alert-danger">
              <strong>Chưa thể xác nhận kết nối thành công:</strong>{' '}
              {evaluation.reason} (HTTP {result.status}, {result.durationMs} ms).
            </div>
          )}

          <div className="grid-cards">
            <div className="stat-card">
              <div className="stat-label">Trạng thái Backend</div>
              <div className="stat-value">
                <span className={getStatusBadgeClass(evaluation.backendStatus)}>
                  {evaluation.backendStatus ?? 'Thiếu dữ liệu'}
                </span>
              </div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Trạng thái MySQL</div>
              <div className="stat-value">
                <span className={getStatusBadgeClass(evaluation.databaseStatus)}>
                  {evaluation.databaseStatus ?? 'Thiếu dữ liệu'}
                </span>
              </div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Kết quả truy vấn SELECT 1</div>
              <div className="stat-value">{result.data?.dbPing ?? '—'}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Số tài khoản mẫu (users)</div>
              <div className="stat-value">
                {result.data?.sampleUsersCount ?? '—'}
              </div>
            </div>
          </div>

          <h3>Phản hồi JSON nguyên bản</h3>
          <pre className="json-box">{JSON.stringify(result.data, null, 2)}</pre>
        </div>
      )}

      {error && (
        <div className="card">
          <div className="alert alert-danger">
            <strong>Không thể xác nhận kết nối:</strong> {error.message}
            {error.status ? ` (HTTP ${error.status} — ${error.code})` : ` (${error.code})`}
          </div>

          <div className="btn-row" style={{ marginBottom: 14 }}>
            <button
              type="button"
              className="btn btn-primary"
              onClick={runHealthCheck}
              disabled={loading}
            >
              Thử lại
            </button>
          </div>

          {error.raw && typeof error.raw === 'object' && (
            <>
              <h3>Chi tiết phản hồi lỗi từ backend</h3>
              <pre className="json-box">
                {JSON.stringify(error.raw, null, 2)}
              </pre>
            </>
          )}
          <ul>
            <li>
              Kiểm tra backend đã chạy tại <code>{API_BASE_URL}</code> theo{' '}
              <code>backend/README.md</code> (nhánh{' '}
              <code>feature/auth-and-audit</code>).
            </li>
            <li>
              Kiểm tra MySQL đã khởi động, đã tạo CSDL <code>bluemoon</code> và
              chạy script <code>database/auth_audit.sql</code>.
            </li>
            <li>
              Kiểm tra frontend đang chạy tại <code>http://localhost:5173</code>{' '}
              hoặc <code>http://localhost:4173</code> (khớp cấu hình CORS trong{' '}
              <code>SecurityConfig.java</code>).
            </li>
          </ul>
        </div>
      )}
    </div>
  );
}
