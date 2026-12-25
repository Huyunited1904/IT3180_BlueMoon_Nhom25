package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "khoan_phai_thu",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_khoan_phai_thu_theo_ho_khoan_ky",
            columnNames = {"id_ho", "id_khoan_thu", "id_ky_thu"}
        ),
        @UniqueConstraint(
            name = "uq_kpt_context",
            columnNames = {
                "id_khoan_phai_thu",
                "id_ho",
                "id_khoan_thu",
                "id_ky_thu"
            }
        )
    }
)
public class Receivable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_khoan_phai_thu")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_ho", nullable = false, updatable = false)
    private Household household;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_khoan_thu", nullable = false, updatable = false)
    private Fee fee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_ky_thu", nullable = false, updatable = false)
    private FeePeriod period;

    @Column(
        name = "dien_tich_ap_dung",
        precision = 9,
        scale = 2,
        updatable = false
    )
    private BigDecimal areaApplied;

    @Column(
        name = "don_gia_ap_dung",
        nullable = false,
        precision = 15,
        scale = 2,
        updatable = false
    )
    private BigDecimal unitPriceApplied;

    @Column(
        name = "so_tien_phai_thu",
        nullable = false,
        precision = 15,
        scale = 2,
        updatable = false
    )
    private BigDecimal amountDue;

    @Column(
        name = "so_tien_da_thu_noi_bo",
        nullable = false,
        precision = 15,
        scale = 2,
        insertable = false,
        updatable = false
    )
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Column(
        name = "han_dong_ap_dung",
        nullable = false,
        updatable = false
    )
    private LocalDate dueDate;

    @Column(name = "ghi_chu", length = 255)
    private String note;

    @Column(
        name = "nguoi_lap_id",
        nullable = false,
        updatable = false
    )
    private Long createdById;

    @Column(
        name = "tao_luc",
        nullable = false,
        insertable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    public Receivable() {
    }

    public Long getId() {
        return id;
    }

    public Household getHousehold() {
        return household;
    }

    public void setHousehold(Household household) {
        this.household = household;
    }

    public Fee getFee() {
        return fee;
    }

    public void setFee(Fee fee) {
        this.fee = fee;
    }

    public FeePeriod getPeriod() {
        return period;
    }

    public void setPeriod(FeePeriod period) {
        this.period = period;
    }

    public BigDecimal getAreaApplied() {
        return areaApplied;
    }

    public void setAreaApplied(BigDecimal areaApplied) {
        this.areaApplied = areaApplied;
    }

    public BigDecimal getUnitPriceApplied() {
        return unitPriceApplied;
    }

    public void setUnitPriceApplied(BigDecimal unitPriceApplied) {
        this.unitPriceApplied = unitPriceApplied;
    }

    public BigDecimal getAmountDue() {
        return amountDue;
    }

    public void setAmountDue(BigDecimal amountDue) {
        this.amountDue = amountDue;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Long getCreatedById() {
        return createdById;
    }

    public void setCreatedById(Long createdById) {
        this.createdById = createdById;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}