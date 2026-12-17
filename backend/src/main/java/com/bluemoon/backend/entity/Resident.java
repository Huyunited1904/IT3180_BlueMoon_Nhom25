package com.bluemoon.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cu_dan")
public class Resident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cu_dan")
    private Long id;

    @Column(name = "ma_cu_dan", nullable = false, length = 30)
    private String residentCode;

    @Column(name = "ho_ten", nullable = false, length = 120)
    private String fullName;

    public Long getId() {
        return id;
    }

    public String getResidentCode() {
        return residentCode;
    }

    public String getFullName() {
        return fullName;
    }
}
