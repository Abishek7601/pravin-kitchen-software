package com.example.pravin_quotation.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "quotation_number_sequence")
public class QuotationNumberSequence {

    public static final Long GLOBAL_SEQUENCE_ID = 1L;

    @Id
    private Long id = GLOBAL_SEQUENCE_ID;

    @Column(name = "seq_value", nullable = false)
    private Long lastValue = 0L;

    public QuotationNumberSequence() {
    }

    public QuotationNumberSequence(Long id, Long lastValue) {
        this.id = id;
        this.lastValue = lastValue != null ? lastValue : 0L;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getLastValue() {
        return lastValue;
    }

    public void setLastValue(Long lastValue) {
        this.lastValue = lastValue != null ? lastValue : 0L;
    }
}
