package com.example.pravin_quotation;

import com.example.pravin_quotation.util.CalculationFormula;
import com.example.pravin_quotation.util.DimensionFormatter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class BuilderFormulaDisplayTest {

    @Test
    @DisplayName("Admin and Employee Quotation Create/Builder templates format (L + W) × H with '+' instead of '×'")
    void testBuilderTemplatesFormatAllThreeFormulasCorrectly() throws Exception {
        String adminHtml = Files.readString(Path.of("src/main/resources/templates/admin/quotation-builder.html"));
        String empHtml = Files.readString(Path.of("src/main/resources/templates/employee/quotation-builder.html"));

        for (String html : List.of(adminHtml, empHtml)) {
            assertTrue(html.contains("function formatBuilderSizeDisplay(formula, length, width, height)"),
                    "Builder template must define formatBuilderSizeDisplay");
            assertTrue(html.contains("`(L:${length} + W:${width}) \\u00d7 H:${height}`"),
                    "(L + W) × H formula must display '+' between L and W");
            assertTrue(html.contains("`L:${length} \\u00d7 H:${height}`"),
                    "L × H formula must display L × H");
            assertTrue(html.contains("`L:${length} \\u00d7 W:${width}`"),
                    "L × W formula must display L × W");
            assertFalse(html.contains("L:${safeSize.length} \\u00d7 W:${safeSize.width} \\u00d7 H:${safeSize.height}"),
                    "Must not replace '+' with '×' between L and W");
        }
    }

    @Test
    @DisplayName("All three canonical formulas compute measurements and view formatting accurately")
    void testCanonicalFormulaCalculationsAndFormatting() {
        assertEquals("L × W", CalculationFormula.normalizeFormula("L × W"));
        assertEquals("L × H", CalculationFormula.normalizeFormula("L × H"));
        assertEquals("(L + W) × H", CalculationFormula.normalizeFormula("(L + W) × H"));

        assertEquals(0, new BigDecimal("6.00").compareTo(
                CalculationFormula.calculateArea("L × W", new BigDecimal("24"), new BigDecimal("36"), BigDecimal.ZERO)));
        assertEquals(0, new BigDecimal("8.00").compareTo(
                CalculationFormula.calculateArea("L × H", new BigDecimal("24"), BigDecimal.ZERO, new BigDecimal("48"))));
        assertEquals(0, new BigDecimal("14.17").compareTo(
                CalculationFormula.calculateArea("(L + W) × H", new BigDecimal("24"), new BigDecimal("36"), new BigDecimal("34"))));

        assertEquals("L : 24 × W : 36 in.",
                DimensionFormatter.formatViewDimension("L × W", new BigDecimal("24"), new BigDecimal("36"), BigDecimal.ZERO));
        assertEquals("L : 24 × H : 48 in.",
                DimensionFormatter.formatViewDimension("L × H", new BigDecimal("24"), BigDecimal.ZERO, new BigDecimal("48")));
        assertEquals("(L : 24 + W : 36) × H : 34 in.",
                DimensionFormatter.formatViewDimension("(L + W) × H", new BigDecimal("24"), new BigDecimal("36"), new BigDecimal("34")));
    }
}
