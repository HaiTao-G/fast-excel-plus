package io.gitee.handle;

import cn.idev.excel.write.handler.SheetWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.annotation.ExcelSheetStyle;
import io.gitee.util.ExcelColumnIndexResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;

/**
 * Excel Sheet Style Write Handler
 * <p>
 * Applies sheet-level styles (freeze pane, auto-filter, column width, zoom, grid lines)
 * per sheet based on {@link ExcelSheetStyle}.
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Slf4j
public class ExcelSheetStyleWriteHandler implements SheetWriteHandler {

    private final Class<?> defaultDataClass;

    /**
     * 构造 Sheet 级样式写处理器（运行期从 WriteSheetHolder 获取实体类）
     */
    public ExcelSheetStyleWriteHandler() {
        this(null);
    }

    /**
     * 使用指定实体类构造 Sheet 级样式写处理器
     */
    public ExcelSheetStyleWriteHandler(Class<?> dataClass) {
        this.defaultDataClass = dataClass;
    }

    /**
     * Sheet 创建后根据类上的 {@link ExcelSheetStyle} 注解应用冻结窗格、自动筛选、默认列宽、缩放比例与网格线显隐
     */
    @Override
    public void afterSheetCreate(WriteWorkbookHolder writeWorkbookHolder, WriteSheetHolder writeSheetHolder) {
        Class<?> clazz = writeSheetHolder.getClazz() != null ? writeSheetHolder.getClazz() : defaultDataClass;
        ExcelSheetStyle styleAnnotation = findStyleAnnotation(clazz);
        if (styleAnnotation == null) {
            return;
        }
        applySheetStyles(writeSheetHolder, writeSheetHolder.getSheet(), clazz, styleAnnotation);
    }

    private ExcelSheetStyle findStyleAnnotation(Class<?> clazz) {
        for (Class<?> current = clazz; current != null && current != Object.class; current = current.getSuperclass()) {
            ExcelSheetStyle ann = current.getAnnotation(ExcelSheetStyle.class);
            if (ann != null) {
                return ann;
            }
        }
        return null;
    }

    private void applySheetStyles(WriteSheetHolder writeSheetHolder, Sheet sheet, Class<?> clazz, ExcelSheetStyle styleAnnotation) {
        int freezeRow = Math.max(0, styleAnnotation.freezeRow());
        int freezeColumn = Math.max(0, styleAnnotation.freezeColumn());
        if (freezeRow > 0 || freezeColumn > 0) {
            sheet.createFreezePane(freezeColumn, freezeRow, freezeColumn, freezeRow);
        }

        if (styleAnnotation.autoFilter()) {
            int firstRow = Math.max(0, styleAnnotation.autoFilterStartRow());
            int lastCol = resolveLastColumnIndex(writeSheetHolder, clazz);
            // 仅覆盖实际表头列，避免在 256 列上挂满多余筛选箭头
            sheet.setAutoFilter(new CellRangeAddress(firstRow, firstRow, 0, lastCol));
        }

        if (styleAnnotation.defaultColumnWidth() > 0) {
            sheet.setDefaultColumnWidth(styleAnnotation.defaultColumnWidth());
        }

        if (styleAnnotation.zoomScale() >= 10 && styleAnnotation.zoomScale() <= 400) {
            sheet.setZoom(styleAnnotation.zoomScale());
        }

        sheet.setDisplayGridlines(styleAnnotation.showGridLines());
    }

    private int resolveLastColumnIndex(WriteSheetHolder writeSheetHolder, Class<?> clazz) {
        int maxCol = 0;
        if (writeSheetHolder != null && writeSheetHolder.getExcelWriteHeadProperty() != null
                && writeSheetHolder.getExcelWriteHeadProperty().getHeadMap() != null
                && !writeSheetHolder.getExcelWriteHeadProperty().getHeadMap().isEmpty()) {
            for (Integer idx : writeSheetHolder.getExcelWriteHeadProperty().getHeadMap().keySet()) {
                if (idx != null && idx > maxCol) {
                    maxCol = idx;
                }
            }
            return maxCol;
        }
        if (clazz == null) {
            return 0;
        }
        for (Integer idx : ExcelColumnIndexResolver.resolveFieldColumnIndexes(clazz).values()) {
            if (idx != null && idx > maxCol) {
                maxCol = idx;
            }
        }
        return maxCol;
    }
}
