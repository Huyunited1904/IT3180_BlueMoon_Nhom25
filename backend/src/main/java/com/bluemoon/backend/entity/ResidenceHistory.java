package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cu_dan", nullable = false)
    private Resident resident;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_ho", nullable = false)
    private Household household;

    @Enumerated(EnumType.STRING)
    @Column(
        name = "quan_he_voi_chu_ho",
        nullable = false,
        columnDefinition = "ENUM('CHU_HO','VO_CHONG','CON','CHA_ME','ANH_CHI_EM','KHAC')"
    )
    private RelationshipToHead relationshipToHead;

    @Column(name = "ngay_chuyen_den", nullable = false)
    private LocalDate moveInDate;

    @Column(name = "ngay_chuyen_di")
    private LocalDate moveOutDate;

    @Column(name = "ly_do_chuyen_di", length = 255)
    private String moveOutReason;

    @Column(name = "nguoi_ghi_nhan_id", nullable = false)
    private Long recordedByUserId;

    @Column(name = "tao_luc", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public Resident getResident() {
        return resident;
    }

    public void setResident(Resident resident) {
        this.resident = resident;
    }

    public Household getHousehold() {
        return household;
    }

    public void setHousehold(Household household) {
        this.household = household;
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