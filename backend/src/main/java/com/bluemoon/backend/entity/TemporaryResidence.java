package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "dang_ky_tam_tru_tam_vang")
public class TemporaryResidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_dang_ky")
    private Long id;

    @Column(name = "id_cu_dan", nullable = false, updatable = false)
    private Long residentId;

    @Column(name = "id_ho", nullable = false, updatable = false)
    private Long householdId;

    @Enumerated(EnumType.STRING)
    @Column(name = "loai_dang_ky", nullable = false, length = 20, updatable = false)
    private TemporaryRecordType recordType;

    @Column(name = "ngay_bat_dau", nullable = false, updatable = false)
    private LocalDate startDate;

    @Column(name = "ngay_ket_thuc")
    private LocalDate endDate;

    @Column(name = "dia_chi_lien_quan", length = 255)
    private String locationAddress;

    @Column(name = "ly_do", length = 255)
    private String reason;

    @Column(name = "nguoi_ghi_nhan_id", nullable = false, updatable = false)
    private Long recordedByUserId;

    @Column(name = "tao_luc", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public Long getId() {
        return id;
    }

    public Long getResidentId() {
        return residentId;
    }

    public void setResidentId(Long residentId) {
        this.residentId = residentId;
    }

    public Long getHouseholdId() {
        return householdId;
    }

    public void setHouseholdId(Long householdId) {
        this.householdId = householdId;
    }

    public TemporaryRecordType getRecordType() {
        return recordType;
    }

    public void setRecordType(TemporaryRecordType recordType) {
        this.recordType = recordType;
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

    public String getLocationAddress() {
        return locationAddress;
    }

    public void setLocationAddress(String locationAddress) {
        this.locationAddress = locationAddress;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Long getRecordedByUserId() {
        return recordedByUserId;
    }

    public void setRecordedByUserId(Long recordedByUserId) {
        this.recordedByUserId = recordedByUserId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
