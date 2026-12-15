package com.u9.kb.knowledge.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Component
public class DocumentParser {

    public String parse(MultipartFile file) throws Exception {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        byte[] bytes = file.getBytes();
        if (name.endsWith(".pdf")) return parsePdf(bytes);
        if (name.endsWith(".docx")) return parseDocx(bytes);
        if (name.endsWith(".doc")) throw new IllegalArgumentException("旧版 .doc 不支持，请另存为 .docx");
        if (name.endsWith(".xlsx") || name.endsWith(".xls")) return parseExcel(bytes, name.endsWith(".xlsx"));
        if (name.endsWith(".csv")) return new String(bytes, StandardCharsets.UTF_8);
        if (name.endsWith(".md") || name.endsWith(".txt") || name.endsWith(".markdown")) {
            return new String(bytes, StandardCharsets.UTF_8);
        }
        throw new IllegalArgumentException("不支持的文件类型：" + name + "（支持 PDF/DOCX/XLSX/XLS/CSV/MD/TXT）");
    }

    private String parsePdf(byte[] bytes) throws Exception {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(doc);
        }
    }

    private String parseDocx(byte[] bytes) throws Exception {
        try (InputStream in = new ByteArrayInputStream(bytes);
             XWPFDocument doc = new XWPFDocument(in);
             XWPFWordExtractor ex = new XWPFWordExtractor(doc)) {
            return ex.getText();
        }
    }

    private String parseExcel(byte[] bytes, boolean xlsx) throws Exception {
        StringBuilder sb = new StringBuilder();
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = new ByteArrayInputStream(bytes);
             Workbook wb = xlsx ? new XSSFWorkbook(in) : new HSSFWorkbook(in)) {
            for (int s = 0; s < wb.getNumberOfSheets(); s++) {
                Sheet sheet = wb.getSheetAt(s);
                String sheetName = sheet.getSheetName();
                if (sheetName != null && !sheetName.isBlank()) {
                    sb.append("【工作表：").append(sheetName).append("】\n");
                }
                for (int r = 0; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    StringBuilder line = new StringBuilder();
                    int lastCol = row.getLastCellNum();
                    for (int c = 0; c < lastCol; c++) {
                        Cell cell = row.getCell(c);
                        String val = cell == null ? "" : formatter.formatCellValue(cell).trim();
                        if (!val.isEmpty()) {
                            if (line.length() > 0) line.append(" | ");
                            line.append(val);
                        }
                    }
                    if (line.length() > 0) sb.append(line).append('\n');
                }
            }
        }
        return sb.toString();
    }
}
