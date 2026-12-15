package com.bank.crm.common;

public final class PhoneMaskUtil {

    private PhoneMaskUtil() {
    }

    public static String mask(String phone) {
        if (phone == null || phone.isBlank()) {
            return "";
        }
        String trimmed = phone.trim();
        if (trimmed.length() >= 7) {
            return trimmed.substring(0, 3) + "****" + trimmed.substring(trimmed.length() - 4);
        }
        if (trimmed.length() >= 4) {
            return trimmed.substring(0, 1) + "**" + trimmed.substring(trimmed.length() - 1);
        }
        return "****";
    }
}
