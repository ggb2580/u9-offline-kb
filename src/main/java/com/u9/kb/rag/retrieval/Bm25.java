package com.u9.kb.rag.retrieval;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Bm25 {

    private Bm25() {
    }

    private static final double K1 = 1.5;
    private static final double B = 0.75;
    private static final Pattern WORD = Pattern.compile("[a-zA-Z0-9]+");

    public static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return tokens;
        }
        String lower = text.toLowerCase();
        Matcher m = WORD.matcher(lower);
        while (m.find()) {
            String word = m.group();
            if (word.length() > 1) {
                tokens.add(stemEnglish(word));
            }
        }
        StringBuilder han = new StringBuilder();
        for (int cp : lower.codePoints().toArray()) {
            if (cp >= 0x4E00 && cp <= 0x9FFF) {
                han.appendCodePoint(cp);
            } else {
                if (han.length() >= 2) {
                    addBigrams(han.toString(), tokens);
                } else if (han.length() == 1) {
                    tokens.add(han.toString());
                }
                han.setLength(0);
            }
        }
        if (han.length() >= 2) {
            addBigrams(han.toString(), tokens);
        } else if (han.length() == 1) {
            tokens.add(han.toString());
        }
        return tokens;
    }

    private static String stemEnglish(String word) {
        int len = word.length();
        if (len <= 4) {
            return word;
        }
        if (word.endsWith("ies") && len > 5) {
            return word.substring(0, len - 3) + "y";
        }
        if (word.endsWith("sses")) {
            return word.substring(0, len - 2);
        }
        if (word.endsWith("ing") && len > 6 && !word.endsWith("thing")) {
            String stem = word.substring(0, len - 3);
            if (isDoubleConsonant(stem)) {
                return stem.substring(0, stem.length() - 1);
            }
            return stem;
        }
        if (word.endsWith("ed") && len > 5) {
            String stem = word.substring(0, len - 2);
            if (isDoubleConsonant(stem)) {
                return stem.substring(0, stem.length() - 1);
            }
            return stem;
        }
        if (word.endsWith("es") && len > 5 && (word.endsWith("ses") || word.endsWith("xes") || word.endsWith("ches") || word.endsWith("shes"))) {
            return word.substring(0, len - 2);
        }
        if (word.endsWith("s") && !word.endsWith("ss") && !word.endsWith("us") && !word.endsWith("is")) {
            return word.substring(0, len - 1);
        }
        return word;
    }

    private static boolean isDoubleConsonant(String s) {
        if (s.length() < 2) {
            return false;
        }
        char a = s.charAt(s.length() - 1);
        char b = s.charAt(s.length() - 2);
        return a == b && "bcdfghjklmnpqrstvwxyz".indexOf(a) >= 0
                && "aeiou".indexOf(b) < 0 && s.length() >= 3
                && "aeiou".indexOf(s.charAt(s.length() - 3)) >= 0;
    }

    private static void addBigrams(String han, List<String> tokens) {
        int[] cps = han.codePoints().toArray();
        for (int i = 0; i + 1 < cps.length; i++) {
            tokens.add(new String(cps, i, 2));
        }
        if (cps.length > 2) {
            for (int i = 0; i + 2 < cps.length; i++) {
                tokens.add(new String(cps, i, 3));
            }
        }
    }

    public static Map<Long, Double> score(List<ScoredChunk> corpus, String query) {
        List<String> qTokens = tokenize(query);
        Map<Long, Double> out = new HashMap<>();
        if (qTokens.isEmpty() || corpus.isEmpty()) {
            return out;
        }
        int n = corpus.size();
        Map<Long, Map<String, Integer>> tf = new HashMap<>();
        Map<Long, Integer> docLen = new HashMap<>();
        Map<String, Integer> df = new HashMap<>();
        long totalLen = 0;
        for (ScoredChunk c : corpus) {
            List<String> toks = tokenize(c.passage());
            Map<String, Integer> counts = new HashMap<>();
            for (String t : toks) {
                counts.merge(t, 1, Integer::sum);
            }
            tf.put(c.getChunkId(), counts);
            docLen.put(c.getChunkId(), toks.size());
            totalLen += toks.size();
            for (String t : counts.keySet()) {
                df.merge(t, 1, Integer::sum);
            }
        }
        double avgdl = totalLen == 0 ? 1 : (double) totalLen / n;
        for (ScoredChunk c : corpus) {
            Map<String, Integer> counts = tf.get(c.getChunkId());
            int dl = docLen.getOrDefault(c.getChunkId(), 0);
            double score = 0;
            for (String q : qTokens) {
                int f = counts.getOrDefault(q, 0);
                if (f == 0) {
                    continue;
                }
                int docsWithTerm = df.getOrDefault(q, 0);
                double idf = Math.log(1 + (n - docsWithTerm + 0.5) / (docsWithTerm + 0.5));
                double tfNorm = f * (K1 + 1) / (f + K1 * (1 - B + B * dl / avgdl));
                score += idf * tfNorm;
            }
            out.put(c.getChunkId(), score);
        }
        return out;
    }

    public static double rescale(Map<Long, Double> scores) {
        double max = 0;
        for (double v : scores.values()) {
            if (!Double.isNaN(v) && !Double.isInfinite(v) && v > max) {
                max = v;
            }
        }
        if (max <= 1) {
            return max;
        }
        for (Map.Entry<Long, Double> e : scores.entrySet()) {
            double v = e.getValue();
            if (Double.isNaN(v) || v == Double.NEGATIVE_INFINITY || v <= 0) {
                e.setValue(0.0);
            } else if (v == Double.POSITIVE_INFINITY) {
                e.setValue(1.0);
            } else {
                e.setValue(v / max);
            }
        }
        return max;
    }
}
