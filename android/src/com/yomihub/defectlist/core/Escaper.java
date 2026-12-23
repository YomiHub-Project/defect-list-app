package com.yomihub.defectlist.core;

import java.util.Locale;
import java.util.Set;

/**
 * Escaping and sanitization helpers for HTML, XML 1.0, Excel sheet names,
 * and filesystem-safe filename fragments.
 */
public final class Escaper {

    private Escaper() {
    }

    public static String html(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&':
                    sb.append("&amp;");
                    break;
                case '<':
                    sb.append("&lt;");
                    break;
                case '>':
                    sb.append("&gt;");
                    break;
                case '"':
                    sb.append("&quot;");
                    break;
                case '\'':
                    sb.append("&#39;");
                    break;
                default:
                    sb.append(c);
                    break;
            }
        }
        return sb.toString();
    }

    public static String xml(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        int len = s.length();
        StringBuilder sb = new StringBuilder(len + 16);
        int i = 0;
        while (i < len) {
            int cp = s.codePointAt(i);
            int charCount = Character.charCount(cp);
            i += charCount;
            if (!isValidXml10CodePoint(cp)) {
                continue;
            }
            if (cp == '&') {
                sb.append("&amp;");
            } else if (cp == '<') {
                sb.append("&lt;");
            } else if (cp == '>') {
                sb.append("&gt;");
            } else if (cp == '"') {
                sb.append("&quot;");
            } else if (cp == '\'') {
                sb.append("&apos;");
            } else if (charCount == 1) {
                sb.append((char) cp);
            } else {
                sb.appendCodePoint(cp);
            }
        }
        return sb.toString();
    }

    private static boolean isValidXml10CodePoint(int cp) {
        return cp == 0x9
                || cp == 0xA
                || cp == 0xD
                || (cp >= 0x20 && cp <= 0xD7FF)
                || (cp >= 0xE000 && cp <= 0xFFFD)
                || (cp >= 0x10000 && cp <= 0x10FFFF);
    }

    public static String sanitizeSheetName(String name, Set<String> used) {
        String raw = name == null ? "" : name;
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c < 0x20 || c == ':' || c == '\\' || c == '/' || c == '?' || c == '*' || c == '[' || c == ']') {
                sb.append(' ');
            } else {
                sb.append(c);
            }
        }
        String cleaned = sb.toString().trim();
        while (cleaned.startsWith("'")) {
            cleaned = cleaned.substring(1).trim();
        }
        while (cleaned.endsWith("'")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
        if (cleaned.isEmpty()) {
            cleaned = "Sheet";
        }
        String base = truncateUtf16(cleaned, 31);
        while (base.endsWith("'")) {
            base = base.substring(0, base.length() - 1).trim();
        }
        if (base.isEmpty()) {
            base = "Sheet";
        }

        if (used == null) {
            return base;
        }
        String candidate = base;
        int n = 2;
        while (containsIgnoreCase(used, candidate)) {
            String suffix = " (" + n + ")";
            int maxBase = 31 - suffix.length();
            String prefix = truncateUtf16(base, maxBase);
            while (prefix.endsWith("'")) {
                prefix = prefix.substring(0, prefix.length() - 1);
            }
            candidate = prefix + suffix;
            n++;
        }
        used.add(candidate);
        return candidate;
    }

    private static boolean containsIgnoreCase(Set<String> used, String candidate) {
        String lower = candidate.toLowerCase(Locale.US);
        for (String existing : used) {
            if (existing != null && existing.toLowerCase(Locale.US).equals(lower)) {
                return true;
            }
        }
        return false;
    }

    private static String truncateUtf16(String s, int maxChars) {
        if (s.length() <= maxChars) {
            return s;
        }
        int end = maxChars;
        if (end > 0 && Character.isHighSurrogate(s.charAt(end - 1))) {
            end--;
        }
        return s.substring(0, end);
    }

    public static String safeFilenamePart(String s) {
        if (s == null) {
            return "untitled";
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7F
                    || c == '<' || c == '>' || c == ':' || c == '"'
                    || c == '/' || c == '\\' || c == '|' || c == '?' || c == '*') {
                sb.append('_');
            } else {
                sb.append(c);
            }
        }
        String cleaned = sb.toString().trim();
        while (cleaned.endsWith(".") || cleaned.endsWith(" ")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        if (cleaned.isEmpty() || ".".equals(cleaned) || "..".equals(cleaned)) {
            return "untitled";
        }
        return cleaned;
    }
}
