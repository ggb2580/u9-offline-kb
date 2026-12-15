package com.u9.kb.rag.chunker;

public class FencedCode {
    private char marker;
    private int length;

    public boolean[] consume(String rawLine) {
        boolean inside = length > 0;
        String line = rawLine;
        while (line.endsWith("\r")) {
            line = line.substring(0, line.length() - 1);
        }
        int indent = 0;
        while (indent < line.length() && line.charAt(indent) == ' ') {
            indent++;
        }
        if (indent > 3 || indent == line.length()) {
            return new boolean[]{inside, false};
        }
        line = line.substring(indent);
        char m = line.charAt(0);
        if (m != '`' && m != '~') {
            return new boolean[]{inside, false};
        }
        int n = 0;
        while (n < line.length() && line.charAt(n) == m) {
            n++;
        }
        if (n < 3) {
            return new boolean[]{inside, false};
        }
        String rest = line.substring(n);
        if (inside) {
            if (m == marker && n >= length && rest.strip().isEmpty()) {
                marker = 0;
                length = 0;
                return new boolean[]{true, true};
            }
            return new boolean[]{true, false};
        }
        if (m == '`' && rest.indexOf('`') >= 0) {
            return new boolean[]{false, false};
        }
        marker = m;
        length = n;
        return new boolean[]{true, true};
    }
}
