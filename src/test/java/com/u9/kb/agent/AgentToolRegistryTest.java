package com.u9.kb.agent;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AgentToolRegistryTest {

    @Test
    void registryLoadsBeans() {
        AgentToolRegistry registry = new AgentToolRegistry(java.util.List.of(
                new StubTool("knowledge_search", "知识库检索"),
                new StubTool("knowledge_stats", "文档统计")
        ));
        assertNotNull(registry.get("knowledge_search"));
        assertNull(registry.get("nonexistent"));
    }

    @Test
    void definitionsNonEmpty() {
        AgentToolRegistry registry = new AgentToolRegistry(java.util.List.of(
                new StubTool("knowledge_search", "知识库检索")
        ));
        assertFalse(registry.definitions().isEmpty());
        assertEquals(1, registry.definitions().size());
        java.util.Map<?, ?> def = registry.definitions().get(0);
        java.util.Map<?, ?> fn = (java.util.Map<?, ?>) def.get("function");
        assertEquals("knowledge_search", fn.get("name"));
    }

    private static final class StubTool implements AgentTool {
        private final String name;
        private final String desc;

        StubTool(String name, String desc) {
            this.name = name;
            this.desc = desc;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public String description() {
            return desc;
        }

        @Override
        public java.util.Map<String, Object> parameters() {
            return java.util.Map.of();
        }

        @Override
        public Result execute(java.util.Map<String, Object> args) {
            return Result.success("ok");
        }
    }
}
