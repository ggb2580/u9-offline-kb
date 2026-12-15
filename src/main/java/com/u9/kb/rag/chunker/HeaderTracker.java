package com.u9.kb.rag.chunker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class HeaderTracker {

    private static final Pattern TABLE_START = Pattern.compile(
            "(?si)^\\s*(?:\\|[^|\\n]*)+\\|[\\r\\n]+\\s*(?:\\|\\s*:?-{3,}:?\\s*)+\\|?[\\r\\n]+$");
    private static final Pattern TABLE_END = Pattern.compile("(?si)^\\s*$|^\\s*[^|\\s].*$");
    private static final Pattern TABLE_ROW = Pattern.compile("(?m)^\\s*(?:\\|[^|\\n]*)+\\|\\s*$");

    private final Map<Integer, String> activeHeaders = new LinkedHashMap<>();
    private final Map<Integer, Boolean> endedHeaders = new LinkedHashMap<>();
    private final Map<Integer, Boolean> pendingExtend = new LinkedHashMap<>();
    private boolean pendingTableBreak;
    public boolean headerEndedThisUnit;

    public void update(String split) {
        headerEndedThisUnit = false;
        if (pendingTableBreak) {
            pendingTableBreak = false;
            if (activeHeaders.containsKey(15)) {
                if (firstTableRowColumnCount(split) > 0) {
                    clearTableHeader();
                    headerEndedThisUnit = true;
                } else {
                    clearTableHeader();
                }
            }
        }
        for (Map.Entry<Integer, String> e : new ArrayList<>(activeHeaders.entrySet())) {
            int p = e.getKey();
            if (p == 15 && TABLE_END.matcher(split).find()) {
                endedHeaders.put(p, true);
                pendingExtend.remove(p);
                activeHeaders.remove(p);
            }
        }
        if (activeHeaders.containsKey(15) && !pendingExtend.getOrDefault(15, false)) {
            if (endsWithParagraphBreak(split)) {
                pendingTableBreak = true;
            } else {
                endTableHeaderOnColumnMismatch(split);
            }
        }
        for (Integer p : new ArrayList<>(pendingExtend.keySet())) {
            if (activeHeaders.containsKey(p) && TABLE_ROW.matcher(split).find()) {
                String sep = extractSeparatorLine(activeHeaders.get(p));
                activeHeaders.put(p, split + sep);
            }
            pendingExtend.remove(p);
        }
        for (int p : new int[]{15}) {
            if (activeHeaders.containsKey(p) || endedHeaders.getOrDefault(p, false)) {
                continue;
            }
            Matcher m = TABLE_START.matcher(split);
            if (m.find()) {
                activeHeaders.put(p, m.group());
                if (isEmptyTableHeaderRow(m.group())) {
                    pendingExtend.put(p, true);
                }
            }
        }
        if (activeHeaders.isEmpty()) {
            endedHeaders.clear();
        }
    }

    public String getHeaders() {
        List<Map.Entry<Integer, String>> entries = new ArrayList<>(activeHeaders.entrySet());
        entries.sort((a, b) -> Integer.compare(b.getKey(), a.getKey()));
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, String> e : entries) {
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append(e.getValue());
        }
        return sb.toString();
    }

    public static boolean headerAlreadyPresent(String headers, String overlapText, String unitText) {
        if (headers.isEmpty()) {
            return false;
        }
        if (overlapText.contains(headers) || unitText.contains(headers)) {
            return true;
        }
        String colRow = headerColumnRow(headers);
        if (colRow.isEmpty()) {
            return false;
        }
        return overlapText.contains(colRow) || unitText.contains(colRow);
    }

    public static boolean headerColumnMismatch(String headers, String nextUnit) {
        int hc = headerTableColumnCount(headers);
        int rc = firstTableRowColumnCount(nextUnit);
        return hc > 0 && rc > 0 && hc != rc;
    }

    private void clearTableHeader() {
        endedHeaders.put(15, true);
        activeHeaders.remove(15);
        pendingExtend.remove(15);
    }

    private void endTableHeaderOnColumnMismatch(String split) {
        int rowCols = firstTableRowColumnCount(split);
        int headerCols = headerTableColumnCount(activeHeaders.get(15));
        if (rowCols > 0 && headerCols > 0 && rowCols != headerCols) {
            clearTableHeader();
            headerEndedThisUnit = true;
        }
    }

    private static boolean endsWithParagraphBreak(String split) {
        String t = split.replaceAll("[ \\t\\r]+$", "");
        return t.endsWith("\n\n");
    }

    private static boolean isEmptyTableHeaderRow(String header) {
        int idx = header.indexOf('\n');
        String first = idx < 0 ? header : header.substring(0, idx);
        String t = first.strip();
        if (t.isEmpty()) {
            return true;
        }
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c != '|' && c != ' ' && c != '\t') {
                return false;
            }
        }
        return true;
    }

    private static String extractSeparatorLine(String header) {
        for (String line : header.split("\\r?\\n", -1)) {
            if (line.contains("---")) {
                return line + "\n";
            }
        }
        return "";
    }

    private static String headerColumnRow(String header) {
        for (String line : header.split("\\r?\\n", -1)) {
            String t = line.strip();
            if (t.isEmpty() || t.contains("---")) {
                continue;
            }
            boolean onlyPipes = true;
            for (int i = 0; i < t.length(); i++) {
                char c = t.charAt(i);
                if (c != '|' && c != ' ' && c != '\t') {
                    onlyPipes = false;
                    break;
                }
            }
            if (onlyPipes) {
                continue;
            }
            return t;
        }
        return "";
    }

    private static int headerTableColumnCount(String header) {
        String row = headerColumnRow(header);
        return row.isEmpty() ? 0 : tableRowColumnCount(row);
    }

    private static int firstTableRowColumnCount(String text) {
        Matcher m = TABLE_ROW.matcher(text);
        while (m.find()) {
            String line = m.group().strip();
            if (!line.isEmpty()) {
                return tableRowColumnCount(line);
            }
        }
        return 0;
    }

    private static int tableRowColumnCount(String line) {
        String t = line.strip();
        if (!t.startsWith("|")) {
            return 0;
        }
        List<String> cells = splitTableCells(t);
        int start = 0;
        int end = cells.size();
        while (start < end && cells.get(start).strip().isEmpty()) {
            start++;
        }
        while (end > start && cells.get(end - 1).strip().isEmpty()) {
            end--;
        }
        return end - start;
    }

    private static List<String> splitTableCells(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int backslashes = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '|' && backslashes % 2 == 0) {
                cells.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
            if (c == '\\') {
                backslashes++;
            } else {
                backslashes = 0;
            }
        }
        cells.add(cur.toString());
        return cells;
    }
}
