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
    name = "ky_thu",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_ky_thu_ma",
            columnNames = {"id_khoan_thu", "ma_ky_thu"}
        ),
        @UniqueConstraint(
            name = "uq_ky_thu_khoan_thu_id",
            columnNames = {"id_khoan_thu", "id_ky_thu"}
        )
    }
)
public class FeePeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_ky_thu")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_khoan_thu", nullable = false)
    private Fee fee;

    @Column(name = "ma_ky_thu", nullable = false, length = 30)
    private String code;

    @Column(name = "ten_ky_thu", nullable = false, length = 120)
    private String name;

    @Column(name = "ngay_bat_dau", nullable = false)
    private LocalDate startDate;

    @Column(name = "ngay_ket_thuc", nullable = false)
    private LocalDate endDate;

    @Column(name = "han_dong", nullable = false)
    private LocalDate dueDate;

    @Column(name = "don_gia_ap_dung", precision = 15, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "don_vi_tinh", length = 30)
    private String unit;

    // Giá trị database: CHUAN_BI, DANG_THU hoặc DA_KET_THUC.
    @Column(name = "trang_thai", nullable = false)
    private String status = "CHUAN_BI";

    @Column(name = "tao_luc", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public FeePeriod() {
    }

    public Long getId() {
        return id;
    }

    public Fee getFee() {
        return fee;
    }

    public void setFee(Fee fee) {
        this.fee = fee;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}