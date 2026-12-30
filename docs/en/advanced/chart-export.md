---
title: Chart Export
outline: [2, 3]
---

# Chart Export

Automatically generate native XSSF charts in worksheets while exporting Excel data tables, supporting single charts, multi-chart dashboards, and programmatic `ChartConfig` configuration.

## Supported Chart Types (`ExcelChart.ChartType`)

| Enum Value | Chart Type | Typical Use Cases |
| :--- | :--- | :--- |
| `LINE` | Line Chart | Sales trends, temperature changes, time-series trends |
| `COLUMN` | Column Chart (Vertical) | Sales comparisons, cost analysis, performance rankings |
| `BAR` | Bar Chart (Horizontal) | Department comparisons, product sales rankings |
| `PIE` | Pie Chart | Market share, sales proportion, budget allocation |
| `AREA` | Area Chart | Cumulative sales, inventory changes, user growth |
| `SCATTER` | Scatter Chart | Data distribution, correlation analysis, anomaly detection |

## Usage

### 1. Annotation Mode (Single Chart)

Configure the `chart` attribute on the `@ExportExcel` annotation of a Controller method:

```java
@GetMapping("/api/chart/column")
@ExportExcel(
    name = "Column-Chart-Sales-Comparison",
    sheets = @Sheet(sheetName = "Sales Comparison"),
    chart = @ExcelChart(
        title = "Monthly Sales vs Cost",
        enabled = true,
        type = ExcelChart.ChartType.COLUMN,
        xAxisField = "Month",              // Entity field name or header name for the X-axis
        yAxisFields = {"Sales", "Cost"},   // Data columns for the Y-axis (supports multiple series)
        startRow = 0,
        startColumn = 8,
        endRow = 20,
        endColumn = 18,
        xAxisTitle = "Month",
        yAxisTitle = "Amount (USD)",
        showLegend = true,
        legendPosition = ExcelChart.LegendPosition.TOP
    )
)
public List<ChartDataDTO> exportColumnChart(@RequestParam(defaultValue = "12") int months) {
    return testDataService.generateChartData(Math.min(months, 12));
}
```

### 2. Annotation Mode (Multi-Chart Dashboard)

Use `@ExportExcel(charts = { ... })` to generate multiple charts within the same sheet, building comprehensive analytical dashboards or layered analysis reports (see `ChartExportController#exportMultipleCharts` and `exportLayeredAnalysis`):

```java
@GetMapping("/api/chart/multiple-charts")
@ExportExcel(
    name = "Multi-Chart-Comprehensive-Analysis",
    sheets = @Sheet(sheetName = "Comprehensive Analysis"),
    charts = {
        @ExcelChart(
            title = "Sales Trend (Line)",
            enabled = true,
            type = ExcelChart.ChartType.LINE,
            xAxisField = "Month",
            yAxisFields = {"Sales", "Cost", "Profit"},
            startRow = 0,
            startColumn = 8,
            endRow = 15,
            endColumn = 17,
            xAxisTitle = "Month",
            yAxisTitle = "Amount (USD)",
            showLegend = true,
            legendPosition = ExcelChart.LegendPosition.BOTTOM
        ),
        @ExcelChart(
            title = "Sales vs Cost (Column)",
            enabled = true,
            type = ExcelChart.ChartType.COLUMN,
            xAxisField = "Month",
            yAxisFields = {"Sales", "Cost"},
            startRow = 17,
            startColumn = 8,
            endRow = 32,
            endColumn = 17,
            xAxisTitle = "Month",
            yAxisTitle = "Amount (USD)",
            showLegend = true,
            legendPosition = ExcelChart.LegendPosition.TOP
        ),
        @ExcelChart(
            title = "Sales Distribution (Pie)",
            enabled = true,
            type = ExcelChart.ChartType.PIE,
            xAxisField = "Month",
            yAxisFields = {"Sales"},
            startRow = 0,
            startColumn = 19,
            endRow = 15,
            endColumn = 27,
            showLegend = true,
            legendPosition = ExcelChart.LegendPosition.RIGHT
        )
    }
)
public List<ChartDataDTO> exportMultipleCharts(@RequestParam(defaultValue = "12") int months) {
    return testDataService.generateChartData(Math.min(months, 12));
}
```

### 3. Programmatic Mode (`ChartConfig`)

When exporting with `FastExcelPlus.export(...)`, you can build a `ChartConfig` fluently and call `.chart(...)` one or more times to attach charts (see `ProgrammaticExportController#watermarkAndChartExport`):

```java
ChartConfig chart = new ChartConfig()
    .setTitle("Annual Sales and Profit Trend")
    .setType(ExcelChart.ChartType.LINE)
    .setXAxisField("month")
    .setYAxisFields(new String[]{"sales", "profit"})
    .setStartRow(1)
    .setStartColumn(7)
    .setEndRow(16)
    .setEndColumn(16)
    .setXAxisTitle("Month")
    .setYAxisTitle("Amount")
    .setShowLegend(true)
    .setLegendPosition(ExcelChart.LegendPosition.BOTTOM);

FastExcelWeb.writeTo(
    FastExcelPlus.export(chartData)
        .fileName("Programmatic Chart Report")
        .sheetName("Sales Trend")
        .dataClass(ChartDataDTO.class)
        .chart(chart),
    response
);
```

## `@ExcelChart` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `title` | Chart title | `String` | `""` |
| `enabled` | Whether the chart is enabled (`false` in the default `@ExportExcel` attribute) | `boolean` | `true` |
| `type` | Chart type: `LINE`, `BAR`, `COLUMN`, `PIE`, `AREA`, `SCATTER` | `ExcelChart.ChartType` | `ChartType.LINE` |
| `xAxisField` | Field name or header name corresponding to the X-axis (category axis) | `String` | `""` |
| `yAxisFields` | Array of field names or header names for the Y-axis (value axis), supporting multiple series | `String[]` | `{}` |
| `startRow` | Chart anchor starting row index (0-based) | `int` | `0` |
| `startColumn` | Chart anchor starting column index (0-based) | `int` | `0` |
| `endRow` | Chart anchor ending row index | `int` | `15` |
| `endColumn` | Chart anchor ending column index | `int` | `10` |
| `xAxisTitle` | X-axis title | `String` | `""` |
| `yAxisTitle` | Y-axis title | `String` | `""` |
| `showLegend` | Whether to display the legend | `boolean` | `true` |
| `legendPosition` | Legend position: `TOP`, `BOTTOM`, `LEFT`, `RIGHT`, `TOP_RIGHT` | `ExcelChart.LegendPosition` | `LegendPosition.BOTTOM` |

::: tip Notes
- Entity classes must annotate the corresponding columns with the standard `@ExcelProperty` annotation.
- Chart export requires the `.xlsx` format and in-memory mode (`inMemory = true`) to generate `XSSFSheet`; the framework handles this automatically when chart configuration is detected.
- Plan `startRow` / `startColumn` / `endRow` / `endColumn` carefully for multiple charts so chart areas do not overlap with data columns or adjacent charts.
:::
