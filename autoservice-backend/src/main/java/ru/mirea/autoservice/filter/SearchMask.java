package ru.mirea.autoservice.filter;

import java.util.Locale;
import java.util.regex.Pattern;








public final class SearchMask {
    private SearchMask() {
    }

    
    public static String pattern(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) return "%";
        String escaped = value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        if (value.indexOf('*') >= 0 || value.indexOf('?') >= 0) {
            return escaped.replace("*", "%").replace("?", "_").toLowerCase(Locale.ROOT);
        }
        return ("%" + escaped + "%").toLowerCase(Locale.ROOT);
    }

    
    public static boolean matches(String value, String rawMask) {
        String mask = rawMask == null ? "" : rawMask.trim();
        if (mask.isEmpty()) return true;
        String text = value == null ? "" : value;
        if (mask.indexOf('*') < 0 && mask.indexOf('?') < 0) {
            return text.toLowerCase(Locale.ROOT).contains(mask.toLowerCase(Locale.ROOT));
        }
        StringBuilder regex = new StringBuilder("(?is).*");
        StringBuilder literal = new StringBuilder();
        for (char ch : mask.toCharArray()) {
            if (ch == '*' || ch == '?') {
                if (literal.length() > 0) {
                    regex.append(Pattern.quote(literal.toString()));
                    literal.setLength(0);
                }
                regex.append(ch == '*' ? ".*" : ".");
            } else {
                literal.append(ch);
            }
        }
        if (literal.length() > 0) regex.append(Pattern.quote(literal.toString()));
        regex.append(".*");
        return text.matches(regex.toString());
    }
}
