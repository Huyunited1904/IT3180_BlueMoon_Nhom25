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
import java.time.LocalDateTime;

@Entity
@Table(name = "ho_gia_dinh")
public class Household {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_ho")
    private Long id;

    @Column(name = "ma_ho", nullable = false, unique = true, length = 30)
    private String householdCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_can_ho", nullable = false)
    private Apartment apartment;

    @Column(name = "sdt_lien_he", nullable = false, length = 20)
    private String contactPhone;

    @Column(name = "email_lien_he", length = 120)
    private String contactEmail;

    @Enumerated(EnumType.STRING)
    @Column(
        name = "trang_thai",
        nullable = false,
        columnDefinition = "ENUM('DANG_HOAT_DONG','NGUNG_HOAT_DONG')"
    )
    private HouseholdStatus status = HouseholdStatus.DANG_HOAT_DONG;

    @Column(name = "tao_luc", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public String getHouseholdCode() {
        return householdCode;
    }

    public void setHouseholdCode(String householdCode) {
        this.householdCode = householdCode;
    }

    public Apartment getApartment() {
        return apartment;
    }

    public void setApartment(Apartment apartment) {
        this.apartment = apartment;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public HouseholdStatus getStatus() {
        return status;
    }

    public void setStatus(HouseholdStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}