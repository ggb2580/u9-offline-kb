package com.u9.kb.file.service;

import com.u9.kb.file.dto.FileInfo;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface FileService {

    FileInfo upload(MultipartFile file);

    List<FileInfo> list();

    void delete(String url);
}
