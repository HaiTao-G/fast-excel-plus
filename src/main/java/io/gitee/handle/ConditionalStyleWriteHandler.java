package io.gitee.handle;

import cn.idev.excel.metadata.Head;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.write.handler.CellWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteTableHolder;
import io.gitee.annotation.CellStyleDef;
import io.gitee.annotation.Condition;
import io.gitee.annotation.ConditionalStyle;
import io.gitee.util.ExcelColumnIndexResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/**
 * 条件样式写处理器
 * <p>
 * 在 {@code afterCellDispose} 阶段即时克隆原单元格样式并应用条件样式，
 * 兼容 SXSSF 流式导出与 XSSF/HSSF，保留原数字/日期格式与边框，且无全量堆内存堆积。
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-17
 */
@Slf4j
public class ConditionalStyleWriteHandler implements CellWriteHandler {

    private final Class<?> defaultDataClass;
    private final Map<WriteSheetHolder, Map<Integer, List<CompiledCondition>>> sheetStyleCache = new IdentityHashMap<>();
    private final Map<Workbook, Map<String, CellStyle>> workbookStyleCache = new IdentityHashMap<>();

    /**
     * 构造条件样式写处理器（运行期从 WriteSheetHolder 自动识别实体类）
     */
    public ConditionalStyleWriteHandler() {
        this(null);
    }

    /**
     * 使用指定实体类构造条件样式写处理器
     */
    public ConditionalStyleWriteHandler(Class<?> dataClass) {
        this.defaultDataClass = dataClass;
    }

    /**
     * 返回处理器执行顺序（置于内置 FillStyle 之后以确保克隆到最终基础样式且不被覆盖）
     */
    @Override
    public int order() {
        // 确保在 FastExcel 内置 FillStyleCellWriteHandler 之后执行，避免样式被覆盖且可克隆最终基础样式
        return cn.idev.excel.constant.OrderConstant.FILL_STYLE + 100;
    }

    /**
     * 单元格写入完成后按优先级匹配 {@link ConditionalStyle} 条件并即时应用缓存的合并样式
     */
    @Override
    public void afterCellDispose(WriteSheetHolder writeSheetHolder, WriteTableHolder writeTableHolder,
                                 List<WriteCellData<?>> cellDataList, Cell cell, Head head,
                                 Integer relativeRowIndex, Boolean isHead) {
        if (Boolean.TRUE.equals(isHead) || cell == null) {
            return;
        }
        Class<?> clazz = writeSheetHolder.getClazz() != null ? writeSheetHolder.getClazz() : defaultDataClass;
        if (clazz == null) {
            return;
        }
        Map<Integer, List<CompiledCondition>> columnMap =
                sheetStyleCache.computeIfAbsent(writeSheetHolder, holder -> resolveColumnStyles(holder, clazz));
        List<CompiledCondition> conditions = columnMap.get(cell.getColumnIndex());
        if (conditions == null || conditions.isEmpty()) {
            return;
        }

        String cellValue = getCellValueAsString(cell);
        if (cellValue == null) {
            return;
        }

        Workbook workbook = writeSheetHolder.getSheet().getWorkbook();
        for (CompiledCondition compiled : conditions) {
            if (matchCondition(cellValue, compiled)) {
                CellStyle baseStyle = cell.getCellStyle();
                CellStyle merged = getOrCreateStyle(workbook, baseStyle, compiled.condition.style());
                cell.setCellStyle(merged);
                break;
            }
        }
    }

    private Map<Integer, List<CompiledCondition>> resolveColumnStyles(WriteSheetHolder writeSheetHolder, Class<?> dataClass) {
        Map<Integer, List<CompiledCondition>> map = new HashMap<>();
        Map<Field, Integer> colIndexes = ExcelColumnIndexResolver.resolveFieldColumnIndexes(writeSheetHolder, dataClass);
        for (Map.Entry<Field, Integer> entry : colIndexes.entrySet()) {
            ConditionalStyle conditionalStyle = entry.getKey().getAnnotation(ConditionalStyle.class);
            if (conditionalStyle != null && conditionalStyle.enabled()) {
                Condition[] conditions = conditionalStyle.conditions().clone();
                Arrays.sort(conditions, Comparator.comparingInt(Condition::priority));
                List<CompiledCondition> compiledList = new ArrayList<>(conditions.length);
                for (Condition c : conditions) {
                    compiledList.add(new CompiledCondition(c));
                }
                map.put(entry.getValue(), compiledList);
            }
        }
        return map;
    }

    private CellStyle getOrCreateStyle(Workbook workbook, CellStyle baseStyle, CellStyleDef styleDef) {
        short baseIdx = baseStyle != null ? baseStyle.getIndex() : -1;
        String cacheKey = baseIdx + "|" + styleDef.foregroundColor() + "|" + styleDef.backgroundColor() + "|"
                + styleDef.fontColor() + "|" + styleDef.fillPattern() + "|" + styleDef.bold() + "|"
                + styleDef.fontSize() + "|" + styleDef.horizontalAlignment() + "|" + styleDef.verticalAlignment();

        Map<String, CellStyle> cache = workbookStyleCache.computeIfAbsent(workbook, k -> new HashMap<>());
        return cache.computeIfAbsent(cacheKey, k -> createCellStyle(workbook, baseStyle, styleDef));
    }

    private CellStyle createCellStyle(Workbook workbook, CellStyle baseStyle, CellStyleDef styleDef) {
        CellStyle cellStyle = workbook.createCellStyle();
        if (baseStyle != null) {
            cellStyle.cloneStyleFrom(baseStyle);
        }

        FillPatternType fillPattern = resolveFillPattern(styleDef.fillPattern());
        String bgHex = !styleDef.backgroundColor().isEmpty() ? styleDef.backgroundColor() : styleDef.foregroundColor();

        if (cellStyle instanceof XSSFCellStyle) {
            XSSFCellStyle xssfStyle = (XSSFCellStyle) cellStyle;
            if (!bgHex.isEmpty()) {
                byte[] rgb = hexToRgb(bgHex);
                if (rgb != null) {
                    xssfStyle.setFillForegroundColor(new XSSFColor(rgb, null));
                    xssfStyle.setFillPattern(fillPattern);
                }
            }
            if (!styleDef.backgroundColor().isEmpty() && !styleDef.foregroundColor().isEmpty()) {
                byte[] fgRgb = hexToRgb(styleDef.foregroundColor());
                if (fgRgb != null) {
                    xssfStyle.setFillBackgroundColor(new XSSFColor(fgRgb, null));
                }
            }
        }

        if (!styleDef.fontColor().isEmpty() || styleDef.bold() || styleDef.fontSize() > 0) {
            Font font = workbook.createFont();
            if (baseStyle != null) {
                Font baseFont = workbook.getFontAt(baseStyle.getFontIndex());
                if (baseFont != null) {
                    font.setFontName(baseFont.getFontName());
                    font.setFontHeightInPoints(baseFont.getFontHeightInPoints());
                    font.setBold(baseFont.getBold());
                    font.setItalic(baseFont.getItalic());
                }
            }
            if (font instanceof XSSFFont && !styleDef.fontColor().isEmpty()) {
                byte[] rgb = hexToRgb(styleDef.fontColor());
                if (rgb != null) {
                    ((XSSFFont) font).setColor(new XSSFColor(rgb, null));
                }
            }
            if (styleDef.bold()) {
                font.setBold(true);
            }
            if (styleDef.fontSize() > 0) {
                font.setFontHeightInPoints(styleDef.fontSize());
            }
            cellStyle.setFont(font);
        }

        if (styleDef.horizontalAlignment() >= 0) {
            HorizontalAlignment[] values = HorizontalAlignment.values();
            if (styleDef.horizontalAlignment() < values.length) {
                cellStyle.setAlignment(HorizontalAlignment.forInt(styleDef.horizontalAlignment()));
            }
        }
        if (styleDef.verticalAlignment() >= 0) {
            VerticalAlignment[] values = VerticalAlignment.values();
            if (styleDef.verticalAlignment() < values.length) {
                cellStyle.setVerticalAlignment(VerticalAlignment.forInt(styleDef.verticalAlignment()));
            }
        }
        return cellStyle;
    }

    private FillPatternType resolveFillPattern(short patternCode) {
        if (patternCode >= 0) {
            try {
                return FillPatternType.forInt(patternCode);
            } catch (IllegalArgumentException ignored) {
                log.warn("Invalid fill pattern code: {}, falling back to SOLID_FOREGROUND", patternCode);
            }
        }
        return FillPatternType.SOLID_FOREGROUND;
    }

    private byte[] hexToRgb(String hexColor) {
        try {
            String hex = hexColor.startsWith("#") ? hexColor.substring(1) : hexColor;
            if (hex.length() != 6) {
                return null;
            }
            return new byte[]{
                    (byte) Integer.parseInt(hex.substring(0, 2), 16),
                    (byte) Integer.parseInt(hex.substring(2, 4), 16),
                    (byte) Integer.parseInt(hex.substring(4, 6), 16)
            };
        } catch (Exception e) {
            log.warn("Invalid hex color: {}", hexColor);
            return null;
        }
    }

    private String getCellValueAsString(Cell cell) {
        CellType cellType = cell.getCellType();
        if (cellType == CellType.FORMULA) {
            cellType = cell.getCachedFormulaResultType();
        }
        switch (cellType) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                }
                return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            default:
                return null;
        }
    }

    private boolean matchCondition(String cellValue, CompiledCondition compiled) {
        String expr = compiled.expr;
        if (cellValue == null || expr == null) {
            return false;
        }
        try {
            if (compiled.regexPattern != null) {
                return compiled.regexPattern.matcher(cellValue).matches();
            }
            if (expr.startsWith("spel:")) {
                log.warn("SpEL expressions are not yet supported: {}", expr);
                return false;
            }
            if (expr.startsWith(">=")) {
                return compareNumbers(cellValue, expr.substring(2), ">=");
            }
            if (expr.startsWith("<=")) {
                return compareNumbers(cellValue, expr.substring(2), "<=");
            }
            if (expr.startsWith(">")) {
                return compareNumbers(cellValue, expr.substring(1), ">");
            }
            if (expr.startsWith("<")) {
                return compareNumbers(cellValue, expr.substring(1), "<");
            }
            if ((expr.startsWith("[") || expr.startsWith("("))
                    && (expr.endsWith("]") || expr.endsWith(")"))) {
                return matchRange(cellValue, expr);
            }
            return cellValue.equals(expr);
        } catch (Exception e) {
            log.error("Error matching condition: {} with value: {}", expr, cellValue, e);
            return false;
        }
    }

    private boolean compareNumbers(String cellValue, String threshold, String operator) {
        try {
            BigDecimal value = new BigDecimal(cellValue.trim());
            BigDecimal thresholdValue = new BigDecimal(threshold.trim());
            int cmp = value.compareTo(thresholdValue);
            switch (operator) {
                case ">":
                    return cmp > 0;
                case ">=":
                    return cmp >= 0;
                case "<":
                    return cmp < 0;
                case "<=":
                    return cmp <= 0;
                default:
                    return false;
            }
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean matchRange(String cellValue, String rangeExpr) {
        try {
            boolean leftInclusive = rangeExpr.startsWith("[");
            boolean rightInclusive = rangeExpr.endsWith("]");
            String[] parts = rangeExpr.substring(1, rangeExpr.length() - 1).split(",");
            if (parts.length != 2) {
                return false;
            }
            BigDecimal value = new BigDecimal(cellValue.trim());
            BigDecimal min = new BigDecimal(parts[0].trim());
            BigDecimal max = new BigDecimal(parts[1].trim());
            boolean minCheck = leftInclusive ? value.compareTo(min) >= 0 : value.compareTo(min) > 0;
            boolean maxCheck = rightInclusive ? value.compareTo(max) <= 0 : value.compareTo(max) < 0;
            return minCheck && maxCheck;
        } catch (Exception e) {
            return false;
        }
    }

    private static final class CompiledCondition {
        final Condition condition;
        final String expr;
        final Pattern regexPattern;

        CompiledCondition(Condition condition) {
            this.condition = condition;
            this.expr = condition.value();
            this.regexPattern = (expr != null && expr.startsWith("regex:"))
                    ? Pattern.compile(expr.substring(6)) : null;
        }
    }
}
