package com.u9.kb.rag;

public final class RagConstants {

    private RagConstants() {
    }

    public static final int DEFAULT_CHUNK_SIZE = 512;
    public static final int DEFAULT_CHUNK_OVERLAP = 80;
    public static final int MAX_PROTECTED_SIZE = 7500;
    public static final int ABSOLUTE_MAX_SIZE = 7500;
    public static final int SEMANTIC_OVERLAP_LOOKBEHIND = 4;
    public static final int MIN_TINY_CHUNK = 50;
    public static final int COALESCE_MIN_TARGET = 200;
    public static final int DEFAULT_PARENT_CHUNK_SIZE = 4096;
    public static final int DEFAULT_CHILD_CHUNK_SIZE = 384;

    public static final String STRATEGY_AUTO = "auto";
    public static final String STRATEGY_HEADING = "heading";
    public static final String STRATEGY_HEURISTIC = "heuristic";
    public static final String STRATEGY_RECURSIVE = "recursive";
    public static final String STRATEGY_LEGACY = "legacy";

    public static final String TIER_HEADING = "heading";
    public static final String TIER_HEURISTIC = "heuristic";
    public static final String TIER_LEGACY = "legacy";

    public static final String LANG_EN = "en";
    public static final String LANG_DE = "de";
    public static final String LANG_ZH = "zh";
    public static final String LANG_MIXED = "mixed";

    public static final double CHARS_PER_TOKEN_EN = 4.0;
    public static final double CHARS_PER_TOKEN_DE = 4.5;
    public static final double CHARS_PER_TOKEN_ZH = 1.7;
    public static final double CHARS_PER_TOKEN_MIXED = 3.0;
    public static final double TOKEN_SAFETY_FACTOR = 0.9;

    public static final int PRIO_FORM_FEED = 100;
    public static final int PRIO_NUMBERED_HEAD = 90;
    public static final int PRIO_CHAPTER_MARKER = 85;
    public static final int PRIO_ALL_CAPS_HEADING = 70;
    public static final int PRIO_VISUAL_SEP = 60;
    public static final int PRIO_PAGE_FOOTER = 50;
    public static final int PRIO_BLANK_BLOCK = 40;

    public static final int MAX_RETRIEVAL_POOL_SIZE = 500;
    public static final int DEFAULT_RETRIEVAL_TOP_K = 50;
    public static final int MAX_REQUESTED_RESULTS = 200;
    public static final int RRF_K = 60;
    public static final double RRF_VECTOR_WEIGHT = 0.7;
    public static final double RRF_KEYWORD_WEIGHT = 0.3;
    public static final double VECTOR_THRESHOLD = 0.15;
    public static final double KEYWORD_THRESHOLD = 0.3;
    public static final int RERANK_TOP_K = 10;
    public static final double RERANK_THRESHOLD = 0.2;
    public static final double RERANK_DEGRADE_FACTOR = 0.7;
    public static final double RERANK_DEGRADE_FLOOR = 0.3;
    public static final double RERANK_FALLBACK_MIN_SCORE = 0.15;
    public static final int RERANK_MAX_CANDIDATES = 200;
    public static final double COMPOSITE_MODEL_WEIGHT = 0.6;
    public static final double COMPOSITE_BASE_WEIGHT = 0.3;
    public static final double COMPOSITE_SOURCE_WEIGHT = 0.1;
    public static final double WEB_SOURCE_WEIGHT = 0.95;
    public static final double MMR_LAMBDA = 0.7;
    public static final double OVERLAP_THRESHOLD = 0.85;
    public static final int MAX_OVERLAP_SIZE_RATIO = 3;
    public static final double MAX_SHORTER_ONLY_FRACTION = 0.02;

    public static final int QUERY_MAX_VARIANTS = 5;
    public static final double HISTORY_MIN_SIMILARITY = 0.3;
    public static final double HISTORY_SCORE_DISCOUNT = 0.6;
    public static final int MAX_HISTORY_RESULTS = 3;
    public static final int HISTORY_FETCH_COUNT = 20;
    public static final int SHORT_CONTEXT_MIN_LEN = 350;
    public static final int SHORT_CONTEXT_MAX_LEN = 850;

    public static final int QUESTION_COUNT_DEFAULT = 3;
    public static final int QUESTION_COUNT_MAX = 10;
    public static final int QUESTION_BATCH_SIZE = 20;
    public static final int INDEX_WINDOW_SIZE = 200;
    public static final int REEMBED_WINDOW = 100;
    public static final int DOCUMENT_MAX_RETRY = 3;
    public static final int POST_PROCESS_MAX_RETRY = 3;
}
