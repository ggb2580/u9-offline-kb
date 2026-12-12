package com.u9.kb.file.dto;

import lombok.Data;

@Data
public class FileInfo {

    private String name;

    private String url;

    private long size;

    private String createdAt;
}
