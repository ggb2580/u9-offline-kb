package com.u9.kb.rag.chunker;

import com.u9.kb.rag.RagConstants;

import java.util.HashMap;
import java.util.Map;

public class DocProfile {
    public int totalChars;
    public int totalLines;
    public double avgLineLen;
    public double stdLineLen;
    public Map<Integer, Integer> mdHeadingCounts = new HashMap<>();
    public int mdHeadingTotal;
    public int numberedSectionCount;
    public int allCapsShortLineCount;
    public int blankParagraphBreaks;
    public int formFeedCount;
    public int visualSepCount;
    public int germanChapterCount;
    public int englishChapterCount;
    public int chineseChapterCount;
    public int repeatedFooterCount;
    public boolean hasTables;
    public boolean hasCode;
    public double codeRatio;
    public String detectedLang = RagConstants.LANG_MIXED;

    public double headingDensity() {
        return totalLines == 0 ? 0 : (double) mdHeadingTotal / totalLines;
    }

    public int dominantHeadingLevel() {
        if (mdHeadingTotal == 0) {
            return 0;
        }
        for (int level = 1; level <= 6; level++) {
            if (mdHeadingCounts.getOrDefault(level, 0) >= 3) {
                return level;
            }
        }
        for (int level = 6; level >= 1; level--) {
            if (mdHeadingCounts.getOrDefault(level, 0) > 0) {
                return level;
            }
        }
        return 0;
    }

    public int heuristicMarkerTotal() {
        return numberedSectionCount + germanChapterCount + englishChapterCount
                + chineseChapterCount + allCapsShortLineCount + visualSepCount + formFeedCount;
    }
}
