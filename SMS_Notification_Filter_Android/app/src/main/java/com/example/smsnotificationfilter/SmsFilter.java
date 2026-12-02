package com.example.smsnotificationfilter;

/**
 * Pure text filter, deliberately matching only the two requested substrings.
 * Messages are not deleted, modified, logged, or transmitted.
 */
public final class SmsFilter {
    private SmsFilter() {}

    public static boolean shouldSuppress(String messageBody) {
        return messageBody != null
                && (messageBody.contains("لغو11") || messageBody.contains("لغو 11"));
    }
}
