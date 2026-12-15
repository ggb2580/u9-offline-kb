package com.u9.kb.rag.chunker;

import com.u9.kb.rag.RagConstants;

import java.util.Locale;

public final class Tokens {

    private Tokens() {
    }

    public static double charsPerToken(String lang) {
        if (RagConstants.LANG_EN.equals(lang)) {
            return RagConstants.CHARS_PER_TOKEN_EN;
        }
        if (RagConstants.LANG_DE.equals(lang)) {
            return RagConstants.CHARS_PER_TOKEN_DE;
        }
        if (RagConstants.LANG_ZH.equals(lang)) {
            return RagConstants.CHARS_PER_TOKEN_ZH;
        }
        return RagConstants.CHARS_PER_TOKEN_MIXED;
    }

    public static int approxTokenCount(String s, String lang) {
        if (s == null || s.isEmpty()) {
            return 0;
        }
        return approxTokenCountFromRuneLen(s.codePointCount(0, s.length()), lang);
    }

    public static int approxTokenCountFromRuneLen(int runeLen, String lang) {
        if (runeLen <= 0) {
            return 0;
        }
        double approx = runeLen / charsPerToken(lang);
        if (approx < 1) {
            return 1;
        }
        return (int) (approx + 0.5);
    }

    public static int charsForTokenLimit(int tokens, String lang) {
        if (tokens <= 0) {
            return 0;
        }
        return (int) (tokens * charsPerToken(lang) * RagConstants.TOKEN_SAFETY_FACTOR);
    }

    public static String detectLanguage(String s) {
        if (s == null || s.isEmpty()) {
            return RagConstants.LANG_MIXED;
        }
        int cjk = 0;
        int latin = 0;
        int umlaut = 0;
        for (int cp : s.codePoints().toArray()) {
            if ((cp >= 0x4E00 && cp <= 0x9FFF) || (cp >= 0xAC00 && cp <= 0xD7AF)
                    || (cp >= 0x3040 && cp <= 0x30FF)) {
                cjk++;
            } else if ((cp >= 'a' && cp <= 'z') || (cp >= 'A' && cp <= 'Z')) {
                latin++;
            }
            if (cp == 0xE4 || cp == 0xE6 || cp == 0xE9 || cp == 0xC4 || cp == 0xD6 || cp == 0xDC || cp == 0xDF) {
                umlaut++;
            }
        }
        int total = cjk + latin;
        if (total == 0) {
            return RagConstants.LANG_MIXED;
        }
        double cjkRatio = (double) cjk / total;
        double latinRatio = (double) latin / total;
        if (cjkRatio >= 0.15 && latinRatio >= 0.15) {
            return RagConstants.LANG_MIXED;
        }
        if (cjkRatio > 0.3) {
            return RagConstants.LANG_ZH;
        }
        if (umlaut > 0 || hasGermanWords(s)) {
            return RagConstants.LANG_DE;
        }
        return RagConstants.LANG_EN;
    }

    private static boolean hasGermanWords(String s) {
        String sample = s.length() > 512 ? s.substring(0, 512) : s;
        String lower = sample.toLowerCase(Locale.ROOT);
        String[] words = {" der ", " die ", " das ", " und ", " ist ", " nicht ", " mit ", " auf "};
        for (String w : words) {
            if (lower.contains(w)) {
                return true;
            }
        }
        return false;
    }
}
