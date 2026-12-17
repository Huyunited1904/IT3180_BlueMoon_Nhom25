package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "can_ho")
public class Apartment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_can_ho")
    private Long id;

    @Column(name = "ma_can_ho", nullable = false, length = 30)
    private String apartmentCode;

    public Long getId() {
        return id;
    }

    public String getApartmentCode() {
        return apartmentCode;
    }
}
