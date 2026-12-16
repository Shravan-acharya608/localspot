package com.foodspot.common;

import java.util.Locale;

public final class InputSanitizer {

    private InputSanitizer() {}

    public static String cleanText(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("\\s+", " ");
    }

    public static String normalizeEmail(String email) {
        return cleanText(email).toLowerCase(Locale.ROOT);
    }

    public static String normalizePhone(String phone) {
        if (phone == null) return "";
        String digits = phone.replaceAll("[^0-9+]", "");
        return digits.trim();
    }

    public static String slugify(String input, String fallback) {
        String s = cleanText(input).toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        return s.isEmpty() ? fallback : s;
    }

    public static String maskPhone(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        if (digits.length() < 4) return "****";
        return "******" + digits.substring(digits.length() - 4);
    }
}
