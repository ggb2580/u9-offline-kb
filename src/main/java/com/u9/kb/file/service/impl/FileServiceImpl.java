package com.u9.kb.file.service.impl;

import com.u9.kb.article.service.ArticleService;
import com.u9.kb.common.BizException;
import com.u9.kb.common.ErrorCode;
import com.u9.kb.file.dto.FileInfo;
import com.u9.kb.file.service.FileService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Service
public class FileServiceImpl implements FileService {

    private final ArticleService articleService;
    private final Path root;
    private final String baseUrl;

    public FileServiceImpl(ArticleService articleService,
                           @Value("${upload.dir}") String uploadDir,
                           @Value("${upload.base-url}") String baseUrl) {
        this.articleService = articleService;
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.baseUrl = baseUrl;
    }

    @Override
    public FileInfo upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "文件不能为空");
        }
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot > 0 && dot < original.length() - 1) {
            String raw = original.substring(dot + 1).toLowerCase();
            boolean dangerous = java.util.Set.of("jsp", "jspx", "php", "asp", "aspx", "exe", "sh", "bat", "cmd").contains(raw);
            if (raw.matches("[a-z0-9]{1,10}") && !dangerous) {
                ext = "." + raw;
            }
        }
        String ym = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String name = UUID.randomUUID().toString().replace("-", "") + ext;
        Path dir = root.resolve(ym);
        try {
            Files.createDirectories(dir);
            Path target = dir.resolve(name);
            file.transferTo(target);
            FileInfo info = new FileInfo();
            info.setName(original);
            info.setUrl(baseUrl + "/" + ym + "/" + name);
            info.setSize(file.getSize());
            info.setCreatedAt(LocalDate.now().toString());
            return info;
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件上传失败");
        }
    }

    @Override
    public List<FileInfo> list() {
        List<FileInfo> result = new ArrayList<>();
        if (!Files.exists(root)) {
            return result;
        }
        try (Stream<Path> stream = Files.walk(root)) {
            stream.filter(Files::isRegularFile).forEach(p -> {
                String rel = root.relativize(p).toString().replace("\\", "/");
                FileInfo info = new FileInfo();
                info.setName(p.getFileName().toString());
                info.setUrl(baseUrl + "/" + rel);
                try {
                    info.setSize(Files.size(p));
                } catch (IOException e) {
                    info.setSize(0);
                }
                result.add(info);
            });
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件列表读取失败");
        }
        result.sort(Comparator.comparing(FileInfo::getUrl));
        return result;
    }

    @Override
    public void delete(String url) {
        Path target = resolveSafe(url);
        if (target == null || !Files.exists(target)) {
            throw new BizException(ErrorCode.NOT_FOUND, "文件不存在");
        }
        long refs = articleService.countReferencing(url);
        if (refs > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该文件被 " + refs + " 篇文章引用，无法删除");
        }
        try {
            Files.delete(target);
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件删除失败");
        }
    }

    private Path resolveSafe(String url) {
        if (url == null || !url.startsWith(baseUrl + "/")) {
            return null;
        }
        String rel = url.substring(baseUrl.length() + 1).replace("/", java.io.File.separator);
        Path target = root.resolve(rel).normalize();
        if (!target.startsWith(root)) {
            return null;
        }
        return target;
    }
}
