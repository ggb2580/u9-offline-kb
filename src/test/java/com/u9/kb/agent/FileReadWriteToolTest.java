package com.u9.kb.agent;

import com.u9.kb.agent.tool.FileReadWriteTool;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FileReadWriteToolTest {

    private static final String TMP_UPLOAD = System.getProperty("java.io.tmpdir") + "/u9kb_test_upload";

    @Test
    void readWriteWithinUpload() {
        System.setProperty("upload.dir", TMP_UPLOAD);
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.register(FileReadWriteTool.class);
            ctx.refresh();
            FileReadWriteTool tool = ctx.getBean(FileReadWriteTool.class);

            String rel = "sessions/s1/doc_1.txt";
            assertTrue(tool.execute(Map.of("op", "write", "path", rel, "content", "hello world")).ok());
            var read = tool.execute(Map.of("op", "read", "path", rel));
            assertTrue(read.ok());
            assertTrue(read.content().contains("hello world"));

            Path p = Paths.get(TMP_UPLOAD, "sessions", "s1", "doc_1.txt");
            assertTrue(Files.exists(p));
        } finally {
            deleteDir(new File(TMP_UPLOAD));
        }
    }

    @Test
    void rejectsPathTraversal() {
        System.setProperty("upload.dir", TMP_UPLOAD);
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.register(FileReadWriteTool.class);
            ctx.refresh();
            FileReadWriteTool tool = ctx.getBean(FileReadWriteTool.class);

            assertFalse(tool.execute(Map.of("op", "read", "path", "../../etc/passwd")).ok());
            assertFalse(tool.execute(Map.of("op", "write", "path", "/etc/passwd", "content", "x")).ok());
            assertFalse(tool.execute(Map.of("op", "read", "path", "..")).ok());
        } finally {
            deleteDir(new File(TMP_UPLOAD));
        }
    }

    @Test
    void rejectsMissingOp() {
        System.setProperty("upload.dir", TMP_UPLOAD);
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.register(FileReadWriteTool.class);
            ctx.refresh();
            FileReadWriteTool tool = ctx.getBean(FileReadWriteTool.class);
            assertFalse(tool.execute(Map.of("path", "a.txt")).ok());
        } finally {
            deleteDir(new File(TMP_UPLOAD));
        }
    }

    private void deleteDir(File dir) {
        if (!dir.exists()) return;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isDirectory()) deleteDir(f);
                else f.delete();
            }
        }
        dir.delete();
    }
}
