package com.u9.kb.rag.pipeline;

import com.u9.kb.rag.chunker.Patterns;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;

@Component
public class QueryExpansionService {

    private static final Set<String> STOPWORDS = new HashSet<>(List.of(
            "的", "是", "在", "了", "和", "与", "或",
            "a", "an", "the", "is", "are", "was", "were", "be", "been", "being",
            "have", "has", "had", "do", "does", "did", "will", "would", "could",
            "should", "may", "might", "must", "can", "to", "of", "in", "for", "on",
            "with", "at", "by", "from", "as", "into", "through", "about",
            "what", "how", "why", "when", "where", "which", "who", "whom", "whose"));

    public List<String> expand(String query) {
        List<String> expansions = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return expansions;
        }
        String q = query.strip();
        Set<String> seen = new HashSet<>();
        seen.add(q.toLowerCase(Locale.ROOT));

        List<String> keywords = extractKeywords(q);
        if (keywords.size() >= 2) {
            addIfNew(String.join(" ", keywords), expansions, seen);
        }
        Matcher pm = Patterns.QUOTED_PHRASE.matcher(q);
        while (pm.find()) {
            if (pm.group(1).length() > 2) {
                addIfNew(pm.group(1), expansions, seen);
            }
        }
        String[] segments = Patterns.DELIMITER.split(q);
        for (String seg : segments) {
            String s = seg.strip();
            if (s.length() > 5) {
                addIfNew(s, expansions, seen);
            }
        }
        Matcher qw = Patterns.QUESTION_WORDS.matcher(q);
        String cleaned = qw.replaceAll("").strip();
        if (!cleaned.equals(q)) {
            addIfNew(cleaned, expansions, seen);
        }
        if (expansions.size() > 5) {
            return new ArrayList<>(expansions.subList(0, 5));
        }
        return expansions;
    }

    private void addIfNew(String s, List<String> expansions, Set<String> seen) {
        String t = s.strip();
        if (t.isEmpty() || t.length() < 3) {
            return;
        }
        String key = t.toLowerCase(Locale.ROOT);
        if (seen.contains(key)) {
            return;
        }
        seen.add(key);
        expansions.add(t);
    }

    private List<String> extractKeywords(String text) {
        List<String> tokens = tokenize(text);
        List<String> out = new ArrayList<>();
        for (String w : tokens) {
            String lower = w.toLowerCase(Locale.ROOT);
            if (!STOPWORDS.contains(lower) && w.codePointCount(0, w.length()) > 1) {
                out.add(w);
            }
        }
        return out;
    }

    private List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean curHan = false;
        for (int cp : text.codePoints().toArray()) {
            boolean isHan = cp >= 0x4E00 && cp <= 0x9FFF;
            boolean isAlphaNum = (cp >= 'a' && cp <= 'z') || (cp >= 'A' && cp <= 'Z') || (cp >= '0' && cp <= '9');
            if (isHan) {
                if (cur.length() > 0 && !curHan) {
                    flush(cur, curHan, tokens);
                }
                curHan = true;
                cur.appendCodePoint(cp);
            } else if (isAlphaNum) {
                if (cur.length() > 0 && curHan) {
                    flush(cur, curHan, tokens);
                }
                curHan = false;
                cur.appendCodePoint(cp);
            } else {
                flush(cur, curHan, tokens);
            }
        }
        flush(cur, curHan, tokens);
        return tokens;
    }

    private void flush(StringBuilder cur, boolean han, List<String> tokens) {
        if (cur.length() == 0) {
            return;
        }
        if (han) {
            String s = cur.toString();
            int[] cps = s.codePoints().toArray();
            int i = 0;
            while (i < cps.length) {
                int j = i + 2;
                if (j > cps.length) {
                    j = cps.length;
                }
                String gram = new String(cps, i, j - i);
                tokens.add(gram);
                i += 2;
            }
        } else {
            tokens.add(cur.toString());
        }
        cur.setLength(0);
    }
}
