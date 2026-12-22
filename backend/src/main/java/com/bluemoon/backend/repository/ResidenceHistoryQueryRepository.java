package com.bluemoon.backend.repository;

import com.bluemoon.backend.dto.ResidenceEventType;
import com.bluemoon.backend.dto.ResidenceHistoryEventResponse;
import com.bluemoon.backend.dto.ResidenceHistoryListResponse;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ResidenceHistoryQueryRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public ResidenceHistoryQueryRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public ResidenceHistoryListResponse search(
        Long residentId,
        Long householdId,
        ResidenceEventType eventType,
        LocalDate fromDate,
        LocalDate toDate,
        int page,
        int size
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        if (residentId != null) {
            params.addValue("residentId", residentId);
        }
        if (householdId != null) {
            params.addValue("householdId", householdId);
        }
        if (fromDate != null) {
            params.addValue("fromDate", fromDate);
        }
        if (toDate != null) {
            params.addValue("toDate", toDate);
        }

        String unionSql = buildUnionSql(residentId != null, householdId != null, eventType, fromDate != null, toDate != null);
        String countSql = "SELECT COUNT(*) FROM (" + unionSql + ") AS events";

        Long countResult = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long totalElements = countResult != null ? countResult : 0L;
        int totalPages = totalElements == 0 ? 0 : (int) ((totalElements + size - 1) / size);
        long offset = (long) page * size;

        if (totalElements == 0 || offset >= totalElements) {
            return new ResidenceHistoryListResponse(List.of(), page, size, totalElements, totalPages);
        }

        params.addValue("limit", size);
        params.addValue("offset", offset);

        String pageSql = """
            SELECT
                paged.event_id,
                paged.event_type,
                paged.resident_id,
                cd.ma_cu_dan,
                cd.ho_ten,
                paged.household_id,
                hd.ma_ho,
                paged.effective_date,
                paged.end_date
            FROM (
            """ + unionSql + """
                ORDER BY effective_date DESC, type_rank DESC, event_id DESC
                LIMIT :limit OFFSET :offset
            ) AS paged
            JOIN cu_dan cd ON cd.id_cu_dan = paged.resident_id
            JOIN ho_gia_dinh hd ON hd.id_ho = paged.household_id
            ORDER BY paged.effective_date DESC, paged.type_rank DESC, paged.event_id DESC
            """;

        List<ResidenceHistoryEventResponse> items = jdbcTemplate.query(pageSql, params, (rs, rowNum) -> {
            Date effectiveDateSql = rs.getDate("effective_date");
            Date endDateSql = rs.getDate("end_date");
            return new ResidenceHistoryEventResponse(
                rs.getLong("event_id"),
                rs.getString("event_type"),
                rs.getLong("resident_id"),
                rs.getString("ma_cu_dan"),
                rs.getString("ho_ten"),
                rs.getLong("household_id"),
                rs.getString("ma_ho"),
                effectiveDateSql != null ? effectiveDateSql.toLocalDate().toString() : null,
                endDateSql != null ? endDateSql.toLocalDate().toString() : null
            );
        });

        return new ResidenceHistoryListResponse(items, page, size, totalElements, totalPages);
    }

    private String buildUnionSql(
        boolean filterResident,
        boolean filterHousehold,
        ResidenceEventType eventType,
        boolean hasFromDate,
        boolean hasToDate
    ) {
        List<String> branches = new ArrayList<>(3);

        if (eventType == null || eventType == ResidenceEventType.MOVE_IN) {
            branches.add(buildMoveInBranch(filterResident, filterHousehold, hasFromDate, hasToDate));
        }
        if (eventType == null || eventType == ResidenceEventType.MOVE_OUT) {
            branches.add(buildMoveOutBranch(filterResident, filterHousehold, hasFromDate, hasToDate));
        }
        if (eventType == null
            || eventType == ResidenceEventType.TEMPORARY_RESIDENCE
            || eventType == ResidenceEventType.TEMPORARY_ABSENCE) {
            branches.add(buildTemporaryBranch(filterResident, filterHousehold, eventType, hasFromDate, hasToDate));
        }

        return String.join("\nUNION ALL\n", branches) + "\n";
    }

    private String buildMoveInBranch(
        boolean filterResident,
        boolean filterHousehold,
        boolean hasFromDate,
        boolean hasToDate
    ) {
        StringBuilder sql = new StringBuilder("""
            SELECT
                ls.id_lich_su AS event_id,
                'MOVE_IN' AS event_type,
                ls.id_cu_dan AS resident_id,
                ls.id_ho AS household_id,
                ls.ngay_chuyen_den AS effective_date,
                CAST(NULL AS DATE) AS end_date,
                4 AS type_rank
            FROM lich_su_cu_tru ls
            WHERE 1 = 1
            """);
        if (filterResident) {
            sql.append("  AND ls.id_cu_dan = :residentId\n");
        }
        if (filterHousehold) {
            sql.append("  AND ls.id_ho = :householdId\n");
        }
        if (hasFromDate) {
            sql.append("  AND ls.ngay_chuyen_den >= :fromDate\n");
        }
        if (hasToDate) {
            sql.append("  AND ls.ngay_chuyen_den <= :toDate\n");
        }
        return sql.toString();
    }

    private String buildMoveOutBranch(
        boolean filterResident,
        boolean filterHousehold,
        boolean hasFromDate,
        boolean hasToDate
    ) {
        StringBuilder sql = new StringBuilder("""
            SELECT
                ls.id_lich_su AS event_id,
                'MOVE_OUT' AS event_type,
                ls.id_cu_dan AS resident_id,
                ls.id_ho AS household_id,
                ls.ngay_chuyen_di AS effective_date,
                CAST(NULL AS DATE) AS end_date,
                1 AS type_rank
            FROM lich_su_cu_tru ls
            WHERE ls.ngay_chuyen_di IS NOT NULL
            """);
        if (filterResident) {
            sql.append("  AND ls.id_cu_dan = :residentId\n");
        }
        if (filterHousehold) {
            sql.append("  AND ls.id_ho = :householdId\n");
        }
        if (hasFromDate) {
            sql.append("  AND ls.ngay_chuyen_di >= :fromDate\n");
        }
        if (hasToDate) {
            sql.append("  AND ls.ngay_chuyen_di <= :toDate\n");
        }
        return sql.toString();
    }

    private String buildTemporaryBranch(
        boolean filterResident,
        boolean filterHousehold,
        ResidenceEventType eventType,
        boolean hasFromDate,
        boolean hasToDate
    ) {
        StringBuilder sql = new StringBuilder("""
            SELECT
                dk.id_dang_ky AS event_id,
                CASE dk.loai_dang_ky
                    WHEN 'TAM_TRU' THEN 'TEMPORARY_RESIDENCE'
                    ELSE 'TEMPORARY_ABSENCE'
                END AS event_type,
                dk.id_cu_dan AS resident_id,
                dk.id_ho AS household_id,
                dk.ngay_bat_dau AS effective_date,
                dk.ngay_ket_thuc AS end_date,
                CASE dk.loai_dang_ky
                    WHEN 'TAM_TRU' THEN 3
                    ELSE 2
                END AS type_rank
            FROM dang_ky_tam_tru_tam_vang dk
            WHERE 1 = 1
            """);
        if (filterResident) {
            sql.append("  AND dk.id_cu_dan = :residentId\n");
        }
        if (filterHousehold) {
            sql.append("  AND dk.id_ho = :householdId\n");
        }
        if (eventType == ResidenceEventType.TEMPORARY_RESIDENCE) {
            sql.append("  AND dk.loai_dang_ky = 'TAM_TRU'\n");
        } else if (eventType == ResidenceEventType.TEMPORARY_ABSENCE) {
            sql.append("  AND dk.loai_dang_ky = 'TAM_VANG'\n");
        }
        if (hasToDate) {
            sql.append("  AND dk.ngay_bat_dau <= :toDate\n");
        }
        if (hasFromDate) {
            sql.append("  AND (dk.ngay_ket_thuc IS NULL OR dk.ngay_ket_thuc >= :fromDate)\n");
        }
        return sql.toString();
    }
}
