package io.gitee.handle;

import cn.idev.excel.write.handler.WorkbookWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.annotation.ExcelComment;
import io.gitee.util.ExcelColumnIndexResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Excel Comment Write Handler
 * <p>
 * Adds header and data cell comments per sheet based on {@link ExcelComment}.
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Slf4j
public class ExcelCommentWriteHandler implements WorkbookWriteHandler, cn.idev.excel.write.handler.SheetWriteHandler {

    private final Class<?> defaultDataClass;
    private final Map<String, SheetMeta> sheetMetaMap = new LinkedHashMap<>();

    /**
     * 构造无默认实体类的批注写处理器（按各 Sheet 的实体类动态解析 {@link ExcelComment}）
     */
    public ExcelCommentWriteHandler() {
        this(null);
    }

    /**
     * 使用默认兜底实体类构造批注写处理器
     */
    public ExcelCommentWriteHandler(Class<?> dataClass) {
        this.defaultDataClass = dataClass;
    }

    /**
     * Sheet 创建后解析并记录当前 Sheet 需要添加表头/数据批注的列配置
     */
    @Override
    public void afterSheetCreate(WriteWorkbookHolder writeWorkbookHolder, WriteSheetHolder writeSheetHolder) {
        Class<?> clazz = writeSheetHolder.getClazz() != null ? writeSheetHolder.getClazz() : defaultDataClass;
        if (clazz == null) {
            return;
        }
        Map<Integer, ExcelComment> commentMap = resolveCommentMap(writeSheetHolder, clazz);
        if (commentMap.isEmpty()) {
            return;
        }
        int headRowCount = ExcelColumnIndexResolver.resolveHeadRowNumber(writeSheetHolder);
        int headerRowIdx = Math.max(0, headRowCount - 1);
        sheetMetaMap.put(writeSheetHolder.getSheet().getSheetName(), new SheetMeta(commentMap, headerRowIdx, headRowCount));
    }

    /**
     * 工作簿数据写出完成后统一向各 XSSFSheet 添加表头批注与动态占位符数据批注
     */
    @Override
    public void afterWorkbookDispose(WriteWorkbookHolder writeWorkbookHolder) {
        Workbook workbook = writeWorkbookHolder.getWorkbook();
        XSSFWorkbook xssfWorkbook;
        if (workbook instanceof XSSFWorkbook) {
            xssfWorkbook = (XSSFWorkbook) workbook;
        } else if (workbook instanceof SXSSFWorkbook) {
            xssfWorkbook = ((SXSSFWorkbook) workbook).getXSSFWorkbook();
        } else {
            log.warn("Comments only supported for XLSX format, current type: {}",
                    workbook.getClass().getSimpleName());
            return;
        }

        if (sheetMetaMap.isEmpty() && defaultDataClass != null) {
            Map<Integer, ExcelComment> fallback = resolveCommentMap(null, defaultDataClass);
            if (!fallback.isEmpty()) {
                for (int i = 0; i < xssfWorkbook.getNumberOfSheets(); i++) {
                    sheetMetaMap.put(xssfWorkbook.getSheetAt(i).getSheetName(), new SheetMeta(fallback, 0, 1));
                }
            }
        }

        for (int i = 0; i < xssfWorkbook.getNumberOfSheets(); i++) {
            XSSFSheet xssfSheet = xssfWorkbook.getSheetAt(i);
            SheetMeta meta = sheetMetaMap.get(xssfSheet.getSheetName());
            if (meta != null && !meta.commentMap.isEmpty()) {
                applyComments(xssfSheet, meta);
            }
        }
    }

    private Map<Integer, ExcelComment> resolveCommentMap(WriteSheetHolder writeSheetHolder, Class<?> clazz) {
        Map<Integer, ExcelComment> map = new LinkedHashMap<>();
        for (Map.Entry<Field, Integer> entry : ExcelColumnIndexResolver.resolveFieldColumnIndexes(writeSheetHolder, clazz).entrySet()) {
            ExcelComment ann = entry.getKey().getAnnotation(ExcelComment.class);
            if (ann != null) {
                map.put(entry.getValue(), ann);
            }
        }
        return map;
    }

    private void applyComments(XSSFSheet xssfSheet, SheetMeta meta) {
        CreationHelper factory = xssfSheet.getWorkbook().getCreationHelper();
        Drawing<?> drawing = xssfSheet.getDrawingPatriarch();
        if (drawing == null) {
            drawing = xssfSheet.createDrawingPatriarch();
        }

        for (Map.Entry<Integer, ExcelComment> entry : meta.commentMap.entrySet()) {
            int columnIndex = entry.getKey();
            ExcelComment annotation = entry.getValue();

            if (!annotation.headerComment().isEmpty()) {
                addComment(xssfSheet, drawing, factory, meta.headerRowIndex, columnIndex,
                        annotation.headerComment(), annotation);
            }
            if (!annotation.dataComment().isEmpty()) {
                addDataComments(xssfSheet, drawing, factory, columnIndex, annotation, meta.headRowCount);
            }
        }
    }

    private void addDataComments(XSSFSheet sheet, Drawing<?> drawing, CreationHelper factory,
                                 int columnIndex, ExcelComment annotation, int headRowCount) {
        int startRow = headRowCount;
        int endRow = sheet.getLastRowNum();
        if (!annotation.applyToAll()) {
            startRow = Math.max(headRowCount, headRowCount + annotation.startRow() - 1);
            if (annotation.endRow() > 0) {
                endRow = Math.min(endRow, headRowCount + annotation.endRow() - 1);
            }
        }

        for (int rowIndex = startRow; rowIndex <= endRow; rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }
            Cell cell = row.getCell(columnIndex);
            if (cell == null) {
                continue;
            }
            String commentText = generateCommentText(annotation.dataComment(), cell, rowIndex, columnIndex);
            addComment(sheet, drawing, factory, rowIndex, columnIndex, commentText, annotation);
        }
    }

    private void addComment(XSSFSheet sheet, Drawing<?> drawing, CreationHelper factory,
                            int rowIndex, int columnIndex, String commentText, ExcelComment annotation) {
        Row row = sheet.getRow(rowIndex);
        if (row == null) {
            row = sheet.createRow(rowIndex);
        }
        Cell cell = row.getCell(columnIndex);
        if (cell == null) {
            cell = row.createCell(columnIndex);
        }
        // 避免同一单元格重复设置批注抛 IllegalArgumentException
        if (cell.getCellComment() != null) {
            cell.removeCellComment();
        }

        ClientAnchor anchor = factory.createClientAnchor();
        anchor.setCol1(columnIndex + 1);
        anchor.setCol2(columnIndex + 1 + Math.max(1, annotation.width()));
        anchor.setRow1(rowIndex);
        anchor.setRow2(rowIndex + Math.max(1, annotation.height()));

        Comment comment = drawing.createCellComment(anchor);
        comment.setString(factory.createRichTextString(commentText));
        comment.setAuthor(annotation.author());
        comment.setVisible(annotation.visible());
        cell.setCellComment(comment);
    }

    private String generateCommentText(String template, Cell cell, int rowIndex, int columnIndex) {
        return template.replace("{value}", getCellValueAsString(cell))
                .replace("{row}", String.valueOf(rowIndex + 1))
                .replace("{col}", CellReference.convertNumToColString(columnIndex));
    }

    private String getCellValueAsString(Cell cell) {
        if (cell == null) {
            return "";
        }
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                }
                return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            case BLANK:
                return "";
            default:
                return cell.toString();
        }
    }

    private static final class SheetMeta {
        final Map<Integer, ExcelComment> commentMap;
        final int headerRowIndex;
        final int headRowCount;

        SheetMeta(Map<Integer, ExcelComment> commentMap, int headerRowIndex, int headRowCount) {
            this.commentMap = commentMap;
            this.headerRowIndex = headerRowIndex;
            this.headRowCount = headRowCount;
        }
    }
}
