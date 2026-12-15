package com.u9.kb.rag.retrieval;

import com.u9.kb.rag.RagConstants;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MmrSelector {

    private MmrSelector() {
    }

    public static List<ScoredChunk> selectMMR(List<ScoredChunk> results, int k) {
        return selectMMR(results, k, RagConstants.MMR_LAMBDA);
    }

    public static List<ScoredChunk> selectMMR(List<ScoredChunk> results, int k, double lambda) {
        if (k <= 0 || results.isEmpty()) {
            return new ArrayList<>();
        }
        if (k == 1) {
            int best = 0;
            for (int i = 1; i < results.size(); i++) {
                if (results.get(i).getScore() > results.get(best).getScore()) {
                    best = i;
                }
            }
            return new ArrayList<>(List.of(results.get(best)));
        }

        List<Set<String>> tokens = new ArrayList<>();
        for (ScoredChunk r : results) {
            Set<String> set = new HashSet<>();
            for (String t : Bm25.tokenize(r.passage())) {
                if (t.codePointCount(0, t.length()) > 1) {
                    set.add(t);
                }
            }
            tokens.add(set);
        }

        Map<String, List<Integer>> postings = new HashMap<>();
        for (int i = 0; i < tokens.size(); i++) {
            for (String t : tokens.get(i)) {
                postings.computeIfAbsent(t, x -> new ArrayList<>()).add(i);
            }
        }

        List<Integer> remaining = new ArrayList<>();
        for (int i = 0; i < results.size(); i++) {
            remaining.add(i);
        }
        double[] maxRedundancy = new double[results.size()];
        boolean[] taken = new boolean[results.size()];
        List<Integer> selected = new ArrayList<>();

        while (true) {
            if (selected.size() >= k || remaining.isEmpty()) {
                break;
            }
            int bestPos = 0;
            double bestMmr = Double.NEGATIVE_INFINITY;
            for (int pos = 0; pos < remaining.size(); pos++) {
                int i = remaining.get(pos);
                double mmr = lambda * results.get(i).getScore() - (1 - lambda) * maxRedundancy[i];
                if (mmr > bestMmr) {
                    bestMmr = mmr;
                    bestPos = pos;
                }
            }
            int chosen = remaining.remove(bestPos);
            selected.add(chosen);
            taken[chosen] = true;
            if (selected.size() >= k || remaining.isEmpty()) {
                break;
            }
            Set<Integer> touched = new HashSet<>();
            for (String t : tokens.get(chosen)) {
                for (int i : postings.getOrDefault(t, List.of())) {
                    if (taken[i]) {
                        continue;
                    }
                    touched.add(i);
                }
            }
            for (int i : touched) {
                Set<String> a = tokens.get(i);
                Set<String> b = tokens.get(chosen);
                int inter = 0;
                for (String t : a) {
                    if (b.contains(t)) {
                        inter++;
                    }
                }
                int union = a.size() + b.size() - inter;
                if (union > 0) {
                    double jac = (double) inter / union;
                    if (jac > maxRedundancy[i]) {
                        maxRedundancy[i] = jac;
                    }
                }
            }
        }
        List<ScoredChunk> out = new ArrayList<>();
        for (int i : selected) {
            out.add(results.get(i));
        }
        return out;
    }
}
