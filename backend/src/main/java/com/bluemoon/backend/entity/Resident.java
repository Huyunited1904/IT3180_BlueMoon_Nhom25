package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "cu_dan")
public class Resident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cu_dan")
    private Long id;

    @Column(name = "ma_cu_dan", nullable = false, unique = true, length = 30)
    private String residentCode;

    @Column(name = "ho_ten", nullable = false, length = 120)
    private String fullName;

    @Column(name = "ngay_sinh")
    private LocalDate birthDate;

    @Column(name = "gioi_tinh", columnDefinition = "ENUM('NAM','NU','KHAC')")
    private String gender;

    @Column(name = "so_dinh_danh", unique = true, length = 20)
    private String identityNumber;

    @Column(name = "so_dien_thoai", length = 20)
    private String phone;

    @Column(name = "email", length = 120)
    private String email;

    @Column(name = "ghi_chu", length = 255)
    private String note;

    @Column(name = "tao_luc", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Resident() {
    }

    public Long getId() {
        return id;
    }

    public String getResidentCode() {
        return residentCode;
    }

    public void setResidentCode(String residentCode) {
        this.residentCode = residentCode;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getIdentityNumber() {
        return identityNumber;
    }

    public void setIdentityNumber(String identityNumber) {
        this.identityNumber = identityNumber;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}