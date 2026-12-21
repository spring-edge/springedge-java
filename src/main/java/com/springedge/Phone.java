package com.springedge;

import com.springedge.internal.Values;

import java.util.regex.Pattern;

/**
 * Cleans phone numbers into the format expected by SpringEdge's WhatsApp and SMS APIs.
 */
public final class Phone {
    private static final Pattern ALLOWED_CHARS = Pattern.compile("^\\+?[0-9 ().-]+$");
    private static final Pattern NON_DIGITS = Pattern.compile("[^0-9]");
    private static final Pattern INDIAN_MOBILE = Pattern.compile("^91[6-9][0-9]{9}$");

    private Phone() {
    }

    /**
     * Normalizes a phone number: Indian numbers become {@code 91XXXXXXXXXX}, and international numbers become
     * {@code +<country><number>}. Ten digits without a country code are treated as Indian.
     */
    public static String normalize(Object input) {
        String s;
        if (input instanceof Integer || input instanceof Long) {
            long n = ((Number) input).longValue();
            if (n > 0) {
                s = Long.toString(n);
            } else {
                throw new ValidationException("Phone number is missing");
            }
        } else if (input instanceof String) {
            s = (String) input;
        } else {
            throw new ValidationException("Phone number is missing");
        }

        String raw = Values.trim(s);
        if (raw.isEmpty()) {
            throw new ValidationException("Phone number is missing");
        }
        if (!ALLOWED_CHARS.matcher(raw).matches()) {
            throw new ValidationException("Phone number \"" + raw + "\" has characters that are not digits");
        }

        boolean international = raw.startsWith("+");
        String digits = NON_DIGITS.matcher(raw).replaceAll("");
        if (!international && digits.startsWith("00")) {
            international = true;
            digits = digits.substring(2);
        }

        if (international) {
            if (digits.length() < 8 || digits.length() > 15 || digits.startsWith("0")) {
                throw new ValidationException("Phone number \"" + raw + "\" is not a valid international number");
            }
            if (digits.length() == 12 && digits.startsWith("91")) {
                return digits;
            }
            return "+" + digits;
        }

        if (digits.length() == 10 && !digits.startsWith("0")) {
            return "91" + digits;
        }
        if (digits.length() == 11 && digits.startsWith("0") && digits.charAt(1) != '0') {
            return "91" + digits.substring(1);
        }
        if (digits.length() == 12 && digits.startsWith("91")) {
            return digits;
        }
        if (digits.length() == 13 && digits.startsWith("091")) {
            return digits.substring(1);
        }
        if (digits.length() >= 11 && digits.length() <= 15 && !digits.startsWith("0")) {
            return "+" + digits;
        }
        throw new ValidationException("Phone number \"" + raw + "\" is not a valid mobile number");
    }

    /**
     * Normalizes an Indian mobile number to {@code 91XXXXXXXXXX} and verifies that it starts with 6, 7, 8, or 9.
     */
    public static String normalizeIndianMobile(String input) {
        String normalized = normalize(input);
        if (!INDIAN_MOBILE.matcher(normalized).matches()) {
            throw new ValidationException("Phone number \"" + Values.trim(input) + "\" is not an Indian mobile number");
        }
        return normalized;
    }
}
