package com.u9.kb.rag.retrieval;

import com.u9.kb.rag.RagConstants;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class DedupService {

    private DedupService() {
    }

    public static List<ScoredChunk> removeDuplicateResults(List<ScoredChunk> results) {
        Set<Long> seen = new HashSet<>();
        Set<String> sigs = new HashSet<>();
        List<ScoredChunk> unique = new ArrayList<>();
        for (ScoredChunk r : results) {
            if (seen.contains(r.getChunkId())) {
                continue;
            }
            String sig = contentSignature(r.getContent());
            if (!sig.isEmpty() && sigs.contains(sig)) {
                continue;
            }
            if (!sig.isEmpty()) {
                sigs.add(sig);
            }
            seen.add(r.getChunkId());
            unique.add(r);
        }
        return unique;
    }

    public static List<ScoredChunk> removePartialOverlaps(List<ScoredChunk> results) {
        if (results.size() <= 1) {
            return results;
        }
        int n = results.size();
        String[] norms = new String[n];
        Set<String>[] tokens = new Set[n];
        for (int i = 0; i < n; i++) {
            norms[i] = normalizeContent(results.get(i).getContent());
        }
        boolean[] removed = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (removed[i]) {
                continue;
            }
            for (int j = i + 1; j < n; j++) {
                if (removed[j]) {
                    continue;
                }
                int shortIdx = norms[i].length() <= norms[j].length() ? i : j;
                int longIdx = shortIdx == i ? j : i;
                boolean contained = isContentContained(norms[shortIdx], norms[longIdx]);
                if (!contained) {
                    Set<String> st = tokensOf(results, tokens, shortIdx);
                    Set<String> lt = tokensOf(results, tokens, longIdx);
                    int small = Math.min(st.size(), lt.size());
                    int large = Math.max(st.size(), lt.size());
                    if (small * RagConstants.MAX_OVERLAP_SIZE_RATIO < large) {
                        continue;
                    }
                    if (tokenOverlapRatio(st, lt) < RagConstants.OVERLAP_THRESHOLD) {
                        continue;
                    }
                    if (shorterOnlyFraction(st, lt) > RagConstants.MAX_SHORTER_ONLY_FRACTION) {
                        continue;
                    }
                }
                int victim = results.get(shortIdx).getScore() > results.get(longIdx).getScore() ? longIdx : shortIdx;
                removed[victim] = true;
                if (victim == i) {
                    break;
                }
            }
        }
        List<ScoredChunk> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (!removed[i]) {
                out.add(results.get(i));
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> tokensOf(List<ScoredChunk> results, Set<String>[] cache, int idx) {
        if (cache[idx] == null) {
            Set<String> set = new HashSet<>();
            for (String t : Bm25.tokenize(results.get(idx).getContent())) {
                if (t.codePointCount(0, t.length()) > 1) {
                    set.add(t);
                }
            }
            cache[idx] = set;
        }
        return cache[idx];
    }

    private static double tokenOverlapRatio(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        int inter = 0;
        for (String t : a) {
            if (b.contains(t)) {
                inter++;
            }
        }
        return (double) inter / Math.min(a.size(), b.size());
    }

    private static double shorterOnlyFraction(Set<String> shortSet, Set<String> longSet) {
        if (shortSet.isEmpty()) {
            return 1;
        }
        int only = 0;
        for (String t : shortSet) {
            if (!longSet.contains(t)) {
                only++;
            }
        }
        return (double) only / shortSet.size();
    }

    public static String contentSignature(String content) {
        if (content == null) {
            return "";
        }
        String c = normalizeContent(content);
        if (c.isEmpty()) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(c.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String normalizeContent(String content) {
        if (content == null) {
            return "";
        }
        return String.join(" ", content.strip().toLowerCase().split("\\s+"));
    }

    private static boolean isContentContained(String shortText, String longText) {
        return !shortText.isEmpty() && !longText.isEmpty()
                && shortText.length() <= longText.length() && longText.contains(shortText);
    }
}
