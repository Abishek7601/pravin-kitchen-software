package com.example.pravin_quotation.util;

import java.util.regex.Pattern;

/**
 * Shared validation rules for customer identity fields across Admin and Employee portals.
 */
public final class CustomerValidationUtils {

    private static final Pattern CUSTOMER_NAME_PATTERN =
            Pattern.compile("^[A-Za-z](?:[A-Za-z .'-]*[A-Za-z.])?$");

    private static final Pattern DIGITS_ONLY_PATTERN =
            Pattern.compile("^[0-9]+$");

    private static final Pattern INDIAN_MOBILE_PATTERN =
            Pattern.compile("^[6-9][0-9]{9}$");

    private CustomerValidationUtils() {
    }

    /**
     * Validates a customer name allowing alphabetic characters, spaces, initials (periods),
     * hyphens, and apostrophes, while rejecting digits and special symbols.
     */
    public static String validateCustomerName(String rawName) {
        String trimmed = rawName == null ? "" : rawName.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Customer name is required");
        }
        if (trimmed.length() > 150) {
            throw new IllegalArgumentException("Customer name must not exceed 150 characters.");
        }
        if (!CUSTOMER_NAME_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(
                    "Customer name must contain only alphabetic characters, spaces, initials, hyphens, or apostrophes."
            );
        }
        return trimmed;
    }

    /**
     * Validates an Indian mobile number: digits only, exact length 10, starting with 6, 7, 8, or 9.
     */
    public static String validateIndianMobileNumber(String rawPhone) {
        String trimmed = rawPhone == null ? "" : rawPhone.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Customer phone number is required");
        }
        if (!DIGITS_ONLY_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Phone number must contain numeric digits only.");
        }
        if (!INDIAN_MOBILE_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(
                    "Phone number must be a valid 10-digit Indian mobile number starting with 6, 7, 8, or 9."
            );
        }
        return trimmed;
    }

    public static boolean isValidCustomerName(String rawName) {
        try {
            validateCustomerName(rawName);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public static boolean isValidIndianMobileNumber(String rawPhone) {
        try {
            validateIndianMobileNumber(rawPhone);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
