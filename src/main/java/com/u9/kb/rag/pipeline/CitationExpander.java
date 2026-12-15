package com.u9.kb.rag.pipeline;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class CitationExpander {

    private static final Pattern REF_TAG = Pattern.compile("(?i)<ref\\s+id\\s*=\\s*\"([^\"]+)\"\\s*/?>");
    private static final Pattern ID_ATTR = Pattern.compile("(?i)\\bid\\s*=\\s*\"([^\"]*)\"");
    private static final Pattern ID_ATTR_SINGLE = Pattern.compile("(?i)\\bid\\s*=\\s*'([^']*)'");
    private static final Pattern HANDLE = Pattern.compile("(?i)^(chunk|doc|kb|url)://([0-9A-Za-z_\\-]*)$");

    private final Map<String, ScopedRef> registry = new LinkedHashMap<>();

    public record ScopedRef(String handle, String doc, String chunkId, String index, String type) {
    }

    public void register(List<?> chunks, java.util.function.Function<Object, String[]> mapper) {
        int idx = 1;
        for (Object o : chunks) {
            String[] info = mapper.apply(o);
            if (info == null) {
                continue;
            }
            String sourceIndex = info.length > 2 && info[2] != null ? info[2] : String.valueOf(idx);
            String handle = "chunk://" + sourceIndex;
            registry.put(handle, new ScopedRef(handle, info[0], info[1], sourceIndex, "kb"));
            idx++;
        }
    }

    public void clear() {
        registry.clear();
    }

    public String expandText(String text) {
        if (text == null || registry.isEmpty()) {
            return text == null ? "" : text;
        }
        Matcher m = REF_TAG.matcher(text);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (m.find()) {
            out.append(text, last, m.start());
            out.append(rewriteRefTag(m.group()));
            last = m.end();
        }
        out.append(text.substring(last));
        return out.toString();
    }

    public String rewriteRefTag(String tag) {
        String id = extractId(tag);
        if (id == null || id.isBlank()) {
            return "";
        }
        ScopedRef ref = registry.get(id.toLowerCase(Locale.ROOT));
        if (ref == null) {
            return "";
        }
        return "[来源" + ref.index() + "]";
    }

    private static final String[] INTERNAL_TAGS = {"ref", "kb", "web", "chunk_id", "context", "document", "title", "documents"};

    private static String internalTagName(String lower) {
        String s = lower;
        if (s.startsWith("</")) {
            s = s.substring(2);
        } else if (s.startsWith("<")) {
            s = s.substring(1);
        } else {
            return null;
        }
        for (String t : INTERNAL_TAGS) {
            if (s.startsWith(t)) {
                return t;
            }
        }
        return null;
    }

    private String extractId(String tag) {
        Matcher m = ID_ATTR.matcher(tag);
        if (m.find()) {
            return m.group(1);
        }
        m = ID_ATTR_SINGLE.matcher(tag);
        if (m.find()) {
            return m.group(1);
        }
        return null;
    }

    public static boolean isSourceTagPending(String lower) {
        return internalTagName(lower) != null;
    }

    private static String escapeAttr(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    public static class StreamExpander {
        private final CitationExpander owner;
        private String pending = "";

        public StreamExpander(CitationExpander owner) {
            this.owner = owner;
        }

        public String feed(String chunk) {
            if (chunk == null || owner.registry.isEmpty()) {
                return chunk == null ? "" : chunk;
            }
            String data = pending + chunk;
            pending = "";
            StringBuilder out = new StringBuilder();
            while (!data.isEmpty()) {
                int idx = data.indexOf('<');
                if (idx < 0) {
                    out.append(data);
                    break;
                }
                out.append(data, 0, idx);
                data = data.substring(idx);
                String lower = data.toLowerCase(Locale.ROOT);
                String tagName = internalTagName(lower);
                if (tagName != null) {
                    int end = data.indexOf('>');
                    if (end < 0) {
                        pending = data;
                        break;
                    }
                    String tag = data.substring(0, end + 1);
                    if ("ref".equals(tagName)) {
                        out.append(owner.rewriteRefTag(tag));
                    }
                    data = data.substring(end + 1);
                    continue;
                }
                out.append('<');
                data = data.substring(1);
            }
            return out.toString();
        }

        public String flush() {
            String p = pending;
            pending = "";
            if (p.isEmpty()) {
                return "";
            }
            if (isSourceTagPending(p.toLowerCase(Locale.ROOT))) {
                return "";
            }
            return owner.rewriteRefTag(p);
        }
    }

    public StreamExpander streamExpander() {
        return new StreamExpander(this);
    }
}
