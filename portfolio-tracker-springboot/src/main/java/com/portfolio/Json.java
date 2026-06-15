package com.portfolio;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A tiny, dependency-free JSON parser. Produces {@link Map} (objects),
 * {@link List} (arrays), {@link String}, {@link Double}, {@link Boolean} and
 * {@code null}. Sufficient for the portfolio files and Yahoo Finance responses.
 */
final class Json {
    private final String s;
    private int i;

    private Json(String s) { this.s = s; }

    static Object parse(String s) {
        Json j = new Json(s);
        j.ws();
        Object v = j.value();
        j.ws();
        return v;
    }

    private Object value() {
        char c = s.charAt(i);
        switch (c) {
            case '{': return object();
            case '[': return array();
            case '"': return string();
            case 't': case 'f': return bool();
            case 'n': i += 4; return null;   // null
            default:  return number();
        }
    }

    private Map<String, Object> object() {
        Map<String, Object> m = new LinkedHashMap<>();
        i++;                 // consume '{'
        ws();
        if (s.charAt(i) == '}') { i++; return m; }
        while (true) {
            ws();
            String key = string();
            ws();
            i++;             // consume ':'
            ws();
            m.put(key, value());
            ws();
            char c = s.charAt(i++);   // ',' or '}'
            if (c == '}') break;
        }
        return m;
    }

    private List<Object> array() {
        List<Object> a = new ArrayList<>();
        i++;                 // consume '['
        ws();
        if (s.charAt(i) == ']') { i++; return a; }
        while (true) {
            ws();
            a.add(value());
            ws();
            char c = s.charAt(i++);   // ',' or ']'
            if (c == ']') break;
        }
        return a;
    }

    private String string() {
        StringBuilder sb = new StringBuilder();
        i++;                 // consume opening quote
        while (true) {
            char c = s.charAt(i++);
            if (c == '"') break;
            if (c == '\\') {
                char e = s.charAt(i++);
                switch (e) {
                    case '"':  sb.append('"');  break;
                    case '\\': sb.append('\\'); break;
                    case '/':  sb.append('/');  break;
                    case 'n':  sb.append('\n'); break;
                    case 't':  sb.append('\t'); break;
                    case 'r':  sb.append('\r'); break;
                    case 'b':  sb.append('\b'); break;
                    case 'f':  sb.append('\f'); break;
                    case 'u':  sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
                    default:   sb.append(e);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private Double number() {
        int start = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        return Double.parseDouble(s.substring(start, i));
    }

    private Boolean bool() {
        if (s.charAt(i) == 't') { i += 4; return Boolean.TRUE; }   // true
        i += 5;                                                    // false
        return Boolean.FALSE;
    }

    private void ws() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }
}
