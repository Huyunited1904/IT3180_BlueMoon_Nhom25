package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "khoan_thu")
public class Fee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_khoan_thu")
    private Long id;

    @Column(name = "ma_khoan_thu", nullable = false, unique = true, length = 30)
    private String code;

    @Column(name = "ten_khoan_thu", nullable = false, length = 120)
    private String name;

    // Giá trị lưu trong database: BAT_BUOC hoặc TU_NGUYEN.
    @Column(name = "loai_khoan_thu", nullable = false)
    private String type;

    // THEO_DIEN_TICH, CO_DINH_MOI_HO hoặc THEO_SO_TIEN_THUC_TE.
    @Column(name = "cach_tinh", nullable = false)
    private String calculationMethod;

    @Column(name = "mo_ta", length = 255)
    private String description;

    @Column(name = "dang_hoat_dong", nullable = false)
    private boolean active = true;

    // Database tự gán thời điểm tạo.
    @Column(name = "tao_luc", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Fee() {
    }

    public Long getId() {
        return id;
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

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getCalculationMethod() {
        return calculationMethod;
    }

    public void setCalculationMethod(String calculationMethod) {
        this.calculationMethod = calculationMethod;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}