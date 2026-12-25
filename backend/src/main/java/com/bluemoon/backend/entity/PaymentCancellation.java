package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "huy_giao_dich",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_huy_moi_giao_dich_mot_lan",
            columnNames = "id_giao_dich"
        )
    }
)
public class PaymentCancellation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_huy_giao_dich")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "id_giao_dich",
        nullable = false,
        updatable = false
    )
    private PaymentTransaction transaction;

    @Column(
        name = "nguoi_huy_id",
        nullable = false,
        updatable = false
    )
    private Long cancelledById;

    @Column(
        name = "thoi_diem_huy",
        nullable = false,
        updatable = false
    )
    private LocalDateTime cancelledAt;

    @Column(
        name = "ly_do_huy",
        nullable = false,
        length = 500,
        updatable = false
    )
    private String reason;

    public PaymentCancellation() {
    }

    public Long getId() {
        return id;
    }

    public PaymentTransaction getTransaction() {
        return transaction;
    }

    public void setTransaction(PaymentTransaction transaction) {
        this.transaction = transaction;
    }

    public Long getCancelledById() {
        return cancelledById;
    }

    public void setCancelledById(Long cancelledById) {
        this.cancelledById = cancelledById;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}