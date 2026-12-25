package io.gitee.handle;

import cn.idev.excel.metadata.Head;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.write.handler.CellWriteHandler;
import cn.idev.excel.write.handler.WorkbookWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteTableHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.annotation.ExcelImage;
import io.gitee.util.ExcelColumnIndexResolver;
import io.gitee.util.ImageUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.hssf.usermodel.HSSFClientAnchor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.util.Units;

import java.io.*;
import java.lang.reflect.Field;
import java.util.*;

/**
 * 图片写入处理器
 * <p>
 * 支持将字段值作为图片导出到 Excel（URL、本地文件、字节数组、Base64），
 * 即时调整行高以兼容 SXSSF 流式导出，并钳制行高/列宽到 POI 合法上限。
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Slf4j
public class ImageWriteHandler implements CellWriteHandler, WorkbookWriteHandler {

    private static final int PADDING_PX = 4;
    private static final int SPACING_PX = 5;
    private static final int MAX_ROW_HEIGHT_TWIPS = 8190; // Excel 上限 409.5pt
    private static final int MAX_COLUMN_WIDTH = 255 * 256; // POI 上限 255 字符
    private static final int MAX_IMAGE_BYTES = 20 * 1024 * 1024; // 单图最大 20MB

    private final Class<?> defaultDataClass;
    private final Map<WriteSheetHolder, Map<Integer, ExcelImage>> sheetImageCache = new IdentityHashMap<>();
    private final Map<String, List<ImageInfo>> pendingImages = new HashMap<>();

    /**
     * 构造图片写入处理器（运行期从 WriteSheetHolder 自动识别实体类）
     */
    public ImageWriteHandler() {
        this(null);
    }

    /**
     * 使用指定实体类构造图片写入处理器
     */
    public ImageWriteHandler(Class<?> dataClass) {
        this.defaultDataClass = dataClass;
    }

    private Map<Integer, ExcelImage> resolveImageColumns(WriteSheetHolder writeSheetHolder, Class<?> clazz) {
        Map<Integer, ExcelImage> map = new HashMap<>();
        for (Map.Entry<Field, Integer> entry : ExcelColumnIndexResolver.resolveFieldColumnIndexes(writeSheetHolder, clazz).entrySet()) {
            ExcelImage ann = entry.getKey().getAnnotation(ExcelImage.class);
            if (ann != null) {
                map.put(entry.getValue(), ann);
            }
        }
        return map;
    }

    /**
     * 单元格写入完成后加载图片字节数据（URL / 本地文件 / Base64 / byte[] / List），即时撑开当前行高并暂存待绘制图片信息
     */
    @Override
    public void afterCellDispose(WriteSheetHolder writeSheetHolder, WriteTableHolder writeTableHolder,
                                 List<WriteCellData<?>> cellDataList, Cell cell, Head head,
                                 Integer relativeRowIndex, Boolean isHead) {
        if (Boolean.TRUE.equals(isHead) || cell == null || cellDataList == null || cellDataList.isEmpty()) {
            return;
        }
        Class<?> clazz = writeSheetHolder.getClazz() != null ? writeSheetHolder.getClazz() : defaultDataClass;
        if (clazz == null) {
            return;
        }
        ExcelImage excelImage = sheetImageCache
                .computeIfAbsent(writeSheetHolder, holder -> resolveImageColumns(holder, clazz))
                .get(cell.getColumnIndex());
        if (excelImage == null) {
            return;
        }

        Object cellValue = cellDataList.get(0).getData();
        if (cellValue == null) {
            return;
        }

        Sheet sheet = writeSheetHolder.getSheet();
        String sheetName = sheet.getSheetName();
        int rowIndex = cell.getRowIndex();
        int columnIndex = cell.getColumnIndex();

        try {
            List<byte[]> imageDataList = loadImageData(cellValue, excelImage);
            if (!imageDataList.isEmpty()) {
                // 即时调整当前行高，避免 SXSSF 刷盘后在 afterWorkbookDispose 中 getRow 返回 null
                Row row = cell.getRow();
                if (row != null) {
                    short requiredHeight = computeRowHeight(excelImage.height());
                    if (row.getHeight() < requiredHeight) {
                        row.setHeight(requiredHeight);
                    }
                }
                for (int i = 0; i < imageDataList.size(); i++) {
                    pendingImages.computeIfAbsent(sheetName, k -> new ArrayList<>())
                            .add(new ImageInfo(rowIndex, columnIndex, imageDataList.get(i),
                                    excelImage.width(), excelImage.height(),
                                    excelImage.anchorType(), i, imageDataList.size()));
                }
                cell.setCellValue("");
            }
        } catch (Exception e) {
            log.error("Failed to load image data for cell [{}, {}]: {}", rowIndex, columnIndex, e.getMessage());
            if (excelImage.showPlaceholderOnError()) {
                cell.setCellValue("图片加载失败");
            }
        }
    }

    private List<byte[]> loadImageData(Object cellValue, ExcelImage excelImage) throws Exception {
        List<byte[]> result = new ArrayList<>();
        if (cellValue instanceof Collection) {
            for (Object item : (Collection<?>) cellValue) {
                byte[] data = loadSingleImage(item, excelImage);
                if (data != null) {
                    result.add(data);
                }
            }
        } else {
            byte[] data = loadSingleImage(cellValue, excelImage);
            if (data != null) {
                result.add(data);
            }
        }
        return result;
    }

    private byte[] loadSingleImage(Object value, ExcelImage excelImage) throws Exception {
        if (value == null) {
            return null;
        }
        if (value instanceof byte[]) {
            return (byte[]) value;
        }

        String valueStr = value.toString().trim();
        if (valueStr.isEmpty()) {
            return null;
        }

        ExcelImage.ImageType type = excelImage.type();
        if (type == ExcelImage.ImageType.AUTO) {
            type = detectImageType(valueStr);
        }

        switch (type) {
            case URL:
                return loadImageFromUrl(valueStr, excelImage);
            case FILE:
                return loadImageFromFile(valueStr);
            case BASE64:
                return loadImageFromBase64(valueStr);
            case BYTES:
                log.warn("ExcelImage type is BYTES, but value is {}", value.getClass().getName());
                return null;
            default:
                log.warn("Unknown image type: {}", type);
                return null;
        }
    }

    private ExcelImage.ImageType detectImageType(String value) {
        if (value.startsWith("http://") || value.startsWith("https://")) {
            return ExcelImage.ImageType.URL;
        }
        if (value.startsWith("data:image/")) {
            return ExcelImage.ImageType.BASE64;
        }
        return ExcelImage.ImageType.FILE;
    }

    private byte[] loadImageFromUrl(String url, ExcelImage excelImage) throws Exception {
        boolean ignoreSsl = excelImage != null && excelImage.ignoreSsl();
        int connectTimeout = (excelImage != null && excelImage.connectTimeout() > 0) ? excelImage.connectTimeout() : 5000;
        int readTimeout = (excelImage != null && excelImage.readTimeout() > 0) ? excelImage.readTimeout() : 10000;
        return ImageUtils.downloadImageBytes(url, ignoreSsl, connectTimeout, readTimeout);
    }

    private byte[] loadImageFromFile(String filePath) throws Exception {
        File file = new File(filePath);
        if (!file.exists() || !file.isFile()) {
            throw new FileNotFoundException("Image file not found: " + filePath);
        }
        if (file.length() > MAX_IMAGE_BYTES) {
            throw new IOException("Image file exceeds max allowed size (" + MAX_IMAGE_BYTES + " bytes): " + filePath);
        }
        try (FileInputStream fis = new FileInputStream(file); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int bytesRead;
            int total = 0;
            while ((bytesRead = fis.read(buffer)) != -1) {
                total += bytesRead;
                if (total > MAX_IMAGE_BYTES) {
                    throw new IOException("Image file exceeds max allowed size: " + filePath);
                }
                baos.write(buffer, 0, bytesRead);
            }
            return baos.toByteArray();
        }
    }

    private byte[] loadImageFromBase64(String base64Str) {
        if (base64Str.contains(",")) {
            base64Str = base64Str.substring(base64Str.indexOf(",") + 1);
        }
        return Base64.getMimeDecoder().decode(base64Str);
    }

    /**
     * 工作簿写出结束前统一调整图片列宽并将所有暂存图片按指定锚点模式绘制进对应 Sheet
     */
    @Override
    public void afterWorkbookDispose(WriteWorkbookHolder writeWorkbookHolder) {
        if (pendingImages.isEmpty()) {
            return;
        }
        try {
            Workbook workbook = writeWorkbookHolder.getWorkbook();
            CreationHelper helper = workbook.getCreationHelper();

            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                List<ImageInfo> sheetImages = pendingImages.get(sheet.getSheetName());
                if (sheetImages == null || sheetImages.isEmpty()) {
                    continue;
                }
                Drawing<?> drawing = sheet.getDrawingPatriarch();
                if (drawing == null) {
                    drawing = sheet.createDrawingPatriarch();
                }
                for (ImageInfo imageInfo : sheetImages) {
                    try {
                        insertImage(workbook, sheet, drawing, helper, imageInfo);
                    } catch (Exception e) {
                        log.error("Failed to insert image at [{}, {}]: {}",
                                imageInfo.rowIndex, imageInfo.columnIndex, e.getMessage());
                    }
                }
            }
        } finally {
            pendingImages.clear();
        }
    }

    private void insertImage(Workbook workbook, Sheet sheet, Drawing<?> drawing, CreationHelper helper,
                             ImageInfo imageInfo) {
        Row row = sheet.getRow(imageInfo.rowIndex);
        if (row != null) {
            short requiredHeight = computeRowHeight(imageInfo.height);
            if (row.getHeight() < requiredHeight) {
                row.setHeight(requiredHeight);
            }
        }

        int totalWidth = imageInfo.totalImages > 1
                ? imageInfo.width * imageInfo.totalImages + SPACING_PX * (imageInfo.totalImages - 1)
                : imageInfo.width;
        int currentWidth = sheet.getColumnWidth(imageInfo.columnIndex);
        int newWidth = Math.min(MAX_COLUMN_WIDTH, ((totalWidth + PADDING_PX * 2 + 7) * 256) / 7);
        if (currentWidth < newWidth) {
            sheet.setColumnWidth(imageInfo.columnIndex, newWidth);
        }

        int pictureIdx = workbook.addPicture(imageInfo.imageData, resolvePoiPictureType(imageInfo.imageData));
        ClientAnchor anchor = helper.createClientAnchor();
        anchor.setAnchorType(resolvePoiAnchorType(imageInfo.anchorType));

        int offsetX = imageInfo.totalImages > 1 ? imageInfo.imageIndex * (imageInfo.width + SPACING_PX) : 0;

        if (anchor instanceof HSSFClientAnchor) {
            anchor.setCol1(imageInfo.columnIndex);
            anchor.setRow1(imageInfo.rowIndex);
            anchor.setDx1(20);
            anchor.setDy1(10);
            anchor.setCol2(imageInfo.columnIndex + 1);
            anchor.setRow2(imageInfo.rowIndex + 1);
            anchor.setDx2(0);
            anchor.setDy2(0);
        } else if (imageInfo.anchorType == ExcelImage.AnchorType.MOVE_AND_RESIZE && imageInfo.totalImages == 1) {
            anchor.setCol1(imageInfo.columnIndex);
            anchor.setRow1(imageInfo.rowIndex);
            anchor.setDx1(PADDING_PX * Units.EMU_PER_PIXEL);
            anchor.setDy1(PADDING_PX * Units.EMU_PER_PIXEL);
            anchor.setCol2(imageInfo.columnIndex + 1);
            anchor.setRow2(imageInfo.rowIndex + 1);
            anchor.setDx2(0);
            anchor.setDy2(0);
        } else {
            int startXPx = PADDING_PX + offsetX;
            int startYPx = PADDING_PX;
            anchor.setCol1(imageInfo.columnIndex);
            anchor.setRow1(imageInfo.rowIndex);
            anchor.setDx1(startXPx * Units.EMU_PER_PIXEL);
            anchor.setDy1(startYPx * Units.EMU_PER_PIXEL);
            anchor.setCol2(imageInfo.columnIndex);
            anchor.setRow2(imageInfo.rowIndex);
            anchor.setDx2((startXPx + imageInfo.width) * Units.EMU_PER_PIXEL);
            anchor.setDy2((startYPx + imageInfo.height) * Units.EMU_PER_PIXEL);
        }

        drawing.createPicture(anchor, pictureIdx);
    }

    private short computeRowHeight(int imageHeightPx) {
        long twips = Math.round(((Math.max(1, imageHeightPx) + PADDING_PX * 2 + 2) * 20.0) / 1.33);
        return (short) Math.min(MAX_ROW_HEIGHT_TWIPS, Math.max(200, twips));
    }

    private ClientAnchor.AnchorType resolvePoiAnchorType(ExcelImage.AnchorType anchorType) {
        if (anchorType == null) {
            return ClientAnchor.AnchorType.MOVE_DONT_RESIZE;
        }
        switch (anchorType) {
            case MOVE_AND_RESIZE:
                return ClientAnchor.AnchorType.MOVE_AND_RESIZE;
            case DONT_MOVE_AND_RESIZE:
                return ClientAnchor.AnchorType.DONT_MOVE_AND_RESIZE;
            case MOVE_DONT_RESIZE:
            default:
                return ClientAnchor.AnchorType.MOVE_DONT_RESIZE;
        }
    }

    private int resolvePoiPictureType(byte[] imageData) {
        String format = ImageUtils.detectImageFormat(imageData);
        if ("jpeg".equals(format) || "jpg".equals(format)) {
            return Workbook.PICTURE_TYPE_JPEG;
        }
        if ("bmp".equals(format)) {
            return Workbook.PICTURE_TYPE_DIB;
        }
        return Workbook.PICTURE_TYPE_PNG;
    }

    private static final class ImageInfo {
        final int rowIndex;
        final int columnIndex;
        final byte[] imageData;
        final int width;
        final int height;
        final ExcelImage.AnchorType anchorType;
        final int imageIndex;
        final int totalImages;

        ImageInfo(int rowIndex, int columnIndex, byte[] imageData, int width, int height,
                  ExcelImage.AnchorType anchorType, int imageIndex, int totalImages) {
            this.rowIndex = rowIndex;
            this.columnIndex = columnIndex;
            this.imageData = imageData;
            this.width = width;
            this.height = height;
            this.anchorType = anchorType != null ? anchorType : ExcelImage.AnchorType.MOVE_DONT_RESIZE;
            this.imageIndex = imageIndex;
            this.totalImages = totalImages;
        }
    }
}
