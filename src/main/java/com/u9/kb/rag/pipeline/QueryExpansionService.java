package com.u9.kb.rag.pipeline;

import com.u9.kb.rag.RagConstants;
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

    private static final List<List<String>> SYNONYM_GROUPS = List.of(
            List.of("采购订单", "采购单", "采购定单", "PO"),
            List.of("收货单", "收料单", "入库单", "收货"),
            List.of("入库", "入库单", "入库登记", "验收入库"),
            List.of("出库", "出库单", "领料", "发料"),
            List.of("应付", "应付款", "应付账款", "对账"),
            List.of("应收", "应收款", "应收账款", "收款"),
            List.of("发票", "进项发票", "销项发票", "开票"),
            List.of("供应商", "供货商", "厂商", "客商"),
            List.of("客户", "客商", "往来单位"),
            List.of("审批", "审核", "批准", "审批流程"),
            List.of("流程", "业务流程", "单据流程", "审批流"),
            List.of("库存", "库存量", "现存", "结存"),
            List.of("物料", "存货", "商品", "料品"),
            List.of("部门", "组织", "业务部门"),
            List.of("固定资产", "资产卡片", "资产领用", "资产"),
            List.of("订单", "销售订单", "销售单"),
            List.of("退货", "退料", "退回"),
            List.of("盘点", "盘存", "抽盘"),
            List.of("导出", "下载", "导出数据"),
            List.of("报表", "统计表", "查询报表")
    );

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
        addSynonymVariants(q, expansions, seen);
        if (expansions.size() > RagConstants.QUERY_MAX_VARIANTS) {
            return new ArrayList<>(expansions.subList(0, RagConstants.QUERY_MAX_VARIANTS));
        }
        return expansions;
    }

    private void addSynonymVariants(String query, List<String> expansions, Set<String> seen) {
        String q = query.toLowerCase(Locale.ROOT);
        for (List<String> group : SYNONYM_GROUPS) {
            String matched = null;
            for (String term : group) {
                if (q.contains(term.toLowerCase(Locale.ROOT))) {
                    matched = term;
                    break;
                }
            }
            if (matched == null) {
                continue;
            }
            for (String synonym : group) {
                if (synonym.equalsIgnoreCase(matched)) {
                    continue;
                }
                addIfNew(query.replace(matched, synonym), expansions, seen);
            }
        }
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
