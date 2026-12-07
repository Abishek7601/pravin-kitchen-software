package com.example.pravin_quotation.util;

import com.example.pravin_quotation.model.PricingMode;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Display formatter for material names in Quotation Details pages and PDFs.
 * Removes bracketed grade labels (e.g., (Premium), (Middle), (Standard), (Economy))
 * while preserving original material capitalization, other meaningful bracketed text,
 * and unavailable-material status messages.
 */
@Component("materialFormatter")
public class MaterialNameFormatter {

    private static final Pattern GRADE_BRACKET_PATTERN;

    static {
        Set<String> gradeTokens = new LinkedHashSet<>();
        for (PricingMode mode : PricingMode.values()) {
            gradeTokens.add(Pattern.quote(mode.name()));
        }
        gradeTokens.add("PREMIUM");
        gradeTokens.add("MIDDLE");
        gradeTokens.add("STANDARD");
        gradeTokens.add("ECONOMY");
        gradeTokens.add("MIDDLE\\s*/\\s*STANDARD");
        GRADE_BRACKET_PATTERN = Pattern.compile(
                "\\s*\\(\\s*(?:" + String.join("|", gradeTokens) + ")\\s*\\)",
                Pattern.CASE_INSENSITIVE
        );
    }

    public static String stripGradeLabel(String materialName) {
        if (materialName == null) {
            return "";
        }
        String trimmed = materialName.trim();
        if (trimmed.isEmpty() || trimmed.regionMatches(true, 0, "Material Unavailable", 0, "Material Unavailable".length())) {
            return trimmed;
        }
        String cleaned = GRADE_BRACKET_PATTERN.matcher(trimmed).replaceAll("").trim();
        return cleaned.replaceAll("\\s{2,}", " ");
    }

    public static String formatDisplayMaterialName(String materialName) {
        String cleaned = stripGradeLabel(materialName);
        return cleaned.isEmpty() ? "N/A" : cleaned;
    }
}
