package com.u9.kb.article.service;

import com.u9.kb.article.dto.ArticleImportResult;
import com.u9.kb.article.dto.ArticleSaveRequest;
import com.u9.kb.article.entity.Article;
import com.u9.kb.article.enums.ArticleStatus;
import com.u9.kb.category.dto.CategorySaveRequest;
import com.u9.kb.category.entity.Category;
import com.u9.kb.category.service.CategoryService;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.service.DocumentRenderService;
import com.u9.kb.knowledge.service.KnowledgeService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class ArticleImportService {

    private final ArticleService articleService;
    private final CategoryService categoryService;
    private final DocumentRenderService renderService;
    private final KnowledgeService knowledgeService;

    @Value("${upload.dir:./upload}")
    private String uploadDir;

    public ArticleImportService(ArticleService articleService, CategoryService categoryService,
                                DocumentRenderService renderService, KnowledgeService knowledgeService) {
        this.articleService = articleService;
        this.categoryService = categoryService;
        this.renderService = renderService;
        this.knowledgeService = knowledgeService;
    }

    public ArticleImportResult importFile(MultipartFile file, Long categoryId, String channelKey,
                                          String title, String status, boolean toKnowledge,
                                          boolean createCategory, String categoryName) {
        String original = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        String defaultTitle = original.contains(".") ? original.substring(0, original.lastIndexOf('.')) : original;
        String finalTitle = title != null && !title.isBlank() ? title.trim() : defaultTitle;
        String finalChannel = channelKey != null && !channelKey.isBlank() ? channelKey : "U9";

        Long targetCategory = categoryId;
        if (createCategory && (categoryName != null && !categoryName.isBlank())) {
            targetCategory = ensureCategory(finalChannel, categoryName.trim());
        }
        if (targetCategory == null) {
            targetCategory = ensureCategory(finalChannel, "文件导入");
        }
        Category category = categoryService.getById(targetCategory);
        if (category == null) {
            throw new IllegalArgumentException("栏目不存在");
        }
        String finalChannelKey = category.getChannelKey() != null && !category.getChannelKey().isBlank()
                ? category.getChannelKey() : finalChannel;

        String html;
        try {
            html = renderService.render(file.getBytes(), original);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("文件解析失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
        if (html == null || html.isBlank()) {
            throw new IllegalStateException("未能从文件中提取到可展示内容（可能是空文件或图片型文件）");
        }

        int imageCount = countOccurrences(html, "class=\"kb-img\"");

        Long docId = null;
        String sourceUrl = "";
        if (toKnowledge) {
            try {
                KnowledgeDoc doc = knowledgeService.upload(file);
                if (doc != null) {
                    docId = doc.getId();
                    sourceUrl = "/api/files/preview/doc/" + docId;
                    writeRenderPage(docId, html);
                }
            } catch (Exception ignore) {
            }
        }

        ArticleSaveRequest request = new ArticleSaveRequest();
        request.setCategoryId(targetCategory);
        request.setChannelKey(finalChannelKey);
        request.setTitle(finalTitle.length() > 195 ? finalTitle.substring(0, 195) : finalTitle);
        request.setSummary("来源文件：" + original + "（" + ext.toUpperCase() + "）");
        request.setContent(html);
        request.setKeywords(ext.toUpperCase());
        request.setSourceUrl(sourceUrl);
        request.setStatus(status != null && !status.isBlank() ? status : ArticleStatus.DRAFT.name());
        request.setSortNo(0);
        Article article = articleService.saveOrUpdateArticle(request);

        ArticleImportResult result = new ArticleImportResult();
        result.setArticleId(article.getId());
        result.setTitle(article.getTitle());
        result.setDocId(docId);
        result.setContentLength(html.length());
        result.setImageCount(imageCount);
        result.setStatus(article.getStatus());
        return result;
    }

    private Long ensureCategory(String channelKey, String name) {
        var existing = categoryService.lambdaQuery()
                .eq(Category::getChannelKey, channelKey)
                .eq(Category::getName, name)
                .eq(Category::getParentId, 0)
                .last("limit 1")
                .one();
        if (existing != null) return existing.getId();
        CategorySaveRequest request = new CategorySaveRequest();
        request.setChannelKey(channelKey);
        request.setParentId(0L);
        request.setName(name);
        request.setSortNo(900);
        request.setEnabled(true);
        request.setRemark("文件导入自动创建");
        return categoryService.saveOrUpdateCategory(request).getId();
    }

    private void writeRenderPage(Long docId, String html) {
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("kbrender");
            Files.createDirectories(dir);
            Path target = dir.resolve("doc_" + docId + ".html");
            Files.write(target, html.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignore) {
        }
    }

    private int countOccurrences(String text, String token) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(token, idx)) >= 0) {
            count++;
            idx += token.length();
        }
        return count;
    }
}
