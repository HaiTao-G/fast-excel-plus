package io.gitee.handle;

import cn.idev.excel.write.handler.WorkbookWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.annotation.ExcelChart;
import io.gitee.programmatic.ChartConfig;
import io.gitee.util.ExcelColumnIndexResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.*;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * Excel Chart Write Handler
 * <p>
 * Creates charts in Excel sheets based on {@link ExcelChart} configuration.
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Slf4j
public class ExcelChartWriteHandler implements WorkbookWriteHandler, cn.idev.excel.write.handler.SheetWriteHandler {

    private final ChartConfig chartConfig;
    private final Class<?> dataClass;
    private final int dataStartRow;
    private final int dataEndRow;
    private String targetSheetName;
    private Map<Field, Integer> resolvedFieldColumns;

    /**
     * 使用 {@link ExcelChart} 注解配置构造图表写入处理器
     */
    public ExcelChartWriteHandler(ExcelChart chartConfig, Class<?> dataClass, int dataStartRow, int dataEndRow) {
        this(ChartConfig.fromAnnotation(chartConfig), dataClass, dataStartRow, dataEndRow);
    }

    /**
     * 使用编程式 {@link ChartConfig} 构造图表写入处理器
     */
    public ExcelChartWriteHandler(ChartConfig chartConfig, Class<?> dataClass, int dataStartRow, int dataEndRow) {
        this.chartConfig = chartConfig;
        this.dataClass = dataClass;
        this.dataStartRow = Math.max(0, dataStartRow);
        this.dataEndRow = dataEndRow;
    }

    /**
     * 记录匹配目标实体类的 Sheet 名称及其实际导出列索引映射
     */
    @Override
    public void afterSheetCreate(WriteWorkbookHolder writeWorkbookHolder, WriteSheetHolder writeSheetHolder) {
        if (targetSheetName == null && (dataClass == null || dataClass.equals(writeSheetHolder.getClazz()))) {
            targetSheetName = writeSheetHolder.getSheet().getSheetName();
            resolvedFieldColumns = ExcelColumnIndexResolver.resolveFieldColumnIndexes(writeSheetHolder, dataClass);
        }
    }

    /**
     * 在工作簿数据写入完成后基于数据行区间绘制 XDDF 原生图表
     */
    @Override
    public void afterWorkbookDispose(WriteWorkbookHolder writeWorkbookHolder) {
        if (chartConfig == null || !chartConfig.isEnabled()) {
            return;
        }
        try {
            Workbook workbook = writeWorkbookHolder.getWorkbook();
            if (workbook.getNumberOfSheets() == 0) {
                return;
            }
            XSSFWorkbook xssfWorkbook;
            if (workbook instanceof XSSFWorkbook) {
                xssfWorkbook = (XSSFWorkbook) workbook;
            } else if (workbook instanceof SXSSFWorkbook) {
                xssfWorkbook = ((SXSSFWorkbook) workbook).getXSSFWorkbook();
            } else {
                log.warn("Charts only supported for XLSX format, current type: {}",
                        workbook.getClass().getSimpleName());
                return;
            }

            XSSFSheet sheet = targetSheetName != null ? xssfWorkbook.getSheet(targetSheetName) : null;
            if (sheet == null) {
                sheet = xssfWorkbook.getSheetAt(0);
            }
            Sheet sourceSheet = workbook.getSheet(sheet.getSheetName());
            int maxRow = sourceSheet != null ? sourceSheet.getLastRowNum() : sheet.getLastRowNum();
            int effectiveEndRow = Math.min(dataEndRow, maxRow);
            if (effectiveEndRow < dataStartRow) {
                log.debug("No data rows for chart '{}' (start={}, end={})",
                        chartConfig.getTitle(), dataStartRow, effectiveEndRow);
                return;
            }

            createChart(sheet, effectiveEndRow);
        } catch (Exception e) {
            log.error("Failed to create chart: {}", e.getMessage(), e);
        }
    }

    private void createChart(XSSFSheet sheet, int effectiveEndRow) {
        XSSFDrawing drawing = sheet.getDrawingPatriarch();
        if (drawing == null) {
            drawing = sheet.createDrawingPatriarch();
        }
        XSSFClientAnchor anchor = drawing.createAnchor(
                0, 0, 0, 0,
                chartConfig.getStartColumn(), chartConfig.getStartRow(),
                chartConfig.getEndColumn(), chartConfig.getEndRow());

        XSSFChart chart = drawing.createChart(anchor);
        if (chartConfig.getTitle() != null && !chartConfig.getTitle().isEmpty()) {
            chart.setTitleText(chartConfig.getTitle());
            chart.setTitleOverlay(false);
        }

        switch (chartConfig.getType()) {
            case LINE:
                createCartesianChart(chart, sheet, ChartTypes.LINE, null, effectiveEndRow);
                break;
            case BAR:
                createCartesianChart(chart, sheet, ChartTypes.BAR, BarDirection.BAR, effectiveEndRow);
                break;
            case COLUMN:
                createCartesianChart(chart, sheet, ChartTypes.BAR, BarDirection.COL, effectiveEndRow);
                break;
            case AREA:
                createCartesianChart(chart, sheet, ChartTypes.AREA, null, effectiveEndRow);
                break;
            case PIE:
                createPieChart(chart, sheet, effectiveEndRow);
                break;
            case SCATTER:
                createScatterChart(chart, sheet, effectiveEndRow);
                break;
            default:
                log.warn("Unsupported chart type: {}", chartConfig.getType());
        }
    }

    private void createCartesianChart(XSSFChart chart, XSSFSheet sheet, ChartTypes chartType,
                                      BarDirection barDirection, int effectiveEndRow) {
        boolean horizontalBar = barDirection == BarDirection.BAR;
        XDDFChartAxis categoryAxis = chart.createCategoryAxis(horizontalBar ? AxisPosition.LEFT : AxisPosition.BOTTOM);
        XDDFValueAxis valueAxis = chart.createValueAxis(horizontalBar ? AxisPosition.BOTTOM : AxisPosition.LEFT);
        valueAxis.crossAxis(categoryAxis);
        categoryAxis.crossAxis(valueAxis);

        if (chartConfig.getXAxisTitle() != null && !chartConfig.getXAxisTitle().isEmpty()) {
            categoryAxis.setTitle(chartConfig.getXAxisTitle());
        }
        if (chartConfig.getYAxisTitle() != null && !chartConfig.getYAxisTitle().isEmpty()) {
            valueAxis.setTitle(chartConfig.getYAxisTitle());
        }

        XDDFChartData data = chart.createData(chartType, categoryAxis, valueAxis);
        if (barDirection != null && data instanceof XDDFBarChartData) {
            ((XDDFBarChartData) data).setBarDirection(barDirection);
        }

        addDataSeries(data, sheet, effectiveEndRow);
        if (data.getSeriesCount() > 0) {
            chart.plot(data);
            configureLegend(chart);
        }
    }

    private void createPieChart(XSSFChart chart, XSSFSheet sheet, int effectiveEndRow) {
        XDDFPieChartData data = (XDDFPieChartData) chart.createData(ChartTypes.PIE, null, null);
        if (chartConfig.getYAxisFields() != null && chartConfig.getYAxisFields().length > 0) {
            int xCol = findColumnIndex(sheet, chartConfig.getXAxisField());
            int yCol = findColumnIndex(sheet, chartConfig.getYAxisFields()[0]);
            if (xCol >= 0 && yCol >= 0) {
                XDDFDataSource<?> categories = createCategoryDataSource(sheet, xCol, effectiveEndRow);
                XDDFNumericalDataSource<Double> values = XDDFDataSourcesFactory.fromNumericCellRange(
                        sheet, new CellRangeAddress(dataStartRow, effectiveEndRow, yCol, yCol));
                XDDFPieChartData.Series series = (XDDFPieChartData.Series) data.addSeries(categories, values);
                series.setTitle(chartConfig.getYAxisFields()[0], null);
            }
        }
        if (data.getSeriesCount() > 0) {
            chart.plot(data);
            configureLegend(chart);
        }
    }

    private void createScatterChart(XSSFChart chart, XSSFSheet sheet, int effectiveEndRow) {
        XDDFValueAxis bottomAxis = chart.createValueAxis(AxisPosition.BOTTOM);
        XDDFValueAxis leftAxis = chart.createValueAxis(AxisPosition.LEFT);
        leftAxis.crossAxis(bottomAxis);
        bottomAxis.crossAxis(leftAxis);

        if (chartConfig.getXAxisTitle() != null && !chartConfig.getXAxisTitle().isEmpty()) {
            bottomAxis.setTitle(chartConfig.getXAxisTitle());
        }
        if (chartConfig.getYAxisTitle() != null && !chartConfig.getYAxisTitle().isEmpty()) {
            leftAxis.setTitle(chartConfig.getYAxisTitle());
        }

        XDDFScatterChartData data = (XDDFScatterChartData) chart.createData(ChartTypes.SCATTER, bottomAxis, leftAxis);
        data.setStyle(ScatterStyle.MARKER);
        addScatterDataSeries(data, sheet, effectiveEndRow);
        if (data.getSeriesCount() > 0) {
            chart.plot(data);
            configureLegend(chart);
        }
    }

    private void addDataSeries(XDDFChartData data, XSSFSheet sheet, int effectiveEndRow) {
        int xCol = findColumnIndex(sheet, chartConfig.getXAxisField());
        if (xCol < 0) {
            log.warn("X-axis field not found: {}", chartConfig.getXAxisField());
            return;
        }
        XDDFDataSource<?> categories = createCategoryDataSource(sheet, xCol, effectiveEndRow);
        for (String yField : chartConfig.getYAxisFields()) {
            int yCol = findColumnIndex(sheet, yField);
            if (yCol >= 0) {
                XDDFNumericalDataSource<Double> values = XDDFDataSourcesFactory.fromNumericCellRange(
                        sheet, new CellRangeAddress(dataStartRow, effectiveEndRow, yCol, yCol));
                XDDFChartData.Series series = data.addSeries(categories, values);
                series.setTitle(yField, null);
            } else {
                log.warn("Y-axis field not found: {}", yField);
            }
        }
    }

    private void addScatterDataSeries(XDDFScatterChartData data, XSSFSheet sheet, int effectiveEndRow) {
        int xCol = findColumnIndex(sheet, chartConfig.getXAxisField());
        if (xCol < 0) {
            log.warn("X-axis field not found: {}", chartConfig.getXAxisField());
            return;
        }
        XDDFNumericalDataSource<Double> xValues = XDDFDataSourcesFactory.fromNumericCellRange(
                sheet, new CellRangeAddress(dataStartRow, effectiveEndRow, xCol, xCol));
        for (String yField : chartConfig.getYAxisFields()) {
            int yCol = findColumnIndex(sheet, yField);
            if (yCol >= 0) {
                XDDFNumericalDataSource<Double> yValues = XDDFDataSourcesFactory.fromNumericCellRange(
                        sheet, new CellRangeAddress(dataStartRow, effectiveEndRow, yCol, yCol));
                XDDFScatterChartData.Series series = (XDDFScatterChartData.Series) data.addSeries(xValues, yValues);
                series.setTitle(yField, null);
            } else {
                log.warn("Y-axis field not found: {}", yField);
            }
        }
    }

    private void configureLegend(XSSFChart chart) {
        if (!chartConfig.isShowLegend()) {
            return;
        }
        XDDFChartLegend legend = chart.getOrAddLegend();
        switch (chartConfig.getLegendPosition()) {
            case TOP:
                legend.setPosition(LegendPosition.TOP);
                break;
            case BOTTOM:
                legend.setPosition(LegendPosition.BOTTOM);
                break;
            case LEFT:
                legend.setPosition(LegendPosition.LEFT);
                break;
            case RIGHT:
                legend.setPosition(LegendPosition.RIGHT);
                break;
            case TOP_RIGHT:
                legend.setPosition(LegendPosition.TOP_RIGHT);
                break;
        }
    }

    private XDDFDataSource<?> createCategoryDataSource(XSSFSheet sheet, int columnIndex, int effectiveEndRow) {
        CellRangeAddress range = new CellRangeAddress(dataStartRow, effectiveEndRow, columnIndex, columnIndex);
        Row firstDataRow = sheet.getRow(dataStartRow);
        if (firstDataRow != null) {
            Cell firstCell = firstDataRow.getCell(columnIndex);
            if (firstCell != null) {
                CellType cellType = firstCell.getCellType();
                if (cellType == CellType.FORMULA) {
                    cellType = firstCell.getCachedFormulaResultType();
                }
                if (cellType == CellType.NUMERIC) {
                    return XDDFDataSourcesFactory.fromNumericCellRange(sheet, range);
                }
            }
        }
        return XDDFDataSourcesFactory.fromStringCellRange(sheet, range);
    }

    private int findColumnIndex(XSSFSheet sheet, String fieldOrHeader) {
        if (fieldOrHeader == null || fieldOrHeader.isEmpty()) {
            return -1;
        }
        // 1. 按表头文本匹配（兼容非字符串表头单元格）
        Row headerRow = sheet.getRow(Math.max(0, dataStartRow - 1));
        if (headerRow != null) {
            DataFormatter formatter = new DataFormatter();
            int caseInsensitiveMatch = -1;
            for (int i = 0; i < headerRow.getLastCellNum(); i++) {
                Cell cell = headerRow.getCell(i);
                if (cell == null) {
                    continue;
                }
                String text = formatter.formatCellValue(cell);
                if (fieldOrHeader.equals(text)) {
                    return i;
                }
                if (caseInsensitiveMatch < 0 && fieldOrHeader.equalsIgnoreCase(text)) {
                    caseInsensitiveMatch = i;
                }
            }
            if (caseInsensitiveMatch >= 0) {
                return caseInsensitiveMatch;
            }
        }
        // 2. 按实体字段名匹配（优先使用运行期裁剪后的列映射）
        Map<Field, Integer> colMap = resolvedFieldColumns != null
                ? resolvedFieldColumns
                : (dataClass != null ? ExcelColumnIndexResolver.resolveFieldColumnIndexes(dataClass) : null);
        if (colMap != null) {
            for (Map.Entry<Field, Integer> entry : colMap.entrySet()) {
                if (fieldOrHeader.equals(entry.getKey().getName())) {
                    return entry.getValue();
                }
            }
        }
        return -1;
    }
}
