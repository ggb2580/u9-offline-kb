package com.u9.kb.rag.chunker;

import java.util.regex.Matcher;

public final class ProfileDocument {

    private ProfileDocument() {
    }

    public static DocProfile profile(String text) {
        DocProfile p = new DocProfile();
        if (text == null || text.isEmpty()) {
            return p;
        }
        p.totalChars = text.codePointCount(0, text.length());
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\f') {
                p.formFeedCount++;
            }
        }

        FencedCode fence = new FencedCode();
        int codeChars = 0;
        int lineCount = 0;
        double squaredDeviations = 0;
        String[] lines = text.split("\n", -1);
        for (String rawLine : lines) {
            p.totalLines++;
            String trimmed = rawLine.strip();
            boolean[] fc = fence.consume(rawLine);
            if (fc[0]) {
                p.hasCode = true;
                if (!fc[1]) {
                    codeChars += rawLine.codePointCount(0, rawLine.length());
                }
                continue;
            }
            double len = rawLine.codePointCount(0, rawLine.length());
            lineCount++;
            double delta = len - p.avgLineLen;
            p.avgLineLen += delta / lineCount;
            squaredDeviations += delta * (len - p.avgLineLen);

            Matcher m = Patterns.MARKDOWN_HEADING.matcher(rawLine);
            if (m.find()) {
                int level = m.group(1).length();
                if (level >= 1 && level <= 6) {
                    p.mdHeadingCounts.merge(level, 1, Integer::sum);
                    p.mdHeadingTotal++;
                    continue;
                }
            }
            if (Patterns.NUMBERED_SECTION.matcher(rawLine).find()) {
                p.numberedSectionCount++;
            }
            if (Patterns.GERMAN_CHAPTER.matcher(rawLine).find()) {
                p.germanChapterCount++;
            }
            if (Patterns.ENGLISH_CHAPTER.matcher(rawLine).find()) {
                p.englishChapterCount++;
            }
            if (Patterns.CHINESE_CHAPTER.matcher(rawLine).find()) {
                p.chineseChapterCount++;
            }
            if (Patterns.ALL_CAPS_HEADING.matcher(rawLine).find()) {
                p.allCapsShortLineCount++;
            }
            if (Patterns.VISUAL_SEPARATOR.matcher(rawLine).find()) {
                p.visualSepCount++;
            }
            if (Patterns.PAGE_FOOTER.matcher(rawLine).find()) {
                p.repeatedFooterCount++;
            }
            if (trimmed.startsWith("|") && trimmed.endsWith("|")) {
                p.hasTables = true;
            }
        }
        if (lineCount > 0) {
            p.stdLineLen = Math.sqrt(squaredDeviations / lineCount);
        }
        if (p.totalChars > 0) {
            p.codeRatio = (double) codeChars / p.totalChars;
        }
        Matcher blank = Patterns.EXCESSIVE_BLANKS.matcher(text);
        while (blank.find()) {
            p.blankParagraphBreaks++;
        }
        String sample = text.length() > 4096 ? text.substring(0, 4096) : text;
        p.detectedLang = Tokens.detectLanguage(sample);
        return p;
    }
}
