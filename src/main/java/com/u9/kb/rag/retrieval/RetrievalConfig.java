package com.u9.kb.rag.retrieval;

import com.u9.kb.rag.RagConstants;
import com.u9.kb.rag.RagSettings;

public class RetrievalConfig {
    private Integer embeddingTopK;
    private Double vectorThreshold;
    private Double keywordThreshold;
    private Integer rerankTopK;
    private Double rerankThreshold;
    private Integer rrfK;
    private Double rrfVectorWeight;
    private Double rrfKeywordWeight;

    public int effectiveEmbeddingTopK() {
        return embeddingTopK == null || embeddingTopK <= 0 ? RagSettings.retrievalTopK() : embeddingTopK;
    }

    public double effectiveVectorThreshold() {
        return vectorThreshold == null || vectorThreshold <= 0 ? RagSettings.vectorThreshold() : vectorThreshold;
    }

    public double effectiveKeywordThreshold() {
        return keywordThreshold == null || keywordThreshold <= 0 ? RagSettings.keywordThreshold() : keywordThreshold;
    }

    public int effectiveRerankTopK() {
        return rerankTopK == null || rerankTopK <= 0 ? RagSettings.rerankTopK() : rerankTopK;
    }

    public double effectiveRerankThreshold() {
        return rerankThreshold == null ? RagSettings.rerankThreshold() : rerankThreshold;
    }

    public int effectiveRRFK() {
        return rrfK == null || rrfK <= 0 ? RagSettings.rrfK() : rrfK;
    }

    public double[] effectiveRRFWeights() {
        double v = rrfVectorWeight == null ? 0 : rrfVectorWeight;
        double k = rrfKeywordWeight == null ? 0 : rrfKeywordWeight;
        if (v == 0 && k == 0) {
            return new double[]{RagSettings.rrfVectorWeight(), RagSettings.rrfKeywordWeight()};
        }
        if (v <= 0) {
            v = RagSettings.rrfVectorWeight();
        }
        if (k <= 0) {
            k = RagSettings.rrfKeywordWeight();
        }
        return new double[]{v, k};
    }

    public Integer getEmbeddingTopK() {
        return embeddingTopK;
    }

    public void setEmbeddingTopK(Integer embeddingTopK) {
        this.embeddingTopK = embeddingTopK;
    }

    public Double getVectorThreshold() {
        return vectorThreshold;
    }

    public void setVectorThreshold(Double vectorThreshold) {
        this.vectorThreshold = vectorThreshold;
    }

    public Double getKeywordThreshold() {
        return keywordThreshold;
    }

    public void setKeywordThreshold(Double keywordThreshold) {
        this.keywordThreshold = keywordThreshold;
    }

    public Integer getRerankTopK() {
        return rerankTopK;
    }

    public void setRerankTopK(Integer rerankTopK) {
        this.rerankTopK = rerankTopK;
    }

    public Double getRerankThreshold() {
        return rerankThreshold;
    }

    public void setRerankThreshold(Double rerankThreshold) {
        this.rerankThreshold = rerankThreshold;
    }

    public Integer getRrfK() {
        return rrfK;
    }

    public void setRrfK(Integer rrfK) {
        this.rrfK = rrfK;
    }

    public Double getRrfVectorWeight() {
        return rrfVectorWeight;
    }

    public void setRrfVectorWeight(Double rrfVectorWeight) {
        this.rrfVectorWeight = rrfVectorWeight;
    }

    public Double getRrfKeywordWeight() {
        return rrfKeywordWeight;
    }

    public void setRrfKeywordWeight(Double rrfKeywordWeight) {
        this.rrfKeywordWeight = rrfKeywordWeight;
    }
}
