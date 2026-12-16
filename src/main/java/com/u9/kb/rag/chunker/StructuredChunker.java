package com.u9.kb.rag.chunker;

import com.u9.kb.rag.RagConstants;
import com.u9.kb.rag.RagSettings;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Component
public class StructuredChunker {

    public static List<Chunk> split(String text, SplitterConfig cfg) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }
        cfg.ensureDefaults();
        List<String> chain = resolveChain(text, cfg);
        int totalChars = text.codePointCount(0, text.length());
        String lang = cfg.getLanguages().isEmpty() ? RagConstants.LANG_MIXED : cfg.getLanguages().get(0);
        int budget = Tokens.charsForTokenLimit(cfg.getTokenLimit(), lang);
        List<Chunk> lastOut = null;
        for (String tier : chain) {
            List<Chunk> out = runTier(tier, text, cfg);
            if (budget > 0) {
                out = Splitter.enforceChunkBudget(out, budget);
            }
            Validator.Result v = Validator.validate(out, totalChars, cfg.getChunkSize());
            if (v.ok()) {
                return out;
            }
            if (RagConstants.TIER_LEGACY.equals(tier)) {
                lastOut = out;
            }
        }
        if (lastOut != null) {
            return lastOut;
        }
        return Splitter.splitText(text, cfg);
    }

    public List<Chunk> splitParentChild(String text, int parentSize, int childSize, String strategy) {
        SplitterConfig base = SplitterConfig.defaults();
        base.setStrategy(strategy == null || strategy.isBlank() ? RagSettings.strategy() : strategy);
        SplitterConfig parentCfg = SplitterConfig.defaults();
        parentCfg.setChunkSize(parentSize > 0 ? parentSize : RagSettings.parentChunkSize());
        parentCfg.setChunkOverlap(base.getChunkOverlap());
        parentCfg.setStrategy(base.getStrategy());
        parentCfg.setSeparators(base.getSeparators());
        SplitterConfig childCfg = SplitterConfig.defaults();
        int cs = childSize > 0 ? childSize : RagSettings.childChunkSize();
        childCfg.setChunkSize(cs);
        childCfg.setChunkOverlap(cs / 5);
        childCfg.setStrategy(base.getStrategy());
        childCfg.setSeparators(base.getSeparators());
        childCfg.setTokenLimit(base.getTokenLimit());
        return Splitter.splitParentChild(text, parentCfg, childCfg);
    }

    private static List<String> resolveChain(String text, SplitterConfig cfg) {
        switch (cfg.getStrategy()) {
            case RagConstants.STRATEGY_HEADING:
                return Arrays.asList(RagConstants.TIER_HEADING, RagConstants.TIER_LEGACY);
            case RagConstants.STRATEGY_HEURISTIC:
                return Arrays.asList(RagConstants.TIER_HEURISTIC, RagConstants.TIER_LEGACY);
            case RagConstants.STRATEGY_RECURSIVE:
            case RagConstants.STRATEGY_LEGACY:
            case "":
                return List.of(RagConstants.TIER_LEGACY);
            default:
                DocProfile profile = ProfileDocument.profile(text);
                List<String> chain = new ArrayList<>();
                if (profile.mdHeadingTotal >= 3 && profile.headingDensity() > 0.005 && profile.dominantHeadingLevel() > 0) {
                    chain.add(RagConstants.TIER_HEADING);
                }
                int chapters = profile.germanChapterCount + profile.englishChapterCount + profile.chineseChapterCount;
                if (profile.heuristicMarkerTotal() >= 5 || profile.formFeedCount > 0 || chapters > 0) {
                    chain.add(RagConstants.TIER_HEURISTIC);
                }
                chain.add(RagConstants.TIER_LEGACY);
                return chain;
        }
    }

    private static List<Chunk> runTier(String tier, String text, SplitterConfig cfg) {
        switch (tier) {
            case RagConstants.TIER_HEADING:
                return HeadingSplitter.splitByHeadings(text, cfg, null);
            case RagConstants.TIER_HEURISTIC:
                return HeuristicSplitter.splitByHeuristics(text, cfg);
            default:
                return Splitter.splitText(text, cfg);
        }
    }
}
