package io.gitee.handle;

import cn.idev.excel.write.handler.WorkbookWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.annotation.ExcelWatermark;
import io.gitee.programmatic.WatermarkConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.*;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Excel Watermark Write Handler
 * <p>
 * Generates watermark PNG once per workbook and embeds it across all sheets.
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Slf4j
public class ExcelWatermarkWriteHandler implements WorkbookWriteHandler {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final WatermarkConfig watermark;

    /**
     * 使用 {@link ExcelWatermark} 注解构造水印写入处理器
     */
    public ExcelWatermarkWriteHandler(ExcelWatermark watermark) {
        this(WatermarkConfig.fromAnnotation(watermark));
    }

    /**
     * 使用编程式 {@link WatermarkConfig} 构造水印写入处理器
     */
    public ExcelWatermarkWriteHandler(WatermarkConfig watermark) {
        this.watermark = watermark;
    }

    /**
     * 工作簿写出结束前渲染一次透明平铺水印 PNG 并挂载到所有 XSSFSheet
     */
    @Override
    public void afterWorkbookDispose(WriteWorkbookHolder writeWorkbookHolder) {
        if (watermark == null || !watermark.isEnabled() || watermark.getText() == null || watermark.getText().isEmpty()) {
            return;
        }

        try {
            Workbook workbook = writeWorkbookHolder.getWorkbook();
            XSSFWorkbook xssfWorkbook;
            if (workbook instanceof XSSFWorkbook) {
                xssfWorkbook = (XSSFWorkbook) workbook;
            } else if (workbook instanceof SXSSFWorkbook) {
                xssfWorkbook = ((SXSSFWorkbook) workbook).getXSSFWorkbook();
            } else {
                log.warn("Watermark only supported for XLSX format, current type: {}",
                        workbook.getClass().getSimpleName());
                return;
            }

            // 整个工作簿仅渲染并嵌入一次 PNG，避免多 Sheet 重复存储
            BufferedImage watermarkImage = createWatermarkImage();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(watermarkImage, "PNG", baos);
            int pictureIdx = xssfWorkbook.addPicture(baos.toByteArray(), Workbook.PICTURE_TYPE_PNG);

            for (int i = 0; i < xssfWorkbook.getNumberOfSheets(); i++) {
                XSSFSheet xssfSheet = xssfWorkbook.getSheetAt(i);
                Sheet sourceSheet = workbook.getSheetAt(i);
                addWatermarkToSheet(xssfSheet, sourceSheet, pictureIdx);
            }

            log.info("Successfully added watermark to Excel: {}", watermark.getText());
        } catch (Exception e) {
            log.error("Failed to add watermark to Excel", e);
        }
    }

    private void addWatermarkToSheet(XSSFSheet sheet, Sheet sourceSheet, int pictureIdx) {
        XSSFDrawing drawing = sheet.getDrawingPatriarch();
        if (drawing == null) {
            drawing = sheet.createDrawingPatriarch();
        }

        int lastRowNum = sourceSheet != null ? sourceSheet.getLastRowNum() : sheet.getLastRowNum();
        int lastColNum = 0;
        Sheet scanSheet = sourceSheet != null ? sourceSheet : sheet;
        for (int i = 0; i <= lastRowNum; i++) {
            Row row = scanSheet.getRow(i);
            if (row != null && row.getLastCellNum() > lastColNum) {
                lastColNum = row.getLastCellNum();
            }
        }

        int startRow = Math.max(0, watermark.getStartRow());
        int startCol = Math.max(0, watermark.getStartColumn());
        int endRow = Math.max(lastRowNum, startRow + 50);
        int endCol = Math.max(lastColNum, startCol + 20);

        // XSSFClientAnchor(dx1, dy1, dx2, dy2, col1, row1, col2, row2)
        XSSFClientAnchor anchor = new XSSFClientAnchor(0, 0, 0, 0, startCol, startRow, endCol, endRow);
        anchor.setAnchorType(ClientAnchor.AnchorType.DONT_MOVE_AND_RESIZE);
        drawing.createPicture(anchor, pictureIdx);
    }

    private BufferedImage createWatermarkImage() {
        Color color = parseColor(watermark.getColor());
        double clampedOpacity = Math.max(0.0, Math.min(1.0, watermark.getOpacity()));
        Color watermarkColor = new Color(color.getRed(), color.getGreen(), color.getBlue(),
                (int) Math.round(clampedOpacity * 255));

        int fontSize = Math.max(8, watermark.getFontSize());
        Font font = new Font(watermark.getFontName(), Font.BOLD, fontSize);
        String text = processWatermarkText(watermark.getText());

        int textWidth;
        int textHeight;
        BufferedImage tempImage = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D tempG2d = tempImage.createGraphics();
        try {
            tempG2d.setFont(font);
            FontMetrics fm = tempG2d.getFontMetrics();
            textWidth = Math.max(1, fm.stringWidth(text));
            textHeight = Math.max(1, fm.getHeight());
        } finally {
            tempG2d.dispose();
        }

        double radians = Math.toRadians(watermark.getRotation());
        int cellWidth = (int) Math.abs(textWidth * Math.cos(radians))
                + (int) Math.abs(textHeight * Math.sin(radians)) + 100;
        int cellHeight = (int) Math.abs(textWidth * Math.sin(radians))
                + (int) Math.abs(textHeight * Math.cos(radians)) + 100;

        int hSpacing = Math.max(0, watermark.getHorizontalSpacing());
        int vSpacing = Math.max(0, watermark.getVerticalSpacing());
        BufferedImage image = new BufferedImage(
                Math.max(1, cellWidth * 3 + hSpacing * 2),
                Math.max(1, cellHeight * 3 + vSpacing * 2),
                BufferedImage.TYPE_INT_ARGB);

        Graphics2D g2d = image.createGraphics();
        try {
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2d.setFont(font);
            g2d.setColor(watermarkColor);
            FontMetrics metrics = g2d.getFontMetrics();

            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    int x = col * (cellWidth + hSpacing) + cellWidth / 2;
                    int y = row * (cellHeight + vSpacing) + cellHeight / 2;
                    AffineTransform original = g2d.getTransform();
                    g2d.rotate(radians, x, y);
                    g2d.drawString(text, x - metrics.stringWidth(text) / 2, y + metrics.getAscent() / 2);
                    g2d.setTransform(original);
                }
            }
        } finally {
            g2d.dispose();
        }
        return image;
    }

    private String processWatermarkText(String text) {
        LocalDateTime now = LocalDateTime.now();
        return text.replace("${date}", now.format(DATE_FMT))
                .replace("${time}", now.format(TIME_FMT))
                .replace("${datetime}", now.format(DATETIME_FMT))
                .replace("${user.name}", System.getProperty("user.name", "User"));
    }

    private Color parseColor(String hexColor) {
        if (hexColor == null) {
            return Color.LIGHT_GRAY;
        }
        try {
            String hex = hexColor.startsWith("#") ? hexColor.substring(1) : hexColor;
            if (hex.length() != 6) {
                return Color.LIGHT_GRAY;
            }
            return new Color(
                    Integer.parseInt(hex.substring(0, 2), 16),
                    Integer.parseInt(hex.substring(2, 4), 16),
                    Integer.parseInt(hex.substring(4, 6), 16));
        } catch (Exception e) {
            log.warn("Invalid color format: {}, using default gray", hexColor);
            return Color.LIGHT_GRAY;
        }
    }
}
