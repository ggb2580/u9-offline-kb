package com.u9.kb.knowledge.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hslf.usermodel.HSLFPictureData;
import org.apache.poi.hslf.usermodel.HSLFPictureShape;
import org.apache.poi.hslf.usermodel.HSLFShape;
import org.apache.poi.hslf.usermodel.HSLFSlide;
import org.apache.poi.hslf.usermodel.HSLFSlideShow;
import org.apache.poi.hslf.usermodel.HSLFTextShape;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFGroupShape;
import org.apache.poi.xslf.usermodel.XSLFPictureData;
import org.apache.poi.xslf.usermodel.XSLFPictureShape;
import org.apache.poi.xslf.usermodel.XSLFShape;
import org.apache.poi.xslf.usermodel.XSLFSimpleShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTable;
import org.apache.poi.xslf.usermodel.XSLFTableCell;
import org.apache.poi.xslf.usermodel.XSLFTableRow;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class DocumentRenderService {

    private static final long MAX_RENDER_BYTES = 50L * 1024 * 1024;

    static {
        ZipSecureFile.setMinInflateRatio(0.01);
    }

    @Value("${upload.dir:./upload}")
    private String uploadDir;

    public String render(byte[] bytes, String filename) throws Exception {
        if (bytes == null || bytes.length > MAX_RENDER_BYTES) {
            throw new IllegalArgumentException("文件过大，上限 50MB");
        }
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (name.endsWith(".docx")) return renderDocx(bytes, filename);
        if (name.endsWith(".doc")) return renderDocLegacy(bytes, filename);
        if (name.endsWith(".pptx")) return renderPptx(bytes, filename);
        if (name.endsWith(".ppt")) return renderPptLegacy(bytes, filename);
        if (name.endsWith(".pdf")) return renderPdf(bytes, filename);
        if (name.endsWith(".xlsx") || name.endsWith(".xlsm") || name.endsWith(".xltx") || name.endsWith(".xlt")) {
            return renderExcel(bytes, filename, true);
        }
        if (name.endsWith(".xls")) return renderExcel(bytes, filename, false);
        if (name.endsWith(".md") || name.endsWith(".markdown") || name.endsWith(".txt") || name.endsWith(".csv")) {
            return renderText(bytes);
        }
        throw new IllegalArgumentException("不支持的文件类型：" + filename + "（支持 PDF/Word/PPT/Excel/Markdown/TXT/CSV）");
    }

    private String renderDocx(byte[] bytes, String filename) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = new ByteArrayInputStream(bytes); XWPFDocument doc = new XWPFDocument(in)) {
            Map<XWPFPictureData, String> picMap = new HashMap<>();
            for (XWPFPictureData pic : doc.getAllPictures()) {
                picMap.put(pic, saveImage(pic.getData(), filename, 1400));
            }
            for (IBodyElement el : doc.getBodyElements()) {
                if (el instanceof XWPFParagraph p) {
                    List<String> parts = new ArrayList<>();
                    for (org.apache.poi.xwpf.usermodel.XWPFRun run : p.getRuns()) {
                        String text = run.text();
                        if (text != null && !text.isEmpty()) parts.add("T:" + text);
                        for (org.apache.poi.xwpf.usermodel.XWPFPicture pic : run.getEmbeddedPictures()) {
                            String url = picMap.get(pic.getPictureData());
                            if (url == null) {
                                url = saveImage(pic.getPictureData().getData(), filename, 1400);
                                picMap.put(pic.getPictureData(), url);
                            }
                            parts.add("I:" + url);
                        }
                    }
                    if (parts.isEmpty()) {
                        String text = p.getText();
                        if (text != null && !text.isBlank()) parts.add("T:" + text);
                    }
                    sb.append(assemble(parts));
                } else if (el instanceof XWPFTable t) {
                    sb.append(renderDocxTable(t));
                }
            }
        }
        return sb.toString();
    }

    private String renderDocxTable(XWPFTable table) {
        StringBuilder sb = new StringBuilder("<table class=\"kb-table\">");
            for (XWPFTableRow row : table.getRows()) {
            sb.append("<tr>");
            for (XWPFTableCell cell : row.getTableCells()) {
                sb.append("<td>").append(esc(cell.getText()).replace("\n", "<br/>")).append("</td>");
            }
            sb.append("</tr>");
        }
        return sb.append("</table>").toString();
    }

    private String assemble(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            if (part.startsWith("I:")) {
                flushText(sb, text);
                sb.append("<img src=\"").append(part.substring(2)).append("\" class=\"kb-img\" />");
            } else {
                text.append(part.substring(2));
            }
        }
        flushText(sb, text);
        return sb.toString();
    }

    private void flushText(StringBuilder sb, StringBuilder text) {
        if (text.length() == 0) return;
        String value = text.toString();
        if (!value.isBlank()) {
            sb.append("<p>").append(esc(value).replace("\n", "<br/>")).append("</p>");
        }
        text.setLength(0);
    }

    private String renderPptx(byte[] bytes, String filename) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = new ByteArrayInputStream(bytes); XMLSlideShow ppt = new XMLSlideShow(in)) {
            int idx = 1;
            for (XSLFSlide slide : ppt.getSlides()) {
                List<Block> blocks = new ArrayList<>();
                collectXslf(slide.getShapes(), filename + "_p" + idx, blocks);
                blocks.sort(Comparator.comparingLong(Block::top).thenComparingLong(Block::left));
                sb.append("<div class=\"kb-slide\"><div class=\"kb-slide-no\">第 ")
                        .append(idx++).append(" 页</div>");
                for (Block block : blocks) sb.append(block.html());
                sb.append("</div>");
            }
        }
        return sb.toString();
    }

    private void collectXslf(List<XSLFShape> shapes, String src, List<Block> blocks) {
        if (shapes == null) return;
        for (XSLFShape shape : shapes) {
            if (shape instanceof XSLFGroupShape group) {
                collectXslf(group.getShapes(), src, blocks);
                continue;
            }
            long top = 0;
            long left = 0;
            if (shape instanceof XSLFSimpleShape simple && simple.getAnchor() != null) {
                top = Math.round(simple.getAnchor().getY());
                left = Math.round(simple.getAnchor().getX());
            }
            if (shape instanceof XSLFPictureShape picture) {
                try {
                    XSLFPictureData data = picture.getPictureData();
                    String url = saveImage(data.getData(), src, 1400);
                    blocks.add(new Block(top, left, "<img src=\"" + url + "\" class=\"kb-img\" />"));
                } catch (Exception ignore) {
                }
            } else if (shape instanceof XSLFTable table) {
                StringBuilder h = new StringBuilder("<table class=\"kb-table\">");
                for (XSLFTableRow row : table.getRows()) {
                    h.append("<tr>");
                    for (XSLFTableCell cell : row.getCells()) {
                        h.append("<td>").append(esc(cell.getText()).replace("\n", "<br/>")).append("</td>");
                    }
                    h.append("</tr>");
                }
                blocks.add(new Block(top, left, h.append("</table>").toString()));
            } else if (shape instanceof XSLFTextShape textShape) {
                String text = textShape.getText();
                if (text != null && !text.isBlank()) {
                    blocks.add(new Block(top, left, "<p>" + esc(text).replace("\n", "<br/>") + "</p>"));
                }
            }
        }
    }

    private String renderPdf(byte[] bytes, String filename) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            PDFRenderer renderer = new PDFRenderer(doc);
            PDFTextStripper stripper = new PDFTextStripper();
            int pages = doc.getNumberOfPages();
            for (int i = 0; i < pages; i++) {
                String text = "";
                try {
                    stripper.setStartPage(i + 1);
                    stripper.setEndPage(i + 1);
                    text = stripper.getText(doc).trim();
                } catch (Exception ignore) {
                }
                try {
                    BufferedImage image = renderer.renderImageWithDPI(i, 110f, ImageType.RGB);
                    String url = saveBufferedImage(image, filename + "_p" + (i + 1), 1600);
                    sb.append("<div class=\"kb-slide\"><div class=\"kb-slide-no\">第 ")
                            .append(i + 1).append(" 页</div><img src=\"")
                            .append(url).append("\" class=\"kb-img\" />");
                    if (!text.isEmpty()) {
                        sb.append("<p>").append(esc(text).replace("\n", "<br/>")).append("</p>");
                    }
                    sb.append("</div>");
                } catch (Exception ignore) {
                    if (!text.isEmpty()) {
                        sb.append("<p>").append(esc(text).replace("\n", "<br/>")).append("</p>");
                    }
                }
            }
        }
        return sb.toString();
    }

    private String renderExcel(byte[] bytes, String filename, boolean xlsx) throws Exception {
        StringBuilder sb = new StringBuilder();
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = new ByteArrayInputStream(bytes);
             Workbook wb = xlsx ? new XSSFWorkbook(in) : new HSSFWorkbook(in)) {
            for (int s = 0; s < wb.getNumberOfSheets(); s++) {
                Sheet sheet = wb.getSheetAt(s);
                sb.append("<h3>Sheet: ").append(esc(sheet.getSheetName())).append("</h3>");
                StringBuilder rows = new StringBuilder("<table class=\"kb-table\">");
                int last = Math.min(sheet.getLastRowNum(), 99);
                for (int r = 0; r <= last; r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    rows.append("<tr>");
                    int lastCol = Math.min(row.getLastCellNum(), 60);
                    for (int c = 0; c < lastCol; c++) {
                        Cell cell = row.getCell(c);
                        String val = cell == null ? "" : formatter.formatCellValue(cell).trim();
                        rows.append("<td>").append(esc(val)).append("</td>");
                    }
                    rows.append("</tr>");
                }
                sb.append(rows.append("</table>"));
            }
        }
        return sb.toString();
    }

    private String renderDocLegacy(byte[] bytes, String filename) {
        try (InputStream in = new ByteArrayInputStream(bytes); HWPFDocument doc = new HWPFDocument(in)) {
            String text = doc.getDocumentText();
            if (text != null && !text.isBlank()) {
                return "<p>" + esc(cleanLegacy(text)).replace("\n", "<br/>") + "</p>";
            }
        } catch (Exception ignore) {
        }
        return decodeLegacy(bytes);
    }

    private String renderPptLegacy(byte[] bytes, String filename) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = new ByteArrayInputStream(bytes); HSLFSlideShow ppt = new HSLFSlideShow(in)) {
            int idx = 1;
            for (HSLFSlide slide : ppt.getSlides()) {
                StringBuilder page = new StringBuilder();
                for (HSLFShape shape : slide.getShapes()) {
                    if (shape instanceof HSLFPictureShape picture) {
                        try {
                            HSLFPictureData data = picture.getPictureData();
                            String url = saveImage(data.getData(), filename + "_p" + idx, 1400);
                            page.append("<img src=\"").append(url).append("\" class=\"kb-img\" />");
                        } catch (Exception ignore) {
                        }
                    } else if (shape instanceof HSLFTextShape textShape) {
                        String text = textShape.getText();
                        if (text != null && !text.isBlank()) {
                            page.append("<p>").append(esc(text).replace("\n", "<br/>")).append("</p>");
                        }
                    }
                }
                sb.append("<div class=\"kb-slide\"><div class=\"kb-slide-no\">第 ")
                        .append(idx++).append(" 页</div>").append(page).append("</div>");
            }
        }
        return sb.toString();
    }

    private String renderText(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.contains("\uFFFD")) {
            String gbk = new String(bytes, java.nio.charset.Charset.forName("GBK"));
            if (!gbk.contains("\uFFFD")) text = gbk;
        }
        return "<p>" + esc(text).replace("\n", "<br/>") + "</p>";
    }

    private String decodeLegacy(byte[] bytes) {
        String text = new String(bytes, java.nio.charset.StandardCharsets.UTF_16LE);
        return "<p>" + esc(cleanLegacy(text)).replace("\n", "<br/>") + "</p>";
    }

    private String cleanLegacy(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (Character.isLetterOrDigit(c) || Character.isWhitespace(c)
                    || c == '，' || c == '。' || c == '：' || c == '；' || c == '、'
                    || c == '（' || c == '）' || c == '《' || c == '》' || c == '-'
                    || c == '_' || c == '.' || c == '/' || c == '\\' || c < 128) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String saveImage(byte[] data, String srcPath, int maxSide) throws Exception {
        BufferedImage image = null;
        try {
            image = ImageIO.read(new ByteArrayInputStream(data));
        } catch (Exception ignore) {
        }
        if (image != null) {
            return saveBufferedImage(image, srcPath, maxSide);
        }
        String base = baseName(srcPath);
        String hash = md5(data);
        String ext = guessExt(srcPath);
        String name = base + "_" + hash + "." + ext;
        writeImageFile(name, data);
        return urlOf(name);
    }

    private synchronized String saveBufferedImage(BufferedImage image, String srcPath, int maxSide) throws Exception {
        if (Math.max(image.getWidth(), image.getHeight()) > maxSide) {
            double scale = (double) maxSide / Math.max(image.getWidth(), image.getHeight());
            int w = Math.max(1, (int) (image.getWidth() * scale));
            int h = Math.max(1, (int) (image.getHeight() * scale));
            BufferedImage scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = scaled.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, 0, 0, w, h, null);
            g.dispose();
            image = scaled;
        } else if (image.getType() != BufferedImage.TYPE_INT_RGB) {
            BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.drawImage(image, 0, 0, null);
            g.dispose();
            image = rgb;
        }
        String signature = srcPath + "|" + image.getWidth() + "x" + image.getHeight() + "|" + hashOfImage(image);
        String name = baseName(srcPath) + "_" + md5(signature.getBytes(StandardCharsets.UTF_8)).substring(0, 10) + ".jpg";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        writeImageFile(name, out.toByteArray());
        return urlOf(name);
    }

    private String hashOfImage(BufferedImage image) {
        StringBuilder sb = new StringBuilder();
        int step = Math.max(1, image.getWidth() * image.getHeight() / 64);
        int count = 0;
        for (int y = 0; y < image.getHeight() && count < 64; y += step) {
            for (int x = 0; x < image.getWidth() && count < 64; x += step) {
                sb.append(Integer.toHexString(image.getRGB(x, y) & 0xffffff));
                count++;
            }
        }
        return md5(sb.toString().getBytes(StandardCharsets.UTF_8)).substring(0, 10);
    }

    private void writeImageFile(String name, byte[] data) throws Exception {
        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("kbimg");
        Files.createDirectories(dir);
        Path target = dir.resolve(name);
        if (!Files.exists(target)) Files.write(target, data);
    }

    private String urlOf(String name) {
        return "/upload/kbimg/" + name;
    }

    private String baseName(String path) {
        String clean = path == null ? "img" : path;
        int slash = Math.max(clean.lastIndexOf('/'), clean.lastIndexOf('\\'));
        if (slash >= 0) clean = clean.substring(slash + 1);
        int dot = clean.lastIndexOf('.');
        if (dot > 0) clean = clean.substring(0, dot);
        clean = clean.replaceAll("[^A-Za-z0-9_-]", "_");
        if (clean.length() > 24) clean = clean.substring(0, 24);
        return clean.isEmpty() ? "img" : clean;
    }

    private String guessExt(String path) {
        String clean = path == null ? "" : path.toLowerCase(Locale.ROOT);
        int dot = clean.lastIndexOf('.');
        if (dot < 0 || dot == clean.length() - 1) return "png";
        String ext = clean.substring(dot + 1);
        return switch (ext) {
            case "jpg", "jpeg" -> "jpg";
            case "gif" -> "gif";
            case "webp" -> "webp";
            default -> "png";
        };
    }

    private String md5(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(java.util.Arrays.hashCode(data));
        }
    }

    private String esc(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private record Block(long top, long left, String html) {
    }
}
