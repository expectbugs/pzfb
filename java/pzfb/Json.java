package pzfb;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal JSON reader/writer for Project Zomboid's launcher config
 * (ProjectZomboid64.json). Order-preserving and lossless for everything the
 * launcher uses: objects keep their key order (LinkedHashMap), arrays are
 * ArrayLists, strings are Strings, numbers keep their exact source text
 * (Num), true/false are Booleans, null is Json.NULL.
 *
 * Output uses tab indentation and one element per line, exactly like the
 * files The Indie Stone ships, so an untouched file round-trips byte for byte
 * (apart from the line separator, which the caller chooses).
 *
 * No dependencies: Setup runs on Project Zomboid's bundled JRE only.
 */
final class Json {

    /** JSON null (distinct from "key absent"). */
    static final Object NULL = new Object() {
        @Override public String toString() { return "null"; }
    };

    /** A JSON number, kept as its source text so it is written back unchanged. */
    static final class Num {
        final String text;
        Num(String text) { this.text = text; }
        @Override public String toString() { return text; }
        @Override public boolean equals(Object o) { return o instanceof Num && ((Num) o).text.equals(text); }
        @Override public int hashCode() { return text.hashCode(); }
    }

    static final class ParseException extends Exception {
        private static final long serialVersionUID = 1L;
        ParseException(String msg) { super(msg); }
    }

    private final String s;
    private int i;

    private Json(String s) {
        this.s = s;
    }

    /** Parse a complete JSON document (a leading UTF-8 BOM is ignored). */
    static Object parse(String text) throws ParseException {
        if (text == null) throw new ParseException("no text");
        Json p = new Json(text);
        if (p.s.length() > 0 && p.s.charAt(0) == '﻿') p.i = 1;
        p.ws();
        Object v = p.value(0);
        p.ws();
        if (p.i != p.s.length()) throw p.err("unexpected text after the end of the document");
        return v;
    }

    private ParseException err(String msg) {
        int line = 1, col = 1;
        for (int k = 0; k < i && k < s.length(); k++) {
            if (s.charAt(k) == '\n') { line++; col = 1; } else { col++; }
        }
        return new ParseException(msg + " (line " + line + ", column " + col + ")");
    }

    private void ws() {
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') i++;
            else break;
        }
    }

    private Object value(int depth) throws ParseException {
        if (depth > 64) throw err("nested too deeply");
        if (i >= s.length()) throw err("unexpected end of the document");
        char c = s.charAt(i);
        switch (c) {
            case '{': return object(depth);
            case '[': return array(depth);
            case '"': return string();
            case 't': literal("true"); return Boolean.TRUE;
            case 'f': literal("false"); return Boolean.FALSE;
            case 'n': literal("null"); return NULL;
            default:
                if (c == '-' || (c >= '0' && c <= '9')) return number();
                throw err("unexpected character '" + c + "'");
        }
    }

    private void literal(String word) throws ParseException {
        if (!s.startsWith(word, i)) throw err("expected " + word);
        i += word.length();
    }

    private Num number() throws ParseException {
        int start = i;
        if (s.charAt(i) == '-') i++;
        if (i >= s.length()) throw err("bad number");
        if (s.charAt(i) == '0') {
            i++;
        } else if (s.charAt(i) >= '1' && s.charAt(i) <= '9') {
            while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
        } else {
            throw err("bad number");
        }
        if (i < s.length() && s.charAt(i) == '.') {
            i++;
            int d = i;
            while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            if (i == d) throw err("bad number");
        }
        if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
            i++;
            if (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) i++;
            int d = i;
            while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            if (i == d) throw err("bad number");
        }
        return new Num(s.substring(start, i));
    }

    private String string() throws ParseException {
        i++; // opening quote
        StringBuilder b = new StringBuilder();
        while (true) {
            if (i >= s.length()) throw err("unterminated string");
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c < 0x20) throw err("control character in string");
            if (c != '\\') { b.append(c); continue; }
            if (i >= s.length()) throw err("unterminated string");
            char e = s.charAt(i++);
            switch (e) {
                case '"': b.append('"'); break;
                case '\\': b.append('\\'); break;
                case '/': b.append('/'); break;
                case 'b': b.append('\b'); break;
                case 'f': b.append('\f'); break;
                case 'n': b.append('\n'); break;
                case 'r': b.append('\r'); break;
                case 't': b.append('\t'); break;
                case 'u': {
                    if (i + 4 > s.length()) throw err("bad \\u escape");
                    int cp;
                    try {
                        cp = Integer.parseInt(s.substring(i, i + 4), 16);
                    } catch (NumberFormatException ex) {
                        throw err("bad \\u escape");
                    }
                    i += 4;
                    b.append((char) cp);
                    break;
                }
                default: throw err("bad escape \\" + e);
            }
        }
    }

    private Map<String, Object> object(int depth) throws ParseException {
        i++; // {
        Map<String, Object> m = new LinkedHashMap<>();
        ws();
        if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
        while (true) {
            ws();
            if (i >= s.length() || s.charAt(i) != '"') throw err("expected a \"key\"");
            String k = string();
            ws();
            if (i >= s.length() || s.charAt(i) != ':') throw err("expected ':'");
            i++;
            ws();
            m.put(k, value(depth + 1));
            ws();
            if (i >= s.length()) throw err("unexpected end inside an object");
            char c = s.charAt(i++);
            if (c == '}') return m;
            if (c != ',') throw err("expected ',' or '}'");
        }
    }

    private List<Object> array(int depth) throws ParseException {
        i++; // [
        List<Object> a = new ArrayList<>();
        ws();
        if (i < s.length() && s.charAt(i) == ']') { i++; return a; }
        while (true) {
            ws();
            a.add(value(depth + 1));
            ws();
            if (i >= s.length()) throw err("unexpected end inside an array");
            char c = s.charAt(i++);
            if (c == ']') return a;
            if (c != ',') throw err("expected ',' or ']'");
        }
    }

    // ------------------------------------------------------------------ output

    /** Serialize with tab indentation; nl is the line separator ("\n" or "\r\n"). No trailing separator. */
    static String write(Object v, String nl) {
        StringBuilder b = new StringBuilder();
        write(b, v, 0, nl);
        return b.toString();
    }

    @SuppressWarnings("unchecked")
    private static void write(StringBuilder b, Object v, int indent, String nl) {
        if (v instanceof Map) {
            Map<String, Object> m = (Map<String, Object>) v;
            if (m.isEmpty()) { b.append("{}"); return; }
            b.append('{').append(nl);
            int n = 0;
            for (Map.Entry<String, Object> e : m.entrySet()) {
                tabs(b, indent + 1);
                quote(b, e.getKey());
                b.append(": ");
                write(b, e.getValue(), indent + 1, nl);
                if (++n < m.size()) b.append(',');
                b.append(nl);
            }
            tabs(b, indent);
            b.append('}');
        } else if (v instanceof List) {
            List<Object> a = (List<Object>) v;
            if (a.isEmpty()) { b.append("[]"); return; }
            b.append('[').append(nl);
            for (int k = 0; k < a.size(); k++) {
                tabs(b, indent + 1);
                write(b, a.get(k), indent + 1, nl);
                if (k + 1 < a.size()) b.append(',');
                b.append(nl);
            }
            tabs(b, indent);
            b.append(']');
        } else if (v instanceof String) {
            quote(b, (String) v);
        } else if (v instanceof Num || v instanceof Boolean || v == NULL) {
            b.append(v.toString());
        } else {
            throw new IllegalArgumentException("not a JSON value: " + v);
        }
    }

    private static void tabs(StringBuilder b, int n) {
        for (int k = 0; k < n; k++) b.append('\t');
    }

    private static void quote(StringBuilder b, String str) {
        b.append('"');
        for (int k = 0; k < str.length(); k++) {
            char c = str.charAt(k);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                case '\b': b.append("\\b"); break;
                case '\f': b.append("\\f"); break;
                default:
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
            }
        }
        b.append('"');
    }
}
