package com.bluemoon.backend.repository;

import java.math.BigDecimal;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class FinancialStatisticsRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public FinancialStatisticsRepository(
        NamedParameterJdbcTemplate jdbcTemplate
    ) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public StatisticsTotals getTotals(
        Long householdId,
        Long feeId,
        Long periodId
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource();

        String mandatoryFilters = buildFilters(
            "r", householdId, feeId, periodId, params
        );

        String voluntaryFilters = buildFilters(
            "t", householdId, feeId, periodId, params
        );

        String sql = """
            SELECT
                m.amount_due,
                m.paid_amount,
                m.amount_due - m.paid_amount AS remaining_amount,
                v.voluntary_amount
            FROM (
                SELECT
                    COALESCE(SUM(r.so_tien_phai_thu), 0) AS amount_due,
                    COALESCE(SUM(r.so_tien_da_thu_noi_bo), 0) AS paid_amount
                FROM khoan_phai_thu r
                JOIN khoan_thu f
                    ON f.id_khoan_thu = r.id_khoan_thu
                WHERE f.loai_khoan_thu = 'BAT_BUOC'
                %s
            ) m
            CROSS JOIN (
                SELECT
                    COALESCE(SUM(t.so_tien), 0) AS voluntary_amount
                FROM giao_dich_thu t
                JOIN khoan_thu f
                    ON f.id_khoan_thu = t.id_khoan_thu
                WHERE f.loai_khoan_thu = 'TU_NGUYEN'
                  AND t.id_khoan_phai_thu IS NULL
                  AND NOT EXISTS (
                      SELECT 1
                      FROM huy_giao_dich c
                      WHERE c.id_giao_dich = t.id_giao_dich
                  )
                %s
            ) v
            """.formatted(mandatoryFilters, voluntaryFilters);

        return jdbcTemplate.queryForObject(
            sql,
            params,
            (rs, rowNum) -> new StatisticsTotals(
                rs.getBigDecimal("amount_due"),
                rs.getBigDecimal("paid_amount"),
                rs.getBigDecimal("remaining_amount"),
                rs.getBigDecimal("voluntary_amount")
            )
        );
    }

    private String buildFilters(
        String alias,
        Long householdId,
        Long feeId,
        Long periodId,
        MapSqlParameterSource params
    ) {
        StringBuilder filters = new StringBuilder();

        if (householdId != null) {
            filters.append(" AND ")
                .append(alias)
                .append(".id_ho = :householdId");
            params.addValue("householdId", householdId);
        }

        if (feeId != null) {
            filters.append(" AND ")
                .append(alias)
                .append(".id_khoan_thu = :feeId");
            params.addValue("feeId", feeId);
        }

        if (periodId != null) {
            filters.append(" AND ")
                .append(alias)
                .append(".id_ky_thu = :periodId");
            params.addValue("periodId", periodId);
        }

        return filters.toString();
    }

    public record StatisticsTotals(
        BigDecimal amountDue,
        BigDecimal paidAmount,
        BigDecimal remainingAmount,
        BigDecimal voluntaryAmount
    ) {
    }
}