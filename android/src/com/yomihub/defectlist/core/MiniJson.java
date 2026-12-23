package com.yomihub.defectlist.core;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure UTF-8 JSON parser and serializer.
 * Numbers without '.', 'e', or 'E' are always parsed as Long; numbers with
 * '.', 'e', or 'E' are parsed as Double. Objects use LinkedHashMap.
 */
public final class MiniJson {

    private static final int MAX_DEPTH = 512;

    private MiniJson() {
    }

    public static Object parse(String json) {
        if (json == null) {
            throw new IllegalArgumentException("Chuỗi JSON không được null");
        }
        Parser parser = new Parser(json);
        parser.skipWhitespace();
        if (parser.isAtEnd()) {
            throw new IllegalArgumentException("Chuỗi JSON rỗng");
        }
        Object value = parser.parseValue(0);
        parser.skipWhitespace();
        if (!parser.isAtEnd()) {
            throw new IllegalArgumentException("Có ký tự thừa sau dữ liệu JSON tại vị trí " + parser.pos);
        }
        return value;
    }

    public static String stringify(Object value) {
        StringBuilder sb = new StringBuilder(256);
        writeValue(value, sb);
        return sb.toString();
    }

    private static void writeValue(Object value, StringBuilder sb) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof Boolean) {
            sb.append(((Boolean) value).booleanValue() ? "true" : "false");
        } else if (value instanceof String) {
            writeString((String) value, sb);
        } else if (value instanceof Long || value instanceof Integer || value instanceof Short || value instanceof Byte) {
            sb.append(((Number) value).longValue());
        } else if (value instanceof Double) {
            double d = ((Double) value).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                throw new IllegalArgumentException("Không thể mã hóa số NaN hoặc Infinity sang JSON");
            }
            sb.append(value.toString());
        } else if (value instanceof Float) {
            float f = ((Float) value).floatValue();
            if (Float.isNaN(f) || Float.isInfinite(f)) {
                throw new IllegalArgumentException("Không thể mã hóa số NaN hoặc Infinity sang JSON");
            }
            sb.append(value.toString());
        } else if (value instanceof Number) {
            String s = value.toString();
            sb.append(s);
        } else if (value instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) value;
            sb.append('{');
            boolean first = true;
            Iterator<? extends Map.Entry<?, ?>> it = map.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<?, ?> entry = it.next();
                if (!first) {
                    sb.append(',');
                }
                first = false;
                Object key = entry.getKey();
                if (!(key instanceof String)) {
                    throw new IllegalArgumentException("Khóa đối tượng JSON phải là chuỗi");
                }
                writeString((String) key, sb);
                sb.append(':');
                writeValue(entry.getValue(), sb);
            }
            sb.append('}');
        } else if (value instanceof Collection) {
            Collection<?> col = (Collection<?>) value;
            sb.append('[');
            boolean first = true;
            for (Object item : col) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                writeValue(item, sb);
            }
            sb.append(']');
        } else if (value.getClass().isArray()) {
            int len = Array.getLength(value);
            sb.append('[');
            for (int i = 0; i < len; i++) {
                if (i > 0) {
                    sb.append(',');
                }
                writeValue(Array.get(value, i), sb);
            }
            sb.append(']');
        } else {
            throw new IllegalArgumentException("Kiểu dữ liệu không được hỗ trợ trong JSON: " + value.getClass().getName());
        }
    }

    private static void writeString(String s, StringBuilder sb) {
        sb.append('"');
        int len = s.length();
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append("\\u00");
                        sb.append(HEX_DIGITS[(c >>> 4) & 0xF]);
                        sb.append(HEX_DIGITS[c & 0xF]);
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        sb.append('"');
    }

    private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();

    private static final class Parser {
        final String src;
        final int len;
        int pos;

        Parser(String src) {
            this.src = src;
            this.len = src.length();
            this.pos = 0;
        }

        boolean isAtEnd() {
            return pos >= len;
        }

        char peek() {
            return src.charAt(pos);
        }

        void skipWhitespace() {
            while (pos < len) {
                char c = src.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        Object parseValue(int depth) {
            if (depth > MAX_DEPTH) {
                throw new IllegalArgumentException("JSON lồng nhau quá sâu");
            }
            skipWhitespace();
            if (isAtEnd()) {
                throw new IllegalArgumentException("Kết thúc JSON bất ngờ tại vị trí " + pos);
            }
            char c = peek();
            if (c == '{') {
                return parseObject(depth + 1);
            }
            if (c == '[') {
                return parseArray(depth + 1);
            }
            if (c == '"') {
                return parseString();
            }
            if (c == 't') {
                expectLiteral("true");
                return Boolean.TRUE;
            }
            if (c == 'f') {
                expectLiteral("false");
                return Boolean.FALSE;
            }
            if (c == 'n') {
                expectLiteral("null");
                return null;
            }
            if (c == '-' || (c >= '0' && c <= '9')) {
                return parseNumber();
            }
            throw new IllegalArgumentException("Ký tự JSON không hợp lệ '" + c + "' tại vị trí " + pos);
        }

        void expectLiteral(String literal) {
            int l = literal.length();
            if (pos + l > len) {
                throw new IllegalArgumentException("Chuỗi literal JSON bị cắt tại vị trí " + pos);
            }
            for (int i = 0; i < l; i++) {
                if (src.charAt(pos + i) != literal.charAt(i)) {
                    throw new IllegalArgumentException("Literal JSON không hợp lệ tại vị trí " + pos);
                }
            }
            pos += l;
        }

        Map<String, Object> parseObject(int depth) {
            pos++; // skip '{'
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            skipWhitespace();
            if (!isAtEnd() && peek() == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                if (isAtEnd() || peek() != '"') {
                    throw new IllegalArgumentException("Thiếu khóa chuỗi trong đối tượng JSON tại vị trí " + pos);
                }
                String key = parseString();
                skipWhitespace();
                if (isAtEnd() || peek() != ':') {
                    throw new IllegalArgumentException("Thiếu dấu ':' trong đối tượng JSON tại vị trí " + pos);
                }
                pos++; // skip ':'
                Object val = parseValue(depth);
                map.put(key, val);
                skipWhitespace();
                if (isAtEnd()) {
                    throw new IllegalArgumentException("Thiếu dấu '}' đóng đối tượng JSON");
                }
                char next = peek();
                if (next == '}') {
                    pos++;
                    return map;
                }
                if (next == ',') {
                    pos++;
                } else {
                    throw new IllegalArgumentException("Mong đợi ',' hoặc '}' trong đối tượng JSON tại vị trí " + pos);
                }
            }
        }

        List<Object> parseArray(int depth) {
            pos++; // skip '['
            List<Object> list = new ArrayList<Object>();
            skipWhitespace();
            if (!isAtEnd() && peek() == ']') {
                pos++;
                return list;
            }
            while (true) {
                Object val = parseValue(depth);
                list.add(val);
                skipWhitespace();
                if (isAtEnd()) {
                    throw new IllegalArgumentException("Thiếu dấu ']' đóng mảng JSON");
                }
                char next = peek();
                if (next == ']') {
                    pos++;
                    return list;
                }
                if (next == ',') {
                    pos++;
                } else {
                    throw new IllegalArgumentException("Mong đợi ',' hoặc ']' trong mảng JSON tại vị trí " + pos);
                }
            }
        }

        String parseString() {
            pos++; // skip opening '"'
            StringBuilder sb = new StringBuilder();
            while (pos < len) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c < 0x20) {
                    throw new IllegalArgumentException("Ký tự điều khiển chưa được escape trong chuỗi JSON tại vị trí " + (pos - 1));
                }
                if (c == '\\') {
                    if (pos >= len) {
                        throw new IllegalArgumentException("Chuỗi escape JSON bị cắt");
                    }
                    char e = src.charAt(pos++);
                    switch (e) {
                        case '"':
                            sb.append('"');
                            break;
                        case '\\':
                            sb.append('\\');
                            break;
                        case '/':
                            sb.append('/');
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            if (pos + 4 > len) {
                                throw new IllegalArgumentException("Escape \\u không đủ 4 chữ số hex tại vị trí " + pos);
                            }
                            int code = 0;
                            for (int i = 0; i < 4; i++) {
                                int d = hexVal(src.charAt(pos + i));
                                if (d < 0) {
                                    throw new IllegalArgumentException("Chữ số hex không hợp lệ trong \\u tại vị trí " + (pos + i));
                                }
                                code = (code << 4) | d;
                            }
                            pos += 4;
                            sb.append((char) code);
                            break;
                        default:
                            throw new IllegalArgumentException("Ký tự escape JSON không hợp lệ '\\" + e + "' tại vị trí " + (pos - 1));
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Chuỗi JSON chưa được đóng");
        }

        Number parseNumber() {
            int start = pos;
            if (src.charAt(pos) == '-') {
                pos++;
                if (isAtEnd()) {
                    throw new IllegalArgumentException("Số JSON không hợp lệ tại vị trí " + start);
                }
            }
            char first = src.charAt(pos);
            if (first == '0') {
                pos++;
                if (!isAtEnd() && isDigit(src.charAt(pos))) {
                    throw new IllegalArgumentException("Số JSON không được có số 0 đứng đầu tại vị trí " + start);
                }
            } else if (first >= '1' && first <= '9') {
                while (!isAtEnd() && isDigit(src.charAt(pos))) {
                    pos++;
                }
            } else {
                throw new IllegalArgumentException("Số JSON không hợp lệ tại vị trí " + start);
            }

            boolean isFloat = false;
            if (!isAtEnd() && src.charAt(pos) == '.') {
                isFloat = true;
                pos++;
                if (isAtEnd() || !isDigit(src.charAt(pos))) {
                    throw new IllegalArgumentException("Thiếu chữ số phần thập phân trong JSON tại vị trí " + pos);
                }
                while (!isAtEnd() && isDigit(src.charAt(pos))) {
                    pos++;
                }
            }
            if (!isAtEnd() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
                isFloat = true;
                pos++;
                if (!isAtEnd() && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                    pos++;
                }
                if (isAtEnd() || !isDigit(src.charAt(pos))) {
                    throw new IllegalArgumentException("Thiếu chữ số phần mũ trong JSON tại vị trí " + pos);
                }
                while (!isAtEnd() && isDigit(src.charAt(pos))) {
                    pos++;
                }
            }

            String token = src.substring(start, pos);
            if (isFloat) {
                try {
                    double d = Double.parseDouble(token);
                    if (Double.isNaN(d) || Double.isInfinite(d)) {
                        throw new IllegalArgumentException("Số thực JSON vượt giới hạn: " + token);
                    }
                    return Double.valueOf(d);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Số thực JSON không hợp lệ: " + token);
                }
            }
            try {
                return Long.valueOf(Long.parseLong(token));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Số nguyên JSON vượt giới hạn Long: " + token);
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private static int hexVal(char c) {
            if (c >= '0' && c <= '9') {
                return c - '0';
            }
            if (c >= 'a' && c <= 'f') {
                return 10 + (c - 'a');
            }
            if (c >= 'A' && c <= 'F') {
                return 10 + (c - 'A');
            }
            return -1;
        }
    }
}
