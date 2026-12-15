package com.u9.kb.rag.chunker;

import com.u9.kb.rag.RagConstants;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SplitterConfig {
    private int chunkSize;
    private int chunkOverlap;
    private List<String> separators = new ArrayList<>();
    private String strategy = "";
    private int tokenLimit;
    private List<String> languages = new ArrayList<>();

    public static SplitterConfig defaults() {
        SplitterConfig c = new SplitterConfig();
        c.setSeparators(new ArrayList<>(Arrays.asList("\n\n", "\n", "。")));
        return c;
    }

    public SplitterConfig ensureDefaults() {
        boolean sizeUnset = chunkSize <= 0;
        if (sizeUnset) {
            chunkSize = RagConstants.DEFAULT_CHUNK_SIZE;
        }
        if (chunkOverlap < 0 || (chunkOverlap == 0 && sizeUnset)) {
            chunkOverlap = RagConstants.DEFAULT_CHUNK_OVERLAP;
        }
        if (separators == null || separators.isEmpty()) {
            separators = new ArrayList<>(Arrays.asList("\n\n", "\n", "。"));
        }
        if (tokenLimit > 0) {
            int charBudget = Tokens.charsForTokenLimit(tokenLimit,
                    languages.isEmpty() ? RagConstants.LANG_MIXED : languages.get(0));
            if (charBudget > 0 && charBudget < chunkSize) {
                chunkSize = charBudget;
            }
        }
        if (chunkSize > 0 && chunkOverlap > chunkSize / 2) {
            chunkOverlap = chunkSize / 2;
        }
        return this;
    }

    public int getChunkSize() {
        return chunkSize;
    }

    public void setChunkSize(int chunkSize) {
        this.chunkSize = chunkSize;
    }

    public int getChunkOverlap() {
        return chunkOverlap;
    }

    public void setChunkOverlap(int chunkOverlap) {
        this.chunkOverlap = chunkOverlap;
    }

    public List<String> getSeparators() {
        return separators;
    }

    public void setSeparators(List<String> separators) {
        this.separators = separators == null ? new ArrayList<>() : new ArrayList<>(separators);
    }

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy == null ? "" : strategy;
    }

    public int getTokenLimit() {
        return tokenLimit;
    }

    public void setTokenLimit(int tokenLimit) {
        this.tokenLimit = tokenLimit;
    }

    public List<String> getLanguages() {
        return languages;
    }

    public void setLanguages(List<String> languages) {
        this.languages = languages == null ? new ArrayList<>() : new ArrayList<>(languages);
    }
}
