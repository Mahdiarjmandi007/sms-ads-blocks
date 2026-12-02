package com.example.smsnotificationfilter;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Customizable text filter backed by SharedPreferences.
 * Messages are not deleted, modified, logged, or transmitted.
 */
public final class SmsFilter {
    private static final String PREFS_NAME = "sms_filter_prefs";
    private static final String KEY_INITIALIZED = "keywords_initialized";
    private static final String KEY_KEYWORDS = "keywords_json";
    private static final List<String> DEFAULT_KEYWORDS = Arrays.asList("لغو11", "لغو 11");

    private SmsFilter() {}

    public static synchronized List<String> getKeywords(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            List<String> defaults = new ArrayList<>(DEFAULT_KEYWORDS);
            saveKeywords(prefs, defaults);
            return defaults;
        }

        List<String> result = new ArrayList<>();
        String json = prefs.getString(KEY_KEYWORDS, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                String value = array.optString(i, "");
                if (!value.isEmpty()) {
                    result.add(value);
                }
            }
        } catch (JSONException ignored) {
            return new ArrayList<>(DEFAULT_KEYWORDS);
        }
        return result;
    }

    public static synchronized boolean addKeyword(Context context, String rawKeyword) {
        if (rawKeyword == null) return false;
        String keyword = rawKeyword.trim();
        if (keyword.isEmpty()) return false;

        List<String> keywords = getKeywords(context);
        String normalizedNew = keyword.toLowerCase(Locale.ROOT);
        for (String existing : keywords) {
            if (existing.toLowerCase(Locale.ROOT).equals(normalizedNew)) {
                return false;
            }
        }

        keywords.add(keyword);
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        saveKeywords(prefs, keywords);
        return true;
    }

    public static synchronized boolean removeKeyword(Context context, String keyword) {
        if (keyword == null) return false;
        List<String> keywords = getKeywords(context);
        boolean removed = keywords.remove(keyword);
        if (removed) {
            SharedPreferences prefs = context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            saveKeywords(prefs, keywords);
        }
        return removed;
    }

    public static boolean shouldSuppress(Context context, String messageBody) {
        return shouldSuppress(messageBody, getKeywords(context));
    }

    public static boolean shouldSuppress(String messageBody, List<String> keywords) {
        if (messageBody == null || keywords == null || keywords.isEmpty()) {
            return false;
        }
        String normalizedBody = messageBody.toLowerCase(Locale.ROOT);
        for (String keyword : keywords) {
            if (keyword != null && !keyword.isEmpty()
                    && normalizedBody.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static void saveKeywords(SharedPreferences prefs, List<String> keywords) {
        JSONArray array = new JSONArray();
        for (String keyword : keywords) {
            array.put(keyword);
        }
        prefs.edit()
                .putBoolean(KEY_INITIALIZED, true)
                .putString(KEY_KEYWORDS, array.toString())
                .apply();
    }
}
