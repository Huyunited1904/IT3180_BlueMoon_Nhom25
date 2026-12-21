package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.FeePage;
import com.bluemoon.backend.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import java.math.BigDecimal;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class FinancialQueries {
    static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private final NamedParameterJdbcTemplate jdbc;

    public FinancialQueries(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String HOUSEHOLD = """
        h.id_ho householdId, h.ma_ho householdCode, a.ma_can_ho apartmentCode,
        f.id_khoan_thu feeId, f.ten_khoan_thu feeName,
        p.id_ky_thu periodId, p.ten_ky_thu periodName
        """;
    private static final String JOINS = """
        join ho_gia_dinh h on h.id_ho=x.id_ho
        join can_ho a on a.id_can_ho=h.id_can_ho
        join khoan_thu f on f.id_khoan_thu=x.id_khoan_thu
        join ky_thu p on p.id_ky_thu=x.id_ky_thu
        """;
    private static final String HEAD = """
        (select c.ho_ten from lich_su_cu_tru l join cu_dan c on c.id_cu_dan=l.id_cu_dan
         where l.id_ho=h.id_ho and l.quan_he_voi_chu_ho='CHU_HO'
           and l.ngay_chuyen_den <= :today and (l.ngay_chuyen_di is null or l.ngay_chuyen_di > :today)
         order by l.ngay_chuyen_den desc, l.id_lich_su desc limit 1) headOfHouseholdName
        """;
    private static final String RECEIVABLES = """
        select x.id_khoan_phai_thu id, f.ma_khoan_thu feeCode, p.ma_ky_thu periodCode,
          case f.cach_tinh when 'THEO_DIEN_TICH' then 'AREA_BASED' else 'FIXED_PER_HOUSEHOLD' end calculationMethod,
          x.dien_tich_ap_dung areaApplied, x.don_gia_ap_dung unitPriceApplied,
          x.so_tien_phai_thu amountDue, x.so_tien_da_thu paidAmount, x.so_tien_con_thieu remainingAmount,
          x.han_dong_ap_dung dueDate, 'VND' currency,
          case x.trang_thai_thanh_toan when 'CHUA_DONG' then 'UNPAID'
            when 'DONG_MOT_PHAN' then 'PARTIALLY_PAID' when 'DA_DONG_DU' then 'PAID'
            else 'OVERPAID' end paymentStatus,
          (x.han_dong_ap_dung < :today and x.so_tien_con_thieu > 0) isOverdue,
        """ + HEAD + ", " + HOUSEHOLD + " from v_tong_hop_khoan_phai_thu x " + JOINS
        + " where f.loai_khoan_thu='BAT_BUOC'";

    private static final String TRANSACTIONS = """
        select x.id_giao_dich id, x.ma_giao_dich transactionCode, x.id_khoan_phai_thu receivableId,
          case f.loai_khoan_thu when 'BAT_BUOC' then 'MANDATORY' else 'VOLUNTARY' end feeType,
          x.so_tien amount, 'VND' currency, x.ma_tham_chieu referenceCode, x.ghi_chu note,
          case x.hinh_thuc_thu when 'TIEN_MAT' then 'CASH' when 'CHUYEN_KHOAN' then 'BANK_TRANSFER'
            else 'OTHER' end paymentMethod,
          x.ngay_thu collectedAt, u.id collectorId, u.username collectorLogin, u.full_name collectorName,
          case when b.id_giao_dich is null then 'VALID' else 'CANCELLED' end status,
          b.thoi_diem_huy cancelledAt, b.ly_do_huy reason,
          v.id cancellerId, v.username cancellerLogin, v.full_name cancellerName,
        """ + HOUSEHOLD + " from giao_dich_thu x " + JOINS + """
        join users u on u.id=x.nguoi_thu_id
        left join huy_giao_dich b on b.id_giao_dich=x.id_giao_dich
        left join users v on v.id=b.nguoi_huy_id
        """;

    public FeePage<Map<String,Object>> receivables(Map<String,String> input) {
        FinanceFilter filter = new FinanceFilter(input);
        filter.receivables();
        return page(RECEIVABLES, filter, "dueDate, id", false);
    }

    public FeePage<Map<String,Object>> transactions(Map<String,String> input) {
        FinanceFilter filter = new FinanceFilter(input);
        filter.transactions();
        return page(TRANSACTIONS, filter, "collectedAt desc, id desc", true);
    }

    private FeePage<Map<String,Object>> page(String query, FinanceFilter filter, String order, boolean payments) {
        filter.args.put("today", LocalDate.now(VIETNAM).toString());
        String source = " from (" + query + ") results " + filter.where();
        long count = jdbc.queryForObject("select count(*)" + source, filter.args, Long.class);
        var rows = jdbc.queryForList("select *" + source + " order by " + order
                + " limit :limit offset :offset", filter.args);
        rows.forEach(row -> normalize(row, payments));
        return new FeePage<>(rows, filter.page, filter.size, count, (int) Math.ceil((double) count / filter.size));
    }

    record Actor(Object id, Object username, Object fullName) {}
    record Cancellation(Object cancelledAt, Actor cancelledBy, Object reason) {}

    private static Actor actor(Map<String,Object> row, String prefix) {
        return new Actor(row.remove(prefix+"Id"), row.remove(prefix+"Login"), row.remove(prefix+"Name"));
    }

    private static OffsetDateTime vietnamTime(Object value) {
        LocalDateTime time = value instanceof java.sql.Timestamp stamp
                ? stamp.toLocalDateTime() : (LocalDateTime) value;
        return time.atZone(VIETNAM).toOffsetDateTime();
    }

    private static void normalize(Map<String,Object> row, boolean payments) {
        if (!payments) {
            row.put("isOverdue", ((Number) row.get("isOverdue")).intValue() != 0);
            row.put("dueDate", row.get("dueDate").toString());
            return;
        }
        row.put("collectedAt", vietnamTime(row.get("collectedAt")));
        row.put("collectedBy", actor(row,"collector"));
        Actor canceller = actor(row,"canceller");
        Object when = row.remove("cancelledAt");
        Object reason = row.remove("reason");
        row.put("cancellation", when == null ? null : new Cancellation(vietnamTime(when), canceller, reason));
    }

    @Value("${bluemoon.documents.issuer:Ban quản trị chung cư BlueMoon}")
    private String issuer;

    record Household(Object id, Object householdCode, Object apartmentCode, Object headOfHouseholdName) {}
    record FeeInfo(Object id, Object name, Object type) {}
    record Period(Object id, Object code, Object name) {}
    record Calculation(Object method, Object areaApplied, Object unitPriceApplied, Object unit) {}
    record Balance(Object receivableId, Object amountDue, Object paidAmount, Object remainingAmount,
                   OffsetDateTime balanceAsOf) {}

    private static ApiException inconsistent() {
        return new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "DOCUMENT_DATA_INCONSISTENT",
                "Dữ liệu chứng từ chưa nhất quán. Vui lòng kiểm tra lại.");
    }

    private Map<String,Object> document(long id, boolean payment, OffsetDateTime now) {
        String source = payment ? TRANSACTIONS : RECEIVABLES;
        var args = Map.of("id", id, "today", now.toLocalDate().toString());
        var rows = jdbc.queryForList("select * from (" + source + ") d where d.id=:id", args);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND,
                    payment ? "TRANSACTION_NOT_FOUND" : "RECEIVABLE_NOT_FOUND",
                    payment ? "Không tìm thấy giao dịch." : "Không tìm thấy khoản phải thu.");
        }
        var row = rows.get(0);
        normalize(row, payment);
        var result = new LinkedHashMap<String,Object>();
        result.put("documentType", payment ? "PAYMENT_RECEIPT" : "PAYMENT_NOTICE");
        result.put("generatedAt", now);
        result.put("issuer", Map.of("name", issuer));
        Object head = row.get("headOfHouseholdName");
        if (payment) {
            head = jdbc.queryForObject("select " + HEAD + " from ho_gia_dinh h where h.id_ho=:householdId",
                    Map.of("householdId", row.get("householdId"), "today", now.toLocalDate().toString()), String.class);
        }
        result.put("household", new Household(row.get("householdId"), row.get("householdCode"),
                row.get("apartmentCode"), head));
        result.put("fee", new FeeInfo(row.get("feeId"), row.get("feeName"), payment ? row.get("feeType") : "MANDATORY"));
        var period = jdbc.queryForMap("select ma_ky_thu, don_vi_tinh from ky_thu where id_ky_thu=:periodId", row);
        result.put("period", new Period(row.get("periodId"), period.get("ma_ky_thu"), row.get("periodName")));
        result.put("currency","VND");
        if (payment) {
            result.put("transactionId", id);
            result.put("transactionStatus", row.get("status"));
            for (String key : List.of("transactionCode","amount","paymentMethod","referenceCode",
                    "collectedAt","collectedBy","note","cancellation")) result.put(key, row.get(key));
            try {
                result.put("amountInWords", VietnameseMoney.read((BigDecimal) row.get("amount")));
            } catch (ArithmeticException ex) {
                throw inconsistent();
            }
            result.put("receivableSummary", balance(row, now));
        } else {
            result.put("receivableId", id);
            result.put("calculation", new Calculation(row.get("calculationMethod"), row.get("areaApplied"),
                    row.get("unitPriceApplied"), period.get("don_vi_tinh")));
            for (String key : List.of("amountDue","paidAmount","remainingAmount","dueDate",
                    "paymentStatus","isOverdue")) result.put(key, row.get(key));
        }
        return result;
    }

    private Balance balance(Map<String,Object> row, OffsetDateTime now) {
        if ("VOLUNTARY".equals(row.get("feeType"))) {
            if (row.get("receivableId") != null) throw inconsistent();
            return null;
        }
        var balances = jdbc.queryForList("""
            select so_tien_phai_thu, so_tien_da_thu, so_tien_con_thieu
            from v_tong_hop_khoan_phai_thu
            where id_khoan_phai_thu=:receivableId and id_ho=:householdId
              and id_khoan_thu=:feeId and id_ky_thu=:periodId
            """, row);
        if (balances.size() != 1) throw inconsistent();
        var b = balances.get(0);
        return new Balance(row.get("receivableId"), b.get("so_tien_phai_thu"),
                b.get("so_tien_da_thu"), b.get("so_tien_con_thieu"), now);
    }

    public Map<String,Object> notice(String id) {
        return document(FinanceFilter.number("receivableId", id, 1, Long.MAX_VALUE),
                false, OffsetDateTime.now(VIETNAM));
    }

    public Map<String,Object> receipt(String id) {
        return document(FinanceFilter.number("transactionId", id, 1, Long.MAX_VALUE),
                true, OffsetDateTime.now(VIETNAM));
    }
}
