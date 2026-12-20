package com.bluemoon.backend.service;

import com.bluemoon.backend.exception.ApiException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VoluntaryContributionQueries {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private final NamedParameterJdbcTemplate jdbc;

    public VoluntaryContributionQueries(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Cùng nguồn nhãn và trạng thái như GET giao dịch/biên nhận; không lọc trạng thái
    // hoạt động hiện tại của hộ, khoản hay đợt vì đây là lịch sử.
    private static final String SOURCE = """
        select x.id_giao_dich id, x.ma_giao_dich transactionCode,
          h.id_ho householdId, h.ma_ho householdCode, a.ma_can_ho apartmentCode,
          f.id_khoan_thu feeId, f.ten_khoan_thu feeName,
          p.id_ky_thu periodId, p.ten_ky_thu periodName,
          x.so_tien amount, 'VND' currency, x.ma_tham_chieu referenceCode, x.ghi_chu note,
          case x.hinh_thuc_thu when 'TIEN_MAT' then 'CASH'
            when 'CHUYEN_KHOAN' then 'BANK_TRANSFER' else 'OTHER' end paymentMethod,
          x.ngay_thu collectedAt, u.id collectorId, u.username collectorLogin, u.full_name collectorName,
          case when b.id_giao_dich is null then 'VALID' else 'CANCELLED' end status,
          b.thoi_diem_huy cancelledAt, b.ly_do_huy reason,
          v.id cancellerId, v.username cancellerLogin, v.full_name cancellerName
        from giao_dich_thu x
        join ho_gia_dinh h on h.id_ho=x.id_ho
        join can_ho a on a.id_can_ho=h.id_can_ho
        join khoan_thu f on f.id_khoan_thu=x.id_khoan_thu
        join ky_thu p on p.id_ky_thu=x.id_ky_thu
        join users u on u.id=x.nguoi_thu_id
        left join huy_giao_dich b on b.id_giao_dich=x.id_giao_dich
        left join users v on v.id=b.nguoi_huy_id
        where x.id_khoan_phai_thu is null and f.loai_khoan_thu='TU_NGUYEN'
        """;

    public record Actor(Object id, Object username, Object fullName) {}
    public record Cancellation(OffsetDateTime cancelledAt, Actor cancelledBy, Object reason) {}
    public record Page(List<Map<String,Object>> items, int page, int size,
                       long totalElements, long totalPages) {}

    @Transactional(readOnly = true)
    public Map<String,Object> detail(String id) {
        return detail(number("contributionId", id, 1, Long.MAX_VALUE));
    }

    // Được gọi cả trong transaction ghi để response lỗi cũng làm rollback.
    public Map<String,Object> detail(long id) {
        var rows = jdbc.queryForList("select * from (" + SOURCE + ") t where id=:id", Map.of("id", id));
        if (rows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND,
            "VOLUNTARY_CONTRIBUTION_NOT_FOUND", "Không tìm thấy giao dịch đóng góp tự nguyện.");
        return normalize(rows.get(0), true);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page list(Map<String,String> input) {
        int page = (int) number("page", input.getOrDefault("page", "0"), 0, Integer.MAX_VALUE);
        int size = (int) number("size", input.getOrDefault("size", "20"), 1, 100);
        Map<String,Object> args = new HashMap<>();
        List<String> clauses = new ArrayList<>();
        for (String id : List.of("householdId", "feeId", "periodId")) {
            if (input.containsKey(id)) {
                args.put(id, number(id, input.get(id), 1, Long.MAX_VALUE));
                clauses.add(id + "=:" + id);
            }
        }
        String status = input.getOrDefault("status", "");
        if (!status.isEmpty()) {
            if (!Set.of("VALID", "CANCELLED").contains(status)) throw invalid("status");
            args.put("status", status);
            clauses.add("status=:status");
        }
        LocalDate from = date(input, "fromDate");
        LocalDate to = date(input, "toDate");
        if (from != null && to != null && from.isAfter(to)) throw invalid("toDate");
        if (from != null) {
            args.put("fromDate", from.toString());
            clauses.add("date(collectedAt)>=:fromDate");
        }
        if (to != null) {
            args.put("toDate", to.toString());
            clauses.add("date(collectedAt)<=:toDate");
        }
        String source = " from (" + SOURCE + ") t"
            + (clauses.isEmpty() ? "" : " where " + String.join(" and ", clauses));
        long total = jdbc.queryForObject("select count(*)" + source, args, Long.class);
        args.put("limit", size);
        args.put("offset", (long) page * size);
        var rows = jdbc.queryForList("select *" + source
            + " order by collectedAt desc,id desc limit :limit offset :offset", args);
        return new Page(rows.stream().map(row -> normalize(row, false)).toList(),
            page, size, total, total / size + (total % size == 0 ? 0 : 1));
    }

    private static Map<String,Object> normalize(Map<String,Object> row, boolean detail) {
        row.put("collectedAt", time(row.get("collectedAt")));
        row.put("collectedBy", actor(row, "collector"));
        Actor canceller = actor(row, "canceller");
        Object cancelledAt = row.remove("cancelledAt");
        Object reason = row.remove("reason");
        if (detail) {
            row.put("cancellation", cancelledAt == null ? null
                : new Cancellation(time(cancelledAt), canceller, reason));
        } else {
            row.remove("referenceCode");
            row.remove("note");
        }
        return row;
    }

    private static Actor actor(Map<String,Object> row, String prefix) {
        return new Actor(row.remove(prefix+"Id"), row.remove(prefix+"Login"), row.remove(prefix+"Name"));
    }

    private static OffsetDateTime time(Object value) {
        LocalDateTime local = value instanceof java.sql.Timestamp stamp
            ? stamp.toLocalDateTime() : (LocalDateTime) value;
        return local.atZone(VIETNAM).toOffsetDateTime();
    }

    private static long number(String key, String raw, long min, long max) {
        try {
            if (!raw.matches("[0-9]+")) throw invalid(key);
            long n = Long.parseLong(raw);
            if (n >= min && n <= max) return n;
        } catch (NumberFormatException ex) { throw invalid(key); }
        throw invalid(key);
    }

    private static LocalDate date(Map<String,String> input, String key) {
        if (!input.containsKey(key)) return null;
        String raw = input.get(key);
        try {
            if (!raw.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw invalid(key);
            LocalDate result = LocalDate.parse(raw);
            if (result.getYear() < 1) throw invalid(key);
            return result;
        } catch (DateTimeParseException ex) { throw invalid(key); }
    }

    private static ApiException invalid(String field) {
        return ApiException.validation("Tham số tra cứu chưa hợp lệ.", Map.of(field, "Giá trị không hợp lệ."));
    }
}
