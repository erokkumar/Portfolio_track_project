package com.portfolio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Currency-aware number formatting (Indian lakh/crore grouping for INR). */
final class Format {

    private static final Map<String, String> SYMBOLS = new HashMap<>();
    static {
        SYMBOLS.put("INR", "₹"); // ₹
        SYMBOLS.put("USD", "$");
        SYMBOLS.put("EUR", "€"); // €
        SYMBOLS.put("GBP", "£"); // £
    }

    static String currencySymbol(String code) {
        return SYMBOLS.getOrDefault(code, code + " ");
    }

    private static boolean isInr(String currency) { return "INR".equals(currency); }

    /** Group digits Indian-style, e.g. 1,23,45,678.90 */
    static String indian(double x, int decimals) {
        String sign = x < 0 ? "-" : "";
        BigDecimal bd = BigDecimal.valueOf(Math.abs(x)).setScale(decimals, RoundingMode.HALF_UP);
        String plain = bd.toPlainString();
        int dot = plain.indexOf('.');
        String whole = dot >= 0 ? plain.substring(0, dot) : plain;
        String frac = dot >= 0 ? plain.substring(dot + 1) : "";

        String grouped;
        if (whole.length() > 3) {
            String last3 = whole.substring(whole.length() - 3);
            String rest = whole.substring(0, whole.length() - 3);
            List<String> parts = new ArrayList<>();
            int idx = rest.length();
            while (idx > 2) { parts.add(0, rest.substring(idx - 2, idx)); idx -= 2; }
            if (idx > 0) parts.add(0, rest.substring(0, idx));
            grouped = String.join(",", parts) + "," + last3;
        } else {
            grouped = whole;
        }
        return decimals > 0 ? sign + grouped + "." + frac : sign + grouped;
    }

    private static String standard(double x, int decimals) {
        return String.format("%,." + decimals + "f", x);
    }

    private static String group(double x, String currency, int decimals) {
        return isInr(currency) ? indian(x, decimals) : standard(x, decimals);
    }

    static String money(Double x, String currency, String symbol) {
        return x == null ? "—" : symbol + group(x, currency, 2);
    }

    static String num(Double x, String currency, int decimals) {
        return x == null ? "—" : group(x, currency, decimals);
    }

    static String signedMoney(Double x, String currency, String symbol) {
        if (x == null) return "—";
        String sign = x >= 0 ? "+" : "−"; // − minus sign
        return sign + symbol + group(Math.abs(x), currency, 2);
    }

    static String signedPct(Double x, String currency) {
        if (x == null) return "—";
        String sign = x >= 0 ? "+" : "−";
        return sign + group(Math.abs(x), currency, 2) + "%";
    }
}
