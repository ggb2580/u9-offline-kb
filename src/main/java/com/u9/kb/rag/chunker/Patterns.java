package com.u9.kb.rag.chunker;

import java.util.regex.Pattern;

public final class Patterns {

    private Patterns() {
    }

    public static final Pattern MARKDOWN_HEADING = Pattern.compile("(?m)^(#{1,6})\\s+(.+?)(?:[ \\t]+#+)?\\s*$");
    public static final Pattern NUMBERED_SECTION = Pattern.compile("(?m)^[ \\t]*(?:\\d+(?:\\.\\d+){1,3}\\.?|(?:\\d+|[IVX]{1,5})\\.)[ \\t]+\\S.{0,200}$");
    public static final Pattern ALL_CAPS_HEADING = Pattern.compile("(?m)^[ \\t]*([A-ZÄÖÜ][A-ZÄÖÜ \\-]{3,80}):?\\s*$");
    public static final Pattern VISUAL_SEPARATOR = Pattern.compile("(?m)^[ \\t]*(?:-{3,}|={3,}|\\*{3,}|_{3,})[ \\t]*$");
    public static final Pattern EXCESSIVE_BLANKS = Pattern.compile("\\n{3,}");
    public static final Pattern PAGE_FOOTER = Pattern.compile("(?mi)^[ \\t]*(?:Seite|Page|页码?)\\s+\\d+(?:\\s*(?:von|of|/)\\s*\\d+)?[ \\t]*$");
    public static final Pattern GERMAN_CHAPTER = Pattern.compile("(?m)^[ \\t]*(?:Kapitel|Abschnitt|Teil)\\s+(?:[0-9]+|[IVX]{1,5})[\\.: ].{0,200}$");
    public static final Pattern ENGLISH_CHAPTER = Pattern.compile("(?m)^[ \\t]*(?:Chapter|Section|Part)\\s+(?:[0-9]+|[IVX]{1,5})[\\.: ].{0,200}$");
    public static final Pattern CHINESE_CHAPTER = Pattern.compile("(?m)^[ \\t]*第[ \\t]*[一二三四五六七八九十百千零〇0-9]+[ \\t]*(?:章|节|節|部分|篇)[ \\t]?.{0,200}$");

    public static final Pattern PROTECTED_BLOCK_MATH = Pattern.compile("(?s)\\$\\$.*?\\$\\$");
    public static final Pattern PROTECTED_IMAGE = Pattern.compile("!\\[[^\\]\\n]{0,200}\\]\\([^)\\n]{1,500}\\)");
    public static final Pattern PROTECTED_LINK = Pattern.compile("\\[[^\\]\\n]{1,200}\\]\\([^)\\n]{1,500}\\)");
    public static final Pattern PROTECTED_TABLE_HEADER = Pattern.compile("(?m)[ ]*(?:\\|[^|\\n]*)+\\|[\\r\\n]+\\s*(?:\\|\\s*:?-{3,}:?\\s*)+\\|[\\r\\n]+");
    public static final Pattern PROTECTED_TABLE_ROW = Pattern.compile("(?m)[ ]*(?:\\|[^|\\n]*)+\\|[\\r\\n]+");
    public static final Pattern PROTECTED_FENCED_CODE = Pattern.compile("(?s)```(?:\\w+)?[\\r\\n].*?```");
    public static final Pattern PROTECTED_INLINE_CODE = Pattern.compile("`[^`\\r\\n]+`");

    public static final Pattern IMAGE_REF = Pattern.compile("!\\[([^\\]]*)\\]\\(([^()\\s]*(?:\\([^)]*\\)[^()\\s]*)*)\\)");

    public static final Pattern QUESTION_WORDS = Pattern.compile("^(什么是|什么|如何|怎么|怎样|为什么|为何|哪个|哪些|谁|何时|何地|请问|请告诉我|帮我|我想知道|我想了解)");
    public static final Pattern QUOTED_PHRASE = Pattern.compile("[\"'「」『』]([^\"'「」『』]+)[\"'「」『』]");
    public static final Pattern DELIMITER = Pattern.compile("[,，;；、。！？!?\\s]+");
}
