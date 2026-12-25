package io.gitee.handle;

import cn.idev.excel.write.handler.WorkbookWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.annotation.ConditionalFormat;
import io.gitee.annotation.ConditionalFormats;
import io.gitee.util.ExcelColumnIndexResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.*;

import java.lang.reflect.Field;
import java.util.*;

/**
 * Conditional Format Write Handler
 * <p>
 * Applies real POI/XSSF conditional formatting rules (data bars, color scales, icon sets,
 * average, rank, duplicate/unique, and formula rules) based on {@link ConditionalFormat}.
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Slf4j
public class ConditionalFormatWriteHandler implements WorkbookWriteHandler, cn.idev.excel.write.handler.SheetWriteHandler {

    private final Class<?> defaultDataClass;
    private final Map<String, SheetMeta> sheetMetaMap = new LinkedHashMap<>();

    /**
     * 构造无默认实体类的条件格式写处理器（运行期从各 Sheet 的 WriteSheetHolder 获取实体类型）
     */
    public ConditionalFormatWriteHandler() {
        this(null);
    }

    /**
     * 使用默认兜底实体类构造条件格式写处理器
     */
    public ConditionalFormatWriteHandler(Class<?> dataClass) {
        this.defaultDataClass = dataClass;
    }

    /**
     * Sheet 创建后解析并记录该 Sheet 各列的 {@link ConditionalFormat} 规则与表头行数
     */
    @Override
    public void afterSheetCreate(WriteWorkbookHolder writeWorkbookHolder, WriteSheetHolder writeSheetHolder) {
        Class<?> clazz = writeSheetHolder.getClazz() != null ? writeSheetHolder.getClazz() : defaultDataClass;
        if (clazz == null) {
            return;
        }
        Map<Integer, List<ConditionalFormat>> formatMap = resolveFormatMap(writeSheetHolder, clazz);
        if (formatMap.isEmpty()) {
            return;
        }
        int headRowNumber = ExcelColumnIndexResolver.resolveHeadRowNumber(writeSheetHolder);
        String sheetName = writeSheetHolder.getSheet().getSheetName();
        sheetMetaMap.put(sheetName, new SheetMeta(formatMap, Math.max(0, headRowNumber)));
    }

    /**
     * 工作簿写出结束前向各目标 XSSFSheet 批量写入原生 POI 条件格式规则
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
            log.warn("Conditional formatting only supported for XLSX format, current type: {}",
                    workbook.getClass().getSimpleName());
            return;
        }

        // 若未触发 afterSheetCreate（例如手工直接调用），用 defaultDataClass 兜底所有 Sheet
        if (sheetMetaMap.isEmpty() && defaultDataClass != null) {
            Map<Integer, List<ConditionalFormat>> fallback = resolveFormatMap(null, defaultDataClass);
            if (!fallback.isEmpty()) {
                for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                    sheetMetaMap.put(workbook.getSheetAt(i).getSheetName(), new SheetMeta(fallback, 1));
                }
            }
        }

        for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
            Sheet originalSheet = workbook.getSheetAt(i);
            if (originalSheet == null) {
                continue;
            }
            SheetMeta meta = sheetMetaMap.get(originalSheet.getSheetName());
            if (meta == null || meta.formatMap.isEmpty()) {
                continue;
            }
            int lastDataRow = originalSheet.getLastRowNum();
            if (lastDataRow < meta.headRowNumber) {
                continue;
            }
            XSSFSheet xssfSheet = xssfWorkbook.getSheetAt(i);
            applyConditionalFormats(xssfSheet, meta, lastDataRow);
        }
    }

    private Map<Integer, List<ConditionalFormat>> resolveFormatMap(WriteSheetHolder writeSheetHolder, Class<?> clazz) {
        Map<Integer, List<ConditionalFormat>> result = new LinkedHashMap<>();
        Map<Field, Integer> colMap = ExcelColumnIndexResolver.resolveFieldColumnIndexes(writeSheetHolder, clazz);
        for (Map.Entry<Field, Integer> entry : colMap.entrySet()) {
            Field field = entry.getKey();
            List<ConditionalFormat> formats = new ArrayList<>();
            ConditionalFormat single = field.getAnnotation(ConditionalFormat.class);
            if (single != null) {
                formats.add(single);
            }
            ConditionalFormats multi = field.getAnnotation(ConditionalFormats.class);
            if (multi != null) {
                Collections.addAll(formats, multi.value());
            }
            if (!formats.isEmpty()) {
                result.put(entry.getValue(), formats);
            }
        }
        return result;
    }

    private void applyConditionalFormats(XSSFSheet sheet, SheetMeta meta, int lastDataRow) {
        XSSFSheetConditionalFormatting sheetCF = sheet.getSheetConditionalFormatting();
        for (Map.Entry<Integer, List<ConditionalFormat>> entry : meta.formatMap.entrySet()) {
            int columnIndex = entry.getKey();
            for (ConditionalFormat format : entry.getValue()) {
                applyFormat(sheetCF, columnIndex, format, meta.headRowNumber, lastDataRow);
            }
        }
    }

    private void applyFormat(XSSFSheetConditionalFormatting sheetCF, int columnIndex,
                             ConditionalFormat format, int headRowNumber, int lastDataRow) {
        int startRow = headRowNumber;
        int endRow = lastDataRow;
        if (!format.applyToAll()) {
            startRow = Math.max(0, headRowNumber + format.startRow() - 1);
            if (format.endRow() > 0) {
                endRow = Math.min(lastDataRow, headRowNumber + format.endRow() - 1);
            }
        }
        if (endRow < startRow) {
            return;
        }

        CellRangeAddress[] regions = {new CellRangeAddress(startRow, endRow, columnIndex, columnIndex)};
        try {
            switch (format.type()) {
                case DATA_BAR:
                    applyDataBar(sheetCF, regions, format);
                    break;
                case COLOR_SCALE:
                    applyColorScale(sheetCF, regions, format);
                    break;
                case ICON_SET:
                    applyIconSet(sheetCF, regions, format);
                    break;
                case ABOVE_AVERAGE:
                case BELOW_AVERAGE:
                    applyAverageRule(sheetCF, regions, format);
                    break;
                case TOP_N:
                case BOTTOM_N:
                case TOP_PERCENT:
                case BOTTOM_PERCENT:
                    applyRankRule(sheetCF, regions, format);
                    break;
                case DUPLICATE_VALUES:
                case UNIQUE_VALUES:
                    applyDuplicateRule(sheetCF, regions, format);
                    break;
                case FORMULA:
                    applyFormulaRule(sheetCF, regions, format);
                    break;
                default:
                    log.warn("Unsupported conditional format type: {}", format.type());
            }
        } catch (Exception e) {
            log.error("Failed to apply conditional format {} to column {}", format.type(), columnIndex, e);
        }
    }

    private void applyDataBar(XSSFSheetConditionalFormatting sheetCF, CellRangeAddress[] regions,
                              ConditionalFormat format) {
        byte[] rgb = hexToRgb(format.color(), new byte[]{0x63, (byte) 0x8E, (byte) 0xC6});
        XSSFConditionalFormattingRule rule = sheetCF.createConditionalFormattingRule(new XSSFColor(rgb, null));
        XSSFDataBarFormatting dataBar = rule.getDataBarFormatting();
        if (dataBar != null) {
            dataBar.setIconOnly(format.showBarOnly());
        }
        sheetCF.addConditionalFormatting(regions, rule);
    }

    private void applyColorScale(XSSFSheetConditionalFormatting sheetCF, CellRangeAddress[] regions,
                                 ConditionalFormat format) {
        XSSFConditionalFormattingRule rule = sheetCF.createConditionalFormattingColorScaleRule();
        XSSFColorScaleFormatting colorScale = rule.getColorScaleFormatting();
        boolean hasMid = format.midColor() != null && !format.midColor().isEmpty();
        colorScale.setNumControlPoints(hasMid ? 3 : 2);

        ConditionalFormattingThreshold[] thresholds = colorScale.getThresholds();
        thresholds[0].setRangeType(ConditionalFormattingThreshold.RangeType.MIN);
        if (hasMid) {
            thresholds[1].setRangeType(ConditionalFormattingThreshold.RangeType.PERCENTILE);
            thresholds[1].setValue(50d);
            thresholds[2].setRangeType(ConditionalFormattingThreshold.RangeType.MAX);
            colorScale.setColors(new XSSFColor[]{
                    new XSSFColor(hexToRgb(format.minColor(), new byte[]{(byte) 0xF8, 0x69, 0x6B}), null),
                    new XSSFColor(hexToRgb(format.midColor(), new byte[]{(byte) 0xFF, (byte) 0xEB, (byte) 0x84}), null),
                    new XSSFColor(hexToRgb(format.maxColor(), new byte[]{0x63, (byte) 0xBE, 0x7B}), null)
            });
        } else {
            thresholds[1].setRangeType(ConditionalFormattingThreshold.RangeType.MAX);
            colorScale.setColors(new XSSFColor[]{
                    new XSSFColor(hexToRgb(format.minColor(), new byte[]{(byte) 0xF8, 0x69, 0x6B}), null),
                    new XSSFColor(hexToRgb(format.maxColor(), new byte[]{0x63, (byte) 0xBE, 0x7B}), null)
            });
        }
        sheetCF.addConditionalFormatting(regions, rule);
    }

    private void applyIconSet(XSSFSheetConditionalFormatting sheetCF, CellRangeAddress[] regions,
                              ConditionalFormat format) {
        IconMultiStateFormatting.IconSet iconSetType = mapIconSetType(format.iconSet());
        XSSFConditionalFormattingRule rule = sheetCF.createConditionalFormattingRule(iconSetType);
        XSSFIconMultiStateFormatting iconFmt = rule.getMultiStateFormatting();
        if (iconFmt != null) {
            iconFmt.setReversed(format.reverseIcons());
            iconFmt.setIconOnly(format.showIconOnly());
        }
        sheetCF.addConditionalFormatting(regions, rule);
    }

    private void applyAverageRule(XSSFSheetConditionalFormatting sheetCF, CellRangeAddress[] regions,
                                  ConditionalFormat format) {
        CellRangeAddress range = regions[0];
        String col = CellReference.convertNumToColString(range.getFirstColumn());
        int firstRowExcel = range.getFirstRow() + 1;
        int lastRowExcel = range.getLastRow() + 1;
        String op = format.type() == ConditionalFormat.FormatType.ABOVE_AVERAGE ? ">" : "<";
        String formula = String.format("%s%d%sAVERAGE($%s$%d:$%s$%d)",
                col, firstRowExcel, op, col, firstRowExcel, col, lastRowExcel);
        applyStyledFormula(sheetCF, regions, formula, format);
    }

    private void applyRankRule(XSSFSheetConditionalFormatting sheetCF, CellRangeAddress[] regions,
                               ConditionalFormat format) {
        CellRangeAddress range = regions[0];
        String col = CellReference.convertNumToColString(range.getFirstColumn());
        int firstRowExcel = range.getFirstRow() + 1;
        int lastRowExcel = range.getLastRow() + 1;
        int rank = Math.max(1, format.rank());
        String absRange = String.format("$%s$%d:$%s$%d", col, firstRowExcel, col, lastRowExcel);
        String cellRef = col + firstRowExcel;

        String formula;
        switch (format.type()) {
            case TOP_N:
                formula = String.format("%s>=LARGE(%s,MIN(%d,COUNT(%s)))", cellRef, absRange, rank, absRange);
                break;
            case BOTTOM_N:
                formula = String.format("%s<=SMALL(%s,MIN(%d,COUNT(%s)))", cellRef, absRange, rank, absRange);
                break;
            case TOP_PERCENT: {
                double p = Math.max(0.0, Math.min(1.0, 1.0 - rank / 100.0));
                formula = String.format(Locale.ROOT, "%s>=PERCENTILE(%s,%.4f)", cellRef, absRange, p);
                break;
            }
            case BOTTOM_PERCENT: {
                double p = Math.max(0.0, Math.min(1.0, rank / 100.0));
                formula = String.format(Locale.ROOT, "%s<=PERCENTILE(%s,%.4f)", cellRef, absRange, p);
                break;
            }
            default:
                return;
        }
        applyStyledFormula(sheetCF, regions, formula, format);
    }

    private void applyDuplicateRule(XSSFSheetConditionalFormatting sheetCF, CellRangeAddress[] regions,
                                    ConditionalFormat format) {
        CellRangeAddress range = regions[0];
        String col = CellReference.convertNumToColString(range.getFirstColumn());
        int firstRowExcel = range.getFirstRow() + 1;
        int lastRowExcel = range.getLastRow() + 1;
        String cmp = format.type() == ConditionalFormat.FormatType.DUPLICATE_VALUES ? ">1" : "=1";
        String formula = String.format("COUNTIF($%s$%d:$%s$%d,%s%d)%s",
                col, firstRowExcel, col, lastRowExcel, col, firstRowExcel, cmp);
        applyStyledFormula(sheetCF, regions, formula, format);
    }

    private void applyFormulaRule(XSSFSheetConditionalFormatting sheetCF, CellRangeAddress[] regions,
                                  ConditionalFormat format) {
        if (format.formula() == null || format.formula().trim().isEmpty()) {
            log.warn("Formula-based conditional format requires formula to be specified");
            return;
        }
        applyStyledFormula(sheetCF, regions, format.formula(), format);
    }

    private void applyStyledFormula(XSSFSheetConditionalFormatting sheetCF, CellRangeAddress[] regions,
                                    String formula, ConditionalFormat format) {
        XSSFConditionalFormattingRule rule = sheetCF.createConditionalFormattingRule(formula);

        byte[] fillRgb = hexToRgb(format.fillColor(), null);
        if (fillRgb != null) {
            XSSFPatternFormatting patternFmt = rule.createPatternFormatting();
            patternFmt.setFillBackgroundColor(new XSSFColor(fillRgb, null));
            patternFmt.setFillPattern(PatternFormatting.SOLID_FOREGROUND);
        }

        byte[] fontRgb = hexToRgb(format.fontColor(), null);
        if (fontRgb != null) {
            XSSFFontFormatting fontFmt = rule.createFontFormatting();
            fontFmt.setFontColor(new XSSFColor(fontRgb, null));
        }

        sheetCF.addConditionalFormatting(regions, rule);
    }

    private byte[] hexToRgb(String hexColor, byte[] fallback) {
        if (hexColor == null || hexColor.isEmpty()) {
            return fallback;
        }
        String hex = hexColor.startsWith("#") ? hexColor.substring(1) : hexColor;
        if (hex.length() != 6) {
            log.warn("Invalid hex color: {}", hexColor);
            return fallback;
        }
        try {
            return new byte[]{
                    (byte) Integer.parseInt(hex.substring(0, 2), 16),
                    (byte) Integer.parseInt(hex.substring(2, 4), 16),
                    (byte) Integer.parseInt(hex.substring(4, 6), 16)
            };
        } catch (NumberFormatException e) {
            log.warn("Invalid hex color: {}", hexColor);
            return fallback;
        }
    }

    private IconMultiStateFormatting.IconSet mapIconSetType(ConditionalFormat.IconSetType iconSetType) {
        switch (iconSetType) {
            case THREE_ARROWS:
                return IconMultiStateFormatting.IconSet.GYR_3_ARROW;
            case THREE_ARROWS_GRAY:
                return IconMultiStateFormatting.IconSet.GREY_3_ARROWS;
            case THREE_FLAGS:
                return IconMultiStateFormatting.IconSet.GYR_3_FLAGS;
            case THREE_TRAFFIC_LIGHTS_1:
                return IconMultiStateFormatting.IconSet.GYR_3_TRAFFIC_LIGHTS;
            case THREE_TRAFFIC_LIGHTS_2:
                return IconMultiStateFormatting.IconSet.GYR_3_TRAFFIC_LIGHTS_BOX;
            case THREE_SIGNS:
                return IconMultiStateFormatting.IconSet.GYR_3_SHAPES;
            case THREE_SYMBOLS:
                return IconMultiStateFormatting.IconSet.GYR_3_SYMBOLS_CIRCLE;
            case THREE_SYMBOLS_2:
                return IconMultiStateFormatting.IconSet.GYR_3_SYMBOLS;
            case FOUR_ARROWS:
                return IconMultiStateFormatting.IconSet.GYR_4_ARROWS;
            case FOUR_ARROWS_GRAY:
                return IconMultiStateFormatting.IconSet.GREY_4_ARROWS;
            case FOUR_RATING:
                return IconMultiStateFormatting.IconSet.RATINGS_4;
            case FOUR_RED_TO_BLACK:
                return IconMultiStateFormatting.IconSet.RB_4_TRAFFIC_LIGHTS;
            case FOUR_TRAFFIC_LIGHTS:
                return IconMultiStateFormatting.IconSet.GYRB_4_TRAFFIC_LIGHTS;
            case FIVE_ARROWS:
                return IconMultiStateFormatting.IconSet.GYYYR_5_ARROWS;
            case FIVE_ARROWS_GRAY:
                return IconMultiStateFormatting.IconSet.GREY_5_ARROWS;
            case FIVE_RATING:
                return IconMultiStateFormatting.IconSet.RATINGS_5;
            case FIVE_QUARTERS:
                return IconMultiStateFormatting.IconSet.QUARTERS_5;
            default:
                return IconMultiStateFormatting.IconSet.GYR_3_ARROW;
        }
    }

    private static final class SheetMeta {
        final Map<Integer, List<ConditionalFormat>> formatMap;
        final int headRowNumber;

        SheetMeta(Map<Integer, List<ConditionalFormat>> formatMap, int headRowNumber) {
            this.formatMap = formatMap;
            this.headRowNumber = headRowNumber;
        }
    }
}
