package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "lich_su_cu_tru")
public class ResidenceHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_lich_su")
    private Long id;

    @Column(name = "id_cu_dan", nullable = false, updatable = false)
    private Long residentId;

    @Column(name = "id_ho", nullable = false, updatable = false)
    private Long householdId;

    @Enumerated(EnumType.STRING)
    @Column(name = "quan_he_voi_chu_ho", nullable = false, length = 20)
    private RelationshipToHead relationshipToHead;

    @Column(name = "ngay_chuyen_den", nullable = false, updatable = false)
    private LocalDate moveInDate;

    @Column(name = "ngay_chuyen_di")
    private LocalDate moveOutDate;

    @Column(name = "ly_do_chuyen_di", length = 255)
    private String moveOutReason;

    @Column(name = "nguoi_ghi_nhan_id", nullable = false, updatable = false)
    private Long recordedByUserId;

    @Column(name = "tao_luc", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public ResidenceHistory() {
    }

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

    public RelationshipToHead getRelationshipToHead() {
        return relationshipToHead;
    }

    public void setRelationshipToHead(RelationshipToHead relationshipToHead) {
        this.relationshipToHead = relationshipToHead;
    }

    public LocalDate getMoveInDate() {
        return moveInDate;
    }

    public void setMoveInDate(LocalDate moveInDate) {
        this.moveInDate = moveInDate;
    }

    public LocalDate getMoveOutDate() {
        return moveOutDate;
    }

    public void setMoveOutDate(LocalDate moveOutDate) {
        this.moveOutDate = moveOutDate;
    }

    public String getMoveOutReason() {
        return moveOutReason;
    }

    public void setMoveOutReason(String moveOutReason) {
        this.moveOutReason = moveOutReason;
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
}