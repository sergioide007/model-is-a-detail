package com.codigosintetico.llmport.shared.infrastructure.logging;

import java.util.regex.Pattern;

public final class PrivateData {

    private static final int VISIBLE_TAIL = 3;
    private static final int MAX_FREE_TEXT = 200;
    private static final Pattern ALPHANUMERIC = Pattern.compile("\\p{Alnum}");
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");
    private static final Pattern SECRET = Pattern.compile("(?i)(nvapi-|AIza|sk-ant-|sk-)[\\w-]{8,}"
            + "|(bearer\\s+|api[-_]?key[\"']?\\s*[=:]\\s*[\"']?|[?&]key=)[^\\s&\"',]+");

    private PrivateData() {
    }

    public static String account(String id) {
        int hidden = Math.max(0, id.length() - VISIBLE_TAIL);
        return ALPHANUMERIC.matcher(id.substring(0, hidden)).replaceAll("*") + id.substring(hidden);
    }

    public static String freeText(String text) {
        String oneLine = CONTROL.matcher(String.valueOf(text)).replaceAll(" ");
        String redacted = SECRET.matcher(oneLine).replaceAll("[redacted]");
        return redacted.length() <= MAX_FREE_TEXT ? redacted : redacted.substring(0, MAX_FREE_TEXT) + "...";
    }
}
