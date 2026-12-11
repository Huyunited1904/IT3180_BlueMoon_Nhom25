import { useState } from 'react';

/**
 * Dữ liệu mẫu khớp cấu trúc DTO trong docs/design/api-documents.md
 * và seed chung bluemoon_sql/02_bluemoon_seed_mvp.sql.
 * Vì đang dùng dữ liệu giả lập, bản xem trước và bản in đều gắn nhãn "BẢN MẪU".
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

function formatVnd(value) {
  return `${Number(value).toLocaleString('vi-VN')} đ`;
}

function formatPaymentMethod(method) {
  if (method === 'CASH') return 'Tiền mặt';
  if (method === 'BANK_TRANSFER') return 'Chuyển khoản';
  return 'Khác';
}

export default function FeesPage() {
  const [activeDoc, setActiveDoc] = useState('notice');

  const notice = MOCK_NOTICE;
  const receipt = MOCK_RECEIPT;

  return (
    <div>
      <div className="alert alert-warn no-print">
        <strong>Dữ liệu giả lập (Mock Data — Chờ API backend):</strong> Minh
        họa mẫu xem trước &amp; in Thông báo thu tiền (US-12) và Biên nhận thu
        tiền (US-13) khớp <code>docs/design/api-documents.md</code>. Khi tích
        hợp thật, mọi số tiền và dòng <em>Bằng chữ</em> được lấy trực tiếp từ
        backend; in lại biên nhận chỉ gọi <code>GET</code>, không tạo giao dịch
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
              <strong>Thời điểm dựng thông báo:</strong> {notice.generatedAt}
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

          {receipt.fee.type === 'MANDATORY' && receipt.receivableSummary && (
            <div className="doc-balance-note">
              <strong>
                Tình hình thanh toán tại thời điểm tra cứu (
                {receipt.receivableSummary.balanceAsOf}):
              </strong>{' '}
              Phải thu {formatVnd(receipt.receivableSummary.amountDue)} | Tổng
              đã thu hợp lệ {formatVnd(receipt.receivableSummary.paidAmount)} |
              Còn thiếu{' '}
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
  );
}
