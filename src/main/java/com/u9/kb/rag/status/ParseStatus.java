package com.u9.kb.rag.status;

public final class ParseStatus {

    private ParseStatus() {
    }

    public static final String PENDING = "pending";
    public static final String PROCESSING = "processing";
    public static final String FINALIZING = "finalizing";
    public static final String COMPLETED = "completed";
    public static final String FAILED = "failed";
    public static final String DELETING = "deleting";
    public static final String CANCELLED = "cancelled";

    public static final String ENABLE_ENABLED = "enabled";
    public static final String ENABLE_DISABLED = "disabled";

    public static final String SUMMARY_NONE = "none";
    public static final String SUMMARY_PENDING = "pending";
    public static final String SUMMARY_PROCESSING = "processing";
    public static final String SUMMARY_COMPLETED = "completed";
    public static final String SUMMARY_FAILED = "failed";

    public static boolean isInFlight(String status) {
        return PENDING.equals(status) || PROCESSING.equals(status) || FINALIZING.equals(status);
    }
}
