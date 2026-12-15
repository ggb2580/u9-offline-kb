package com.u9.kb.rag.pipeline;

import com.u9.kb.rag.RagConstants;
import com.u9.kb.rag.retrieval.DedupService;
import com.u9.kb.rag.retrieval.ScoredChunk;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ContextMergeService {

    public List<ScoredChunk> merge(List<ScoredChunk> rerankResults, List<ScoredChunk> searchResults,
                                   List<Map<String, String>> history, int topK) {
        List<ScoredChunk> current = selectInput(rerankResults, searchResults, topK);
        current = DedupService.removeDuplicateResults(current);
        current = injectHistory(current, history);
        if (current.isEmpty()) {
            return current;
        }
        current = resolveParent(current);
        current = groupAndMerge(current);
        current = populateFaq(current);
        current = expandShortContext(current);
        current = groupAndMerge(current);
        current = DedupService.removeDuplicateResults(current);
        current = DedupService.removePartialOverlaps(current);
        current.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
        return current;
    }

    private List<ScoredChunk> selectInput(List<ScoredChunk> rerank, List<ScoredChunk> search, int topK) {
        List<ScoredChunk> src = rerank != null && !rerank.isEmpty() ? rerank : search;
        if (src == null) {
            return new ArrayList<>();
        }
        List<ScoredChunk> result = new ArrayList<>(src);
        result.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
        if (topK > 0 && result.size() > topK) {
            result = new ArrayList<>(result.subList(0, topK));
        }
        return result;
    }

    private List<ScoredChunk> injectHistory(List<ScoredChunk> current, List<Map<String, String>> history) {
        if (history == null || history.isEmpty()) {
            return current;
        }
        String lastQuery = "";
        for (int i = history.size() - 1; i >= 0; i--) {
            if ("user".equals(history.get(i).get("role"))) {
                lastQuery = history.get(i).get("content");
                break;
            }
        }
        if (lastQuery.isBlank()) {
            return current;
        }
        List<String> qTokens = com.u9.kb.rag.retrieval.Bm25.tokenize(lastQuery);
        java.util.Set<Long> existing = new java.util.HashSet<>();
        for (ScoredChunk c : current) {
            existing.add(c.getChunkId());
        }
        List<ScoredChunk> injected = new ArrayList<>(current);
        int added = 0;
        for (Map<String, String> m : history) {
            if (!"assistant".equals(m.get("role"))) {
                continue;
            }
            String content = m.get("content");
            if (content == null || content.isBlank()) {
                continue;
            }
            List<String> cTokens = com.u9.kb.rag.retrieval.Bm25.tokenize(content);
            double sim = overlapRatio(qTokens, cTokens);
            if (sim < RagConstants.HISTORY_MIN_SIMILARITY) {
                continue;
            }
            ScoredChunk h = new ScoredChunk();
            h.setChunkId(-(1000000L + added));
            h.setContent(content);
            h.setChunkType("history");
            h.setMatchType("history");
            h.setScore(sim);
            injected.add(h);
            added++;
            if (added >= RagConstants.MAX_HISTORY_RESULTS) {
                break;
            }
        }
        return injected;
    }

    private double overlapRatio(List<String> a, List<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        java.util.Set<String> sa = new java.util.HashSet<>(a);
        java.util.Set<String> sb = new java.util.HashSet<>(b);
        int inter = 0;
        for (String t : sa) {
            if (sb.contains(t)) {
                inter++;
            }
        }
        return (double) inter / Math.min(sa.size(), sb.size());
    }

    private List<ScoredChunk> resolveParent(List<ScoredChunk> results) {
        for (ScoredChunk r : results) {
            if ("text".equals(r.getChunkType()) && r.getParentChunkId() != null
                    && !r.getParentChunkId().isBlank() && r.getContextHeader() != null
                    && !r.getContextHeader().isEmpty()) {
                r.setContent(r.getContextHeader() + "\n\n" + r.getContent());
            }
        }
        return results;
    }

    private List<ScoredChunk> groupAndMerge(List<ScoredChunk> results) {
        Map<Long, List<ScoredChunk>> groups = new LinkedHashMap<>();
        for (ScoredChunk r : results) {
            groups.computeIfAbsent(r.getDocId() == null ? -1L : r.getDocId(), k -> new ArrayList<>()).add(r);
        }
        List<ScoredChunk> out = new ArrayList<>();
        for (List<ScoredChunk> group : groups.values()) {
            group.sort(Comparator.comparingInt(c -> c.getChunkIndex() == null ? 0 : c.getChunkIndex()));
            List<ScoredChunk> merged = mergeSequential(group);
            out.addAll(merged);
        }
        out.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
        return out;
    }

    private List<ScoredChunk> mergeSequential(List<ScoredChunk> group) {
        if (group.isEmpty()) {
            return group;
        }
        List<List<ScoredChunk>> clusters = new ArrayList<>();
        List<ScoredChunk> cur = new ArrayList<>();
        Integer lastIndex = null;
        for (ScoredChunk c : group) {
            boolean sequential = lastIndex != null && c.getChunkIndex() != null && c.getChunkIndex() == lastIndex + 1;
            boolean contained = !cur.isEmpty() && (cur.get(0).getContent().contains(c.getContent())
                    || c.getContent().contains(cur.get(0).getContent()));
            if (!cur.isEmpty() && !sequential && !contained) {
                clusters.add(cur);
                cur = new ArrayList<>();
            }
            cur.add(c);
            lastIndex = c.getChunkIndex();
        }
        if (!cur.isEmpty()) {
            clusters.add(cur);
        }
        List<ScoredChunk> out = new ArrayList<>();
        for (List<ScoredChunk> cluster : clusters) {
            ScoredChunk first = cluster.get(0);
            if (cluster.size() > 1) {
                StringBuilder sb = new StringBuilder(first.getContent());
                for (int i = 1; i < cluster.size(); i++) {
                    String next = cluster.get(i).getContent();
                    if (!sb.toString().contains(next) && !next.contains(first.getContent())) {
                        sb.append("\n\n").append(next);
                    }
                }
                first.setContent(sb.toString());
            }
            double maxScore = cluster.stream().mapToDouble(ScoredChunk::getScore).max().orElse(0);
            first.setScore(maxScore);
            out.add(first);
        }
        return out;
    }

    private List<ScoredChunk> populateFaq(List<ScoredChunk> results) {
        for (ScoredChunk r : results) {
            if ("faq".equals(r.getChunkType())) {
                String[] parts = r.getContent().split("\n答：", 2);
                if (parts.length == 2) {
                    r.setContent("Q: " + parts[0].replace("问：", "") + "\nAnswer:\n- " + parts[1]);
                }
            }
        }
        return results;
    }

    private List<ScoredChunk> expandShortContext(List<ScoredChunk> results) {
        List<ScoredChunk> out = new ArrayList<>();
        for (ScoredChunk r : results) {
            int len = r.getContent().codePointCount(0, r.getContent().length());
            if ("text".equals(r.getChunkType()) && len < RagConstants.SHORT_CONTEXT_MIN_LEN
                    && r.getNextChunkId() != null && !r.getNextChunkId().isBlank()) {
                ScoredChunk copy = copy(r);
                copy.setContent(r.getContent() + "\n\n" + "[相邻内容:" + r.getNextChunkId() + "]");
                out.add(copy);
            } else {
                out.add(r);
            }
        }
        return out;
    }

    private ScoredChunk copy(ScoredChunk c) {
        ScoredChunk s = new ScoredChunk();
        s.setChunkId(c.getChunkId());
        s.setDocId(c.getDocId());
        s.setContent(c.getContent());
        s.setContextHeader(c.getContextHeader());
        s.setChunkType(c.getChunkType());
        s.setParentChunkId(c.getParentChunkId());
        s.setChunkIndex(c.getChunkIndex());
        s.setScore(c.getScore());
        s.setTitle(c.getTitle());
        s.setFileName(c.getFileName());
        s.setFileType(c.getFileType());
        s.setSourceType(c.getSourceType());
        s.setRawFilePath(c.getRawFilePath());
        s.setMatchType(c.getMatchType());
        return s;
    }
}
