package io.gitee.handle;

import cn.idev.excel.write.handler.RowWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteTableHolder;
import io.gitee.annotation.ExcelLine;
import io.gitee.util.ExcelColumnIndexResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Excel Line Number Write Handler
 * <p>
 * Automatically fills 1-based row numbers per sheet for fields annotated with {@link ExcelLine}.
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-23
 */
@Slf4j
public class ExcelLineWriteHandler implements RowWriteHandler {

    private final Class<?> defaultDataClass;
    private final Map<Class<?>, Integer> classLineColCache = new HashMap<>();
    private final Map<String, Integer> sheetCounters = new HashMap<>();

    public ExcelLineWriteHandler(Class<?> dataClass) {
        this.defaultDataClass = dataClass;
        if (dataClass != null) {
            classLineColCache.put(dataClass, resolveLineColumn(dataClass));
        }
    }

    private Integer resolveLineColumn(Class<?> clazz) {
        for (Map.Entry<Field, Integer> entry : ExcelColumnIndexResolver.resolveFieldColumnIndexes(clazz).entrySet()) {
            if (entry.getKey().isAnnotationPresent(ExcelLine.class)) {
                return entry.getValue();
            }
        }
        return -1;
    }

    @Override
    public void afterRowDispose(WriteSheetHolder writeSheetHolder, WriteTableHolder writeTableHolder,
                                Row row, Integer relativeRowIndex, Boolean isHead) {
        if (Boolean.TRUE.equals(isHead) || row == null) {
            return;
        }
        Class<?> clazz = writeSheetHolder.getClazz() != null ? writeSheetHolder.getClazz() : defaultDataClass;
        if (clazz == null) {
            return;
        }
        Integer colIndex = classLineColCache.computeIfAbsent(clazz, this::resolveLineColumn);
        if (colIndex == null || colIndex < 0) {
            return;
        }

        String sheetName = writeSheetHolder.getSheet().getSheetName();
        int rowNumber = sheetCounters.getOrDefault(sheetName, 0) + 1;
        sheetCounters.put(sheetName, rowNumber);

        Cell cell = row.getCell(colIndex);
        if (cell == null) {
            cell = row.createCell(colIndex);
        }
        cell.setCellValue(rowNumber);
        log.trace("Set row number {} at sheet '{}', row {}, col {}", rowNumber, sheetName, row.getRowNum(), colIndex);
    }
}
