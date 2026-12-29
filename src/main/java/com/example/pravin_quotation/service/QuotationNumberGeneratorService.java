package com.example.pravin_quotation.service;

import com.example.pravin_quotation.model.QuotationNumberSequence;
import com.example.pravin_quotation.repository.QuotationNumberSequenceRepository;
import com.example.pravin_quotation.repository.QuotationRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Single shared backend service generating monotonically increasing global quotation numbers
 * across both Admin and Employee workflows without reusing deleted quotation numbers.
 */
@Service
public class QuotationNumberGeneratorService {

    private static final Pattern SEQUENCE_NUMBER_PATTERN =
            Pattern.compile("^(?:QT-)?(\\d{1,9})(?:-(?:PREMIUM|MIDDLE|ECONOMY|MID|ECO))?$", Pattern.CASE_INSENSITIVE);

    private final QuotationNumberSequenceRepository sequenceRepository;
    private final QuotationRepository quotationRepository;

    public QuotationNumberGeneratorService(
            QuotationNumberSequenceRepository sequenceRepository,
            QuotationRepository quotationRepository) {
        this.sequenceRepository = sequenceRepository;
        this.quotationRepository = quotationRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void initializeSequenceOnStartup() {
        ensureSequenceInitialized();
    }

    /**
     * Atomically reserves and persists the next global sequential quotation number
     * using a database row-level pessimistic write lock.
     */
    @Transactional
    public String generateNextQuotationNumber() {
        QuotationNumberSequence seq = lockOrInitializeSequence();
        long maxExisting = findMaxExistingSequenceValue();
        long nextVal = Math.max(seq.getLastValue() != null ? seq.getLastValue() : 0L, maxExisting) + 1L;

        String candidate;
        do {
            candidate = formatQuotationNumber(nextVal);
            if (!quotationRepository.existsByQuotationNumber(candidate)) {
                break;
            }
            nextVal++;
        } while (true);

        seq.setLastValue(nextVal);
        sequenceRepository.saveAndFlush(seq);
        return candidate;
    }

    /**
     * Non-mutating preview of the next expected quotation number for display in creation forms.
     */
    @Transactional(readOnly = true)
    public String previewNextQuotationNumber() {
        long currentSeq = sequenceRepository.findById(QuotationNumberSequence.GLOBAL_SEQUENCE_ID)
                .map(QuotationNumberSequence::getLastValue)
                .orElse(0L);
        long maxExisting = findMaxExistingSequenceValue();
        long nextVal = Math.max(currentSeq, maxExisting) + 1L;

        String candidate = formatQuotationNumber(nextVal);
        while (quotationRepository.existsByQuotationNumber(candidate)) {
            nextVal++;
            candidate = formatQuotationNumber(nextVal);
        }
        return candidate;
    }

    private QuotationNumberSequence lockOrInitializeSequence() {
        QuotationNumberSequence seq = sequenceRepository
                .findByIdForUpdate(QuotationNumberSequence.GLOBAL_SEQUENCE_ID)
                .orElse(null);
        if (seq == null) {
            ensureSequenceInitialized();
            seq = sequenceRepository.findByIdForUpdate(QuotationNumberSequence.GLOBAL_SEQUENCE_ID)
                    .orElseGet(() -> sequenceRepository.saveAndFlush(
                            new QuotationNumberSequence(QuotationNumberSequence.GLOBAL_SEQUENCE_ID, findMaxExistingSequenceValue())));
        }
        return seq;
    }

    private void ensureSequenceInitialized() {
        long maxExisting = findMaxExistingSequenceValue();
        sequenceRepository.insertIgnore(QuotationNumberSequence.GLOBAL_SEQUENCE_ID, maxExisting);
    }

    public long findMaxExistingSequenceValue() {
        List<String> existingNumbers = quotationRepository.findAllQuotationNumbers();
        long max = 0L;
        if (existingNumbers != null) {
            for (String num : existingNumbers) {
                Long parsed = extractSequenceValue(num);
                if (parsed != null && parsed > max) {
                    max = parsed;
                }
            }
        }
        return max;
    }

    public static Long extractSequenceValue(String quotationNumber) {
        if (quotationNumber == null || quotationNumber.isBlank()) {
            return null;
        }
        String trimmed = quotationNumber.trim();
        Matcher m = SEQUENCE_NUMBER_PATTERN.matcher(trimmed);
        if (m.matches()) {
            try {
                long val = Long.parseLong(m.group(1));
                if (val >= 0 && val < 1_000_000_000L) {
                    return val;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    public static String formatQuotationNumber(long value) {
        return String.format("QT-%05d", value);
    }
}
