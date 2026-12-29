package com.example.pravin_quotation.repository;

import com.example.pravin_quotation.model.QuotationNumberSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface QuotationNumberSequenceRepository extends JpaRepository<QuotationNumberSequence, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM QuotationNumberSequence s WHERE s.id = :id")
    Optional<QuotationNumberSequence> findByIdForUpdate(@Param("id") Long id);

    @Modifying
    @Query(value = "INSERT IGNORE INTO quotation_number_sequence (id, seq_value) VALUES (:id, :lastValue)", nativeQuery = true)
    int insertIgnore(@Param("id") Long id, @Param("lastValue") Long lastValue);
}
