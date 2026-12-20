package com.bluemoon.backend.repository;

import com.bluemoon.backend.entity.Apartment;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApartmentRepository extends JpaRepository<Apartment, Long> {

    Optional<Apartment> findByApartmentCode(String apartmentCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Apartment a WHERE a.apartmentCode = :apartmentCode")
    Optional<Apartment> findByApartmentCodeForUpdate(@Param("apartmentCode") String apartmentCode);
}