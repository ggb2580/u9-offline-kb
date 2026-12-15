package com.u9.kb.rag.chunker;

public class Chunk {
    private String content;
    private String contextHeader = "";
    private int seq;
    private int start;
    private int end;
    private String parentChunkId;

    public Chunk() {
    }

    public Chunk(String content, String contextHeader, int seq, int start, int end) {
        this.content = content;
        this.contextHeader = contextHeader == null ? "" : contextHeader;
        this.seq = seq;
        this.start = start;
        this.end = end;
    }

    public String embeddingContent() {
        String body = content == null ? "" : content.strip();
        return contextHeader.isEmpty() ? body : contextHeader + "\n\n" + body;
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
        this.contextHeader = contextHeader == null ? "" : contextHeader;
    }

    public int getSeq() {
        return seq;
    }

    public void setSeq(int seq) {
        this.seq = seq;
    }

    public int getStart() {
        return start;
    }

    public void setStart(int start) {
        this.start = start;
    }

    public int getEnd() {
        return end;
    }

    public void setEnd(int end) {
        this.end = end;
    }

    public String getParentChunkId() {
        return parentChunkId;
    }

    public void setParentChunkId(String parentChunkId) {
        this.parentChunkId = parentChunkId;
    }
}
