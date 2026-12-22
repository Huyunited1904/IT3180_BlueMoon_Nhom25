import { useCallback, useEffect, useState } from 'react';
import { fetchPaymentNotice, fetchPaymentReceipt } from '../../api/financeApi';

const MOCK_NOTICE = {
  isSampleData: true,
  documentType: 'PAYMENT_NOTICE',
  generatedAt: '09/12/2026 15:30',
  issuer: { name: 'Ban Quản trị Chung cư BlueMoon' },
  receivableId: 1,
  household: {
    id: 1,
    householdCode: 'HD001',
    apartmentCode: 'A-101',
    headOfHouseholdName: 'Nguyễn Văn An',
  },
  fee: { id: 1, name: 'Phí quản lý chung cư', type: 'MANDATORY' },
  period: { id: 1, code: '2026-11', name: 'Tháng 11/2026' },
  calculation: {
    method: 'AREA_BASED',
    areaApplied: 70,
    unitPriceApplied: 10000,
    unit: 'VND/m2',
  },
  amountDue: 700000,
  paidAmount: 300000,
  remainingAmount: 400000,
  dueDate: '2026-11-15',
  paymentStatus: 'PARTIALLY_PAID',
  isOverdue: false,
};

const MOCK_RECEIPT = {
  isSampleData: true,
  documentType: 'PAYMENT_RECEIPT',
  generatedAt: '09/12/2026 15:30',
  issuer: { name: 'Ban Quản trị Chung cư BlueMoon' },
  transactionId: 1,
  transactionCode: 'GD-202611-0001',
  transactionStatus: 'VALID',
  household: {
    id: 1,
    householdCode: 'HD001',
    apartmentCode: 'A-101',
    headOfHouseholdName: 'Nguyễn Văn An',
  },
  fee: { id: 1, name: 'Phí quản lý chung cư', type: 'MANDATORY' },
  period: { id: 1, code: '2026-11', name: 'Tháng 11/2026' },
  amount: 300000,
  amountInWords: 'Ba trăm nghìn đồng chẵn.',
  paymentMethod: 'CASH',
  collectedAt: '2026-11-05T09:00:00+07:00',
  collectedBy: { id: 3, username: 'thuphi01', fullName: 'Nguyễn Văn Bình' },
  receivableSummary: {
    receivableId: 1,
    amountDue: 700000,
    paidAmount: 300000,
    remainingAmount: 400000,
    balanceAsOf: '2026-12-09T15:30:00+07:00',
  },
  cancellation: null,
};

const areaFormatter = new Intl.NumberFormat('vi-VN', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
});

function formatVnd(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) {
    return '—';
  }
  return `${Number(value).toLocaleString('vi-VN')} đ`;
}

function formatPaymentMethod(method) {
  if (method === 'CASH') return 'Tiền mặt';
  if (method === 'BANK_TRANSFER') return 'Chuyển khoản';
  return 'Khác';
}

export default function DocumentViewerPanel({ initialRequest }) {
  const [docMode, setDocMode] = useState('notice');
  const [targetId, setTargetId] = useState('1');
  const [docData, setDocData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const loadRealDoc = useCallback(async (mode, id) => {
    if (!/^\d+$/.test(String(id).trim()) || Number(id) <= 0) {
      setError('Vui lòng nhập ID hợp lệ (số nguyên > 0).');
      return;
    }
    setLoading(true);
    setError('');
    try {
      const { data } =
        mode === 'notice'
          ? await fetchPaymentNotice(id)
          : await fetchPaymentReceipt(id);
      setDocData({ ...data, isSampleData: false });
    } catch (err) {
      setDocData(null);
      setError(
        err?.message ||
          `Không thể tải ${mode === 'notice' ? 'Thông báo thu tiền' : 'Biên nhận thu tiền'} từ backend.`
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (initialRequest?.mode && initialRequest?.id) {
      setDocMode(initialRequest.mode);
      setTargetId(String(initialRequest.id));
      loadRealDoc(initialRequest.mode, initialRequest.id);
    }
  }, [initialRequest, loadRealDoc]);

  const activeDoc =
    docData || (docMode === 'notice' ? MOCK_NOTICE : MOCK_RECEIPT);
  const isNotice = activeDoc.documentType === 'PAYMENT_NOTICE';

  return (
    <div>
      <div className="card no-print">
        <h3>Xem &amp; In chứng từ (GET /api/receivables/{'{id}'}/notice &amp; /api/transactions/{'{id}'}/receipt)</h3>
        <form
          className="form-grid"
          onSubmit={(e) => {
            e.preventDefault();
            loadRealDoc(docMode, targetId);
          }}
        >
          <div className="field">
            <label htmlFor="doc-mode">Loại chứng từ</label>
            <select
              id="doc-mode"
              value={docMode}
              onChange={(e) => {
                setDocMode(e.target.value);
                setDocData(null);
                setError('');
              }}
            >
              <option value="notice">Thông báo thu tiền (US-12)</option>
              <option value="receipt">Biên nhận thu tiền (US-13)</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="doc-id">
              {docMode === 'notice' ? 'ID Khoản phải thu' : 'ID Giao dịch'}
            </label>
            <input
              id="doc-id"
              type="number"
              min="1"
              value={targetId}
              onChange={(e) => setTargetId(e.target.value)}
            />
          </div>
          <div className="field" style={{ justifyContent: 'flex-end' }}>
            <div className="btn-row">
              <button
                type="submit"
                className="btn btn-primary"
                disabled={loading}
              >
                {loading ? 'Đang tải...' : 'Tải chứng từ thật'}
              </button>
              <button
                type="button"
                className="btn"
                onClick={() => {
                  setDocData(null);
                  setError('');
                }}
              >
                Xem bản mẫu (Mock)
              </button>
              <button
                type="button"
                className="btn"
                onClick={() => window.print()}
              >
                In chứng từ
              </button>
            </div>
          </div>
        </form>

        {error && <div className="alert alert-danger">{error}</div>}
      </div>

      {isNotice ? (
        <div className="doc-preview">
          {activeDoc.isSampleData && (
            <div className="doc-sample-banner">
              BẢN MẪU — DỮ LIỆU GIẢ LẬP (KHÔNG CÓ GIÁ TRỊ THANH TOÁN)
            </div>
          )}

          <div className="doc-header">
            <div className="doc-issuer">
              {activeDoc.issuer?.name || 'Ban Quản trị Chung cư BlueMoon'}
            </div>
            <h2>THÔNG BÁO THU TIỀN</h2>
            <p className="doc-subtitle">
              Kỳ thu: {activeDoc.period?.name || activeDoc.period?.code || '—'}
            </p>
          </div>

          <div className="doc-meta-grid">
            <div>
              <strong>Mã hộ:</strong> {activeDoc.household?.householdCode || '—'}
            </div>
            <div>
              <strong>Căn hộ:</strong>{' '}
              {activeDoc.household?.apartmentCode || '—'}
            </div>
            <div>
              <strong>Chủ hộ hiện tại:</strong>{' '}
              {activeDoc.household?.headOfHouseholdName || '—'}
            </div>
            <div>
              <strong>Hạn đóng:</strong> {activeDoc.dueDate || '—'}
            </div>
            {activeDoc.calculation?.method === 'AREA_BASED' && (
              <div>
                <strong>Diện tích áp dụng:</strong>{' '}
                {areaFormatter.format(activeDoc.calculation.areaApplied)} m²
              </div>
            )}
            <div>
              <strong>Thời điểm dựng thông báo:</strong>{' '}
              {activeDoc.generatedAt || '—'}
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
                  <td>{activeDoc.fee?.name || '—'}</td>
                  <td>
                    {activeDoc.calculation?.method === 'AREA_BASED'
                      ? `${areaFormatter.format(activeDoc.calculation.areaApplied)} m² × ${formatVnd(activeDoc.calculation.unitPriceApplied)}/m²`
                      : `Mức cố định theo hộ (${formatVnd(activeDoc.amountDue)})`}
                  </td>
                  <td>{formatVnd(activeDoc.amountDue)}</td>
                  <td>{formatVnd(activeDoc.paidAmount)}</td>
                  <td>
                    <strong>{formatVnd(activeDoc.remainingAmount)}</strong>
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
            </div>
          </div>
        </div>
      ) : (
        <div className="doc-preview">
          {activeDoc.isSampleData && (
            <div className="doc-sample-banner">
              BẢN MẪU — DỮ LIỆU GIẢ LẬP (KHÔNG CÓ GIÁ TRỊ CHỨNG TỪ)
            </div>
          )}

          {activeDoc.transactionStatus === 'CANCELLED' && (
            <div className="alert alert-danger">
              <strong>GIAO DỊCH ĐÃ HỦY</strong>
              {activeDoc.cancellation?.reason
                ? ` — Lý do: ${activeDoc.cancellation.reason}`
                : ''}
            </div>
          )}

          <div className="doc-header">
            <div className="doc-issuer">
              {activeDoc.issuer?.name || 'Ban Quản trị Chung cư BlueMoon'}
            </div>
            <h2>BIÊN NHẬN THU TIỀN</h2>
            <p className="doc-subtitle">
              Mã giao dịch: <strong>{activeDoc.transactionCode || '—'}</strong>
            </p>
          </div>

          <div className="doc-meta-grid">
            <div>
              <strong>Mã hộ:</strong> {activeDoc.household?.householdCode || '—'}
            </div>
            <div>
              <strong>Căn hộ:</strong>{' '}
              {activeDoc.household?.apartmentCode || '—'}
            </div>
            <div>
              <strong>Chủ hộ hiện tại:</strong>{' '}
              {activeDoc.household?.headOfHouseholdName || '—'}
            </div>
            <div>
              <strong>Thời điểm thu:</strong> {activeDoc.collectedAt || '—'}
            </div>
            <div>
              <strong>Khoản thu:</strong> {activeDoc.fee?.name || '—'} —{' '}
              {activeDoc.period?.name || activeDoc.period?.code || '—'}
            </div>
            <div>
              <strong>Hình thức thu:</strong>{' '}
              {formatPaymentMethod(activeDoc.paymentMethod)}
            </div>
            <div>
              <strong>Người thu tiền:</strong>{' '}
              {activeDoc.collectedBy?.fullName ||
                activeDoc.collectedBy?.username ||
                '—'}
            </div>
          </div>

          <div className="doc-amount-box">
            <div>
              <strong>Số tiền đã nộp lần này:</strong>{' '}
              <span className="doc-amount-highlight">
                {formatVnd(activeDoc.amount)}
              </span>
            </div>
            {activeDoc.amountInWords && (
              <div>
                <strong>Bằng chữ:</strong> <em>{activeDoc.amountInWords}</em>
              </div>
            )}
          </div>

          {activeDoc.fee?.type === 'MANDATORY' &&
            activeDoc.receivableSummary && (
              <div className="doc-balance-note">
                <strong>
                  Tình hình thanh toán tại thời điểm tra cứu (
                  {activeDoc.receivableSummary.balanceAsOf}):
                </strong>{' '}
                Phải thu {formatVnd(activeDoc.receivableSummary.amountDue)} |
                Tổng đã thu hợp lệ{' '}
                {formatVnd(activeDoc.receivableSummary.paidAmount)} | Còn thiếu{' '}
                <strong>
                  {formatVnd(activeDoc.receivableSummary.remainingAmount)}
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
                {activeDoc.collectedBy?.fullName ||
                  activeDoc.collectedBy?.username ||
                  ''}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
