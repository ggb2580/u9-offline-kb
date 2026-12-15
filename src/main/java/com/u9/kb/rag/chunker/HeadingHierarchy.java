package com.u9.kb.rag.chunker;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

public class HeadingHierarchy {
    private final String[] stack = new String[6];
    private int depth;

    public HeadingHierarchy() {
    }

    public HeadingHierarchy copy() {
        HeadingHierarchy h = new HeadingHierarchy();
        System.arraycopy(this.stack, 0, h.stack, 0, 6);
        h.depth = this.depth;
        return h;
    }

    public int[] observe(String line) {
        Matcher m = Patterns.MARKDOWN_HEADING.matcher(line);
        if (!m.find()) {
            return null;
        }
        int level = m.group(1).length();
        if (level < 1 || level > 6) {
            return null;
        }
        String heading = m.group(2).strip();
        stack[level - 1] = heading;
        for (int i = level; i < 6; i++) {
            stack[i] = "";
        }
        if (level > depth) {
            depth = level;
        } else {
            depth = 0;
            for (int i = 0; i < 6; i++) {
                if (stack[i] != null && !stack[i].isEmpty()) {
                    depth = i + 1;
                }
            }
        }
        return new int[]{level, heading.hashCode()};
    }

    public String breadcrumbWithHashes() {
        if (depth == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < depth; i++) {
            if (stack[i] == null || stack[i].isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append("#".repeat(i + 1)).append(' ').append(stack[i]);
        }
        return sb.toString();
    }

    public void reset() {
        for (int i = 0; i < 6; i++) {
            stack[i] = "";
        }
        depth = 0;
    }
}
