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
import java.time.LocalDateTime;

@Entity
@Table(
    name = "giao_dich_thu",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_giao_dich_ma",
            columnNames = "ma_giao_dich"
        ),
        @UniqueConstraint(
            name = "uq_giao_dich_request",
            columnNames = "request_id"
        )
    }
)
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_giao_dich")
    private Long id;

    @Column(
        name = "ma_giao_dich",
        nullable = false,
        length = 40,
        updatable = false
    )
    private String transactionCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_khoan_phai_thu", updatable = false)
    private Receivable receivable;

    @Column(name = "id_ho", nullable = false, updatable = false)
    private Long householdId;

    @Column(name = "id_khoan_thu", nullable = false, updatable = false)
    private Long feeId;

    @Column(name = "id_ky_thu", nullable = false, updatable = false)
    private Long periodId;

    @Column(
        name = "so_tien",
        nullable = false,
        precision = 15,
        scale = 2,
        updatable = false
    )
    private BigDecimal amount;

    @Column(name = "ngay_thu", nullable = false, updatable = false)
    private LocalDateTime collectedAt;

    @Column(
        name = "hinh_thuc_thu",
        nullable = false,
        length = 20,
        updatable = false
    )
    private String paymentMethod;

    @Column(
        name = "ma_tham_chieu",
        length = 80,
        updatable = false
    )
    private String referenceCode;

    @Column(
        name = "request_id",
        nullable = false,
        length = 80,
        updatable = false
    )
    private String requestId;

    @Column(name = "ghi_chu", length = 255, updatable = false)
    private String note;

    @Column(name = "nguoi_thu_id", nullable = false, updatable = false)
    private Long collectedById;

    @Column(
        name = "tao_luc",
        nullable = false,
        insertable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    public PaymentTransaction() {
    }

    public Long getId() {
        return id;
    }

    public String getTransactionCode() {
        return transactionCode;
    }

    public void setTransactionCode(String transactionCode) {
        this.transactionCode = transactionCode;
    }

    public Receivable getReceivable() {
        return receivable;
    }

    public void setReceivable(Receivable receivable) {
        this.receivable = receivable;
    }

    public Long getHouseholdId() {
        return householdId;
    }

    public void setHouseholdId(Long householdId) {
        this.householdId = householdId;
    }

    public Long getFeeId() {
        return feeId;
    }

    public void setFeeId(Long feeId) {
        this.feeId = feeId;
    }

    public Long getPeriodId() {
        return periodId;
    }

    public void setPeriodId(Long periodId) {
        this.periodId = periodId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public LocalDateTime getCollectedAt() {
        return collectedAt;
    }

    public void setCollectedAt(LocalDateTime collectedAt) {
        this.collectedAt = collectedAt;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getReferenceCode() {
        return referenceCode;
    }

    public void setReferenceCode(String referenceCode) {
        this.referenceCode = referenceCode;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Long getCollectedById() {
        return collectedById;
    }

    public void setCollectedById(Long collectedById) {
        this.collectedById = collectedById;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}