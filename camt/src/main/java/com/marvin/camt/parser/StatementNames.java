package com.marvin.camt.parser;

import java.util.regex.Pattern;

/** Prepares names of bank statement files for logging, because banks put the account number in them. */
public final class StatementNames {

    /** Longer than a date (eight digits), so that the period stays readable. */
    private static final Pattern ACCOUNT_NUMBER = Pattern.compile("([A-Z]{2})?\\d{9,}");

    private StatementNames() {
    }

    /**
     * Replaces account numbers and IBANs in the text of the given value.
     *
     * @param value the file name, path or exception to log
     * @return the text without account numbers
     */
    public static String mask(Object value) {
        return ACCOUNT_NUMBER.matcher(String.valueOf(value)).replaceAll("***");
    }
}
