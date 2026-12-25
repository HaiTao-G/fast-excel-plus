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

    public ExcelSheetStyleWriteHandler() {
        this(null);
    }

    public ExcelSheetStyleWriteHandler(Class<?> dataClass) {
        this.defaultDataClass = dataClass;
    }

    @Override
    public void afterSheetCreate(WriteWorkbookHolder writeWorkbookHolder, WriteSheetHolder writeSheetHolder) {
        Class<?> clazz = writeSheetHolder.getClazz() != null ? writeSheetHolder.getClazz() : defaultDataClass;
        ExcelSheetStyle styleAnnotation = findStyleAnnotation(clazz);
        if (styleAnnotation == null) {
            return;
        }
        applySheetStyles(writeSheetHolder.getSheet(), clazz, styleAnnotation);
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

    private void applySheetStyles(Sheet sheet, Class<?> clazz, ExcelSheetStyle styleAnnotation) {
        int freezeRow = Math.max(0, styleAnnotation.freezeRow());
        int freezeColumn = Math.max(0, styleAnnotation.freezeColumn());
        if (freezeRow > 0 || freezeColumn > 0) {
            sheet.createFreezePane(freezeColumn, freezeRow, freezeColumn, freezeRow);
        }

        if (styleAnnotation.autoFilter()) {
            int firstRow = Math.max(0, styleAnnotation.autoFilterStartRow());
            int lastCol = resolveLastColumnIndex(clazz);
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

    private int resolveLastColumnIndex(Class<?> clazz) {
        if (clazz == null) {
            return 0;
        }
        int maxCol = 0;
        for (Integer idx : ExcelColumnIndexResolver.resolveFieldColumnIndexes(clazz).values()) {
            if (idx != null && idx > maxCol) {
                maxCol = idx;
            }
        }
        return maxCol;
    }
}
