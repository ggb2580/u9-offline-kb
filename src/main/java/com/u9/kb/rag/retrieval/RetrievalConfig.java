package com.u9.kb.rag.retrieval;

import com.u9.kb.rag.RagConstants;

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
        return embeddingTopK == null || embeddingTopK <= 0 ? RagConstants.DEFAULT_RETRIEVAL_TOP_K : embeddingTopK;
    }

    public double effectiveVectorThreshold() {
        return vectorThreshold == null || vectorThreshold <= 0 ? RagConstants.VECTOR_THRESHOLD : vectorThreshold;
    }

    public double effectiveKeywordThreshold() {
        return keywordThreshold == null || keywordThreshold <= 0 ? RagConstants.KEYWORD_THRESHOLD : keywordThreshold;
    }

    public int effectiveRerankTopK() {
        return rerankTopK == null || rerankTopK <= 0 ? RagConstants.RERANK_TOP_K : rerankTopK;
    }

    public double effectiveRerankThreshold() {
        return rerankThreshold == null ? RagConstants.RERANK_THRESHOLD : rerankThreshold;
    }

    public int effectiveRRFK() {
        return rrfK == null || rrfK <= 0 ? RagConstants.RRF_K : rrfK;
    }

    public double[] effectiveRRFWeights() {
        double v = rrfVectorWeight == null ? 0 : rrfVectorWeight;
        double k = rrfKeywordWeight == null ? 0 : rrfKeywordWeight;
        if (v == 0 && k == 0) {
            return new double[]{RagConstants.RRF_VECTOR_WEIGHT, RagConstants.RRF_KEYWORD_WEIGHT};
        }
        if (v <= 0) {
            v = RagConstants.RRF_VECTOR_WEIGHT;
        }
        if (k <= 0) {
            k = RagConstants.RRF_KEYWORD_WEIGHT;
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
