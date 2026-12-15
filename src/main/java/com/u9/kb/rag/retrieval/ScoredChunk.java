package com.u9.kb.rag.retrieval;

import com.u9.kb.knowledge.entity.KnowledgeDoc;

public class ScoredChunk {
    private Long chunkId;
    private Long docId;
    private String content;
    private String contextHeader;
    private String chunkType;
    private String parentChunkId;
    private String preChunkId;
    private String nextChunkId;
    private Integer chunkIndex;
    private Integer startAt;
    private Integer endAt;
    private String sourceLocators;
    private double score;
    private double vectorScore;
    private double keywordScore;
    private double modelScore;
    private double baseScore;
    private String matchType;
    private String title;
    private String fileName;
    private String fileType;
    private String sourceType;
    private String rawFilePath;
    private KnowledgeDoc doc;

    public ScoredChunk() {
    }

    public String passage() {
        String body = content == null ? "" : content.strip();
        String header = contextHeader == null ? "" : contextHeader.strip();
        return header.isEmpty() ? body : header + "\n\n" + body;
    }

    public Long getChunkId() {
        return chunkId;
    }

    public void setChunkId(Long chunkId) {
        this.chunkId = chunkId;
    }

    public Long getDocId() {
        return docId;
    }

    public void setDocId(Long docId) {
        this.docId = docId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getContextHeader() {
        return contextHeader;
    }

    public void setContextHeader(String contextHeader) {
        this.contextHeader = contextHeader;
    }

    public String getChunkType() {
        return chunkType;
    }

    public void setChunkType(String chunkType) {
        this.chunkType = chunkType;
    }

    public String getParentChunkId() {
        return parentChunkId;
    }

    public void setParentChunkId(String parentChunkId) {
        this.parentChunkId = parentChunkId;
    }

    public String getPreChunkId() {
        return preChunkId;
    }

    public void setPreChunkId(String preChunkId) {
        this.preChunkId = preChunkId;
    }

    public String getNextChunkId() {
        return nextChunkId;
    }

    public void setNextChunkId(String nextChunkId) {
        this.nextChunkId = nextChunkId;
    }

    public Integer getChunkIndex() {
        return chunkIndex;
    }

    public void setChunkIndex(Integer chunkIndex) {
        this.chunkIndex = chunkIndex;
    }

    public Integer getStartAt() {
        return startAt;
    }

    public void setStartAt(Integer startAt) {
        this.startAt = startAt;
    }

    public Integer getEndAt() {
        return endAt;
    }

    public void setEndAt(Integer endAt) {
        this.endAt = endAt;
    }

    public String getSourceLocators() {
        return sourceLocators;
    }

    public void setSourceLocators(String sourceLocators) {
        this.sourceLocators = sourceLocators;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }

    public double getVectorScore() {
        return vectorScore;
    }

    public void setVectorScore(double vectorScore) {
        this.vectorScore = vectorScore;
    }

    public double getKeywordScore() {
        return keywordScore;
    }

    public void setKeywordScore(double keywordScore) {
        this.keywordScore = keywordScore;
    }

    public double getModelScore() {
        return modelScore;
    }

    public void setModelScore(double modelScore) {
        this.modelScore = modelScore;
    }

    public double getBaseScore() {
        return baseScore;
    }

    public void setBaseScore(double baseScore) {
        this.baseScore = baseScore;
    }

    public String getMatchType() {
        return matchType;
    }

    public void setMatchType(String matchType) {
        this.matchType = matchType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getFileType() {
        return fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public String getRawFilePath() {
        return rawFilePath;
    }

    public void setRawFilePath(String rawFilePath) {
        this.rawFilePath = rawFilePath;
    }

    public KnowledgeDoc getDoc() {
        return doc;
    }

    public void setDoc(KnowledgeDoc doc) {
        this.doc = doc;
    }
}
