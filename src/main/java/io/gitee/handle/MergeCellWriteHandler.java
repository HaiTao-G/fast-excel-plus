package io.gitee.handle;

import cn.idev.excel.write.handler.RowWriteHandler;
import cn.idev.excel.write.handler.SheetWriteHandler;
import cn.idev.excel.write.handler.WorkbookWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteTableHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.annotation.ExcelMerge;
import io.gitee.util.ExcelColumnIndexResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.*;

/**
 * 单元格合并处理器
 * <p>
 * 自动合并相同值的单元格，支持依赖关系、多 Sheet 隔离与隐式列索引。
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-15
 */
@Slf4j
public class MergeCellWriteHandler implements RowWriteHandler, SheetWriteHandler, WorkbookWriteHandler {

    private final Class<?> defaultDataClass;
    private final Map<String, SheetMergeState> sheetStates = new LinkedHashMap<>();

    public MergeCellWriteHandler() {
        this(null);
    }

    public MergeCellWriteHandler(Class<?> dataClass) {
        this.defaultDataClass = dataClass;
    }

    @Override
    public void afterSheetCreate(WriteWorkbookHolder writeWorkbookHolder, WriteSheetHolder writeSheetHolder) {
        Class<?> clazz = writeSheetHolder.getClazz() != null ? writeSheetHolder.getClazz() : defaultDataClass;
        Sheet sheet = writeSheetHolder.getSheet();
        if (clazz == null || sheet == null) {
            return;
        }
        SheetMergeState state = buildSheetState(sheet, clazz);
        if (!state.mergeColumnMap.isEmpty()) {
            sheetStates.put(sheet.getSheetName(), state);
        }
    }

    @Override
    public void afterRowDispose(WriteSheetHolder writeSheetHolder, WriteTableHolder writeTableHolder,
                                Row row, Integer relativeRowIndex, Boolean isHead) {
        if (Boolean.TRUE.equals(isHead) || row == null) {
            return;
        }
        Sheet sheet = writeSheetHolder.getSheet();
        if (sheet == null) {
            return;
        }
        SheetMergeState state = sheetStates.get(sheet.getSheetName());
        if (state == null || state.mergeColumnMap.isEmpty()) {
            return;
        }

        int rowNum = row.getRowNum();
        if (state.firstDataRow < 0) {
            state.firstDataRow = rowNum;
        }
        int offset = rowNum - state.firstDataRow;
        if (offset < 0) {
            return;
        }
        while (state.rowDataList.size() <= offset) {
            state.rowDataList.add(new HashMap<>());
        }
        Map<Integer, String> rowValues = state.rowDataList.get(offset);
        for (Integer colIndex : state.trackedColumns) {
            rowValues.put(colIndex, getCellValue(row.getCell(colIndex)));
        }
    }

    @Override
    public void afterWorkbookDispose(WriteWorkbookHolder writeWorkbookHolder) {
        for (SheetMergeState state : sheetStates.values()) {
            if (!state.merged && state.sheet != null && !state.rowDataList.isEmpty()) {
                executeMerge(state);
            }
        }
    }

    /**
     * 手动执行指定 Sheet 的合并操作（幂等，防止与 afterWorkbookDispose 重复合并）
     */
    public void doMerge(Sheet sheet) {
        if (sheet == null) {
            return;
        }
        SheetMergeState state = sheetStates.get(sheet.getSheetName());
        if (state != null && !state.merged && !state.rowDataList.isEmpty()) {
            executeMerge(state);
        }
    }

    private SheetMergeState buildSheetState(Sheet sheet, Class<?> clazz) {
        Map<Field, Integer> allColumns = ExcelColumnIndexResolver.resolveFieldColumnIndexes(clazz);
        Map<String, Integer> fieldNameToCol = new HashMap<>(allColumns.size() * 2);
        for (Map.Entry<Field, Integer> entry : allColumns.entrySet()) {
            fieldNameToCol.put(entry.getKey().getName(), entry.getValue());
        }

        Map<Integer, MergeFieldInfo> mergeMap = new TreeMap<>();
        Set<Integer> tracked = new LinkedHashSet<>();

        for (Map.Entry<Field, Integer> entry : allColumns.entrySet()) {
            Field field = entry.getKey();
            ExcelMerge excelMerge = field.getAnnotation(ExcelMerge.class);
            if (excelMerge != null && excelMerge.enabled()) {
                int colIndex = entry.getValue();
                List<Integer> dependCols = new ArrayList<>();
                for (String dependName : excelMerge.dependOn()) {
                    Integer dependCol = fieldNameToCol.get(dependName);
                    if (dependCol != null) {
                        dependCols.add(dependCol);
                        tracked.add(dependCol);
                    } else {
                        log.warn("合并依赖字段 {} 在 {} 中不存在", dependName, clazz.getSimpleName());
                    }
                }
                mergeMap.put(colIndex, new MergeFieldInfo(dependCols));
                tracked.add(colIndex);
            }
        }
        return new SheetMergeState(sheet, mergeMap, tracked);
    }

    private void executeMerge(SheetMergeState state) {
        state.merged = true;
        int startRow = state.firstDataRow;
        int endRow = startRow + state.rowDataList.size() - 1;
        if (startRow < 0 || endRow <= startRow) {
            return;
        }

        for (Map.Entry<Integer, MergeFieldInfo> entry : state.mergeColumnMap.entrySet()) {
            mergeColumn(state, entry.getKey(), entry.getValue(), startRow, endRow);
        }
    }

    private void mergeColumn(SheetMergeState state, int columnIndex, MergeFieldInfo fieldInfo,
                             int startRow, int endRow) {
        int mergeStartRow = startRow;
        String previousValue = null;

        for (int row = startRow; row <= endRow + 1; row++) {
            String currentValue = null;
            boolean dependChanged = false;

            if (row <= endRow) {
                Map<Integer, String> rowData = state.rowDataList.get(row - startRow);
                currentValue = rowData.get(columnIndex);
                if (row > startRow && !fieldInfo.dependColumnIndexes.isEmpty()) {
                    Map<Integer, String> prevRowData = state.rowDataList.get(row - startRow - 1);
                    for (Integer dependCol : fieldInfo.dependColumnIndexes) {
                        if (!Objects.equals(rowData.get(dependCol), prevRowData.get(dependCol))) {
                            dependChanged = true;
                            break;
                        }
                    }
                }
            }

            boolean valueEqual = currentValue != null && Objects.equals(currentValue, previousValue);
            if (row == endRow + 1 || dependChanged || !valueEqual) {
                if (row - mergeStartRow > 1 && previousValue != null) {
                    state.sheet.addMergedRegionUnsafe(
                            new CellRangeAddress(mergeStartRow, row - 1, columnIndex, columnIndex));
                }
                mergeStartRow = row;
            }
            previousValue = currentValue;
        }
    }

    private String getCellValue(Cell cell) {
        if (cell == null) {
            return null;
        }
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            default:
                return null;
        }
    }

    private static final class MergeFieldInfo {
        final List<Integer> dependColumnIndexes;

        MergeFieldInfo(List<Integer> dependColumnIndexes) {
            this.dependColumnIndexes = dependColumnIndexes;
        }
    }

    private static final class SheetMergeState {
        final Sheet sheet;
        final Map<Integer, MergeFieldInfo> mergeColumnMap;
        final Set<Integer> trackedColumns;
        final List<Map<Integer, String>> rowDataList = new ArrayList<>();
        int firstDataRow = -1;
        boolean merged = false;

        SheetMergeState(Sheet sheet, Map<Integer, MergeFieldInfo> mergeColumnMap, Set<Integer> trackedColumns) {
            this.sheet = sheet;
            this.mergeColumnMap = mergeColumnMap;
            this.trackedColumns = trackedColumns;
        }
    }
}
