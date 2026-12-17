package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ho_gia_dinh")
public class Household {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_ho")
    private Long id;

    @Column(name = "ma_ho", nullable = false, length = 30)
    private String householdCode;

    @Column(name = "id_can_ho", nullable = false)
    private Long apartmentId;

    @Column(name = "trang_thai", nullable = false, length = 20)
    private String status;

    public Long getId() {
        return id;
    }

    public String getHouseholdCode() {
        return householdCode;
    }

    public Long getApartmentId() {
        return apartmentId;
    }

    public String getStatus() {
        return status;
    }
}
