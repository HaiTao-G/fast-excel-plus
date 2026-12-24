---
title: 图表导出
outline: [2, 3]
---

# 图表导出

在导出 Excel 数据表的同时，自动在工作表中生成原生 XSSF 图表，支持单图表、多图表仪表板以及编程式 `ChartConfig` 配置。

## 支持的图表类型（`ExcelChart.ChartType`）

| 枚举值 | 图表类型 | 典型适用场景 |
| :--- | :--- | :--- |
| `LINE` | 折线图 | 销售趋势、温度变化、时间序列走势 |
| `COLUMN` | 柱状图（纵向） | 销售对比、成本分析、业绩排名 |
| `BAR` | 条形图（横向） | 部门对比、产品销量排行 |
| `PIE` | 饼图 | 市场份额、销售占比、预算分配 |
| `AREA` | 面积图 | 累计销售额、库存变化、用户增长 |
| `SCATTER` | 散点图 | 数据分布、相关性分析、异常检测 |

## 使用方式

### 1. 注解模式（单图表）

在 Controller 方法上的 `@ExportExcel` 注解中配置 `chart` 属性：

```java
@GetMapping("/api/chart/column")
@ExportExcel(
    name = "柱状图-销售对比",
    sheets = @Sheet(sheetName = "Sales Comparison"),
    chart = @ExcelChart(
        title = "Monthly Sales vs Cost",
        enabled = true,
        type = ExcelChart.ChartType.COLUMN,
        xAxisField = "Month",              // X 轴对应的实体类属性名或表头名
        yAxisFields = {"Sales", "Cost"},   // Y 轴对应的数据列（支持多系列）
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

### 2. 注解模式（多图表仪表板）

通过 `@ExportExcel(charts = { ... })` 可以在同一个 Sheet 中生成多个图表，组合出综合分析仪表板或分层分析报表（参考 `ChartExportController#exportMultipleCharts` 与 `exportLayeredAnalysis`）：

```java
@GetMapping("/api/chart/multiple-charts")
@ExportExcel(
    name = "多图表组合-综合分析",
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

### 3. 编程式模式（`ChartConfig`）

使用 `FastExcelPlus.export(...)` 导出时，可以通过链式构造 `ChartConfig` 并多次调用 `.chart(...)` 添加一个或多个图表（参考 `ProgrammaticExportController#watermarkAndChartExport`）：

```java
ChartConfig chart = new ChartConfig()
    .setTitle("年度销售与利润趋势")
    .setType(ExcelChart.ChartType.LINE)
    .setXAxisField("month")
    .setYAxisFields(new String[]{"sales", "profit"})
    .setStartRow(1)
    .setStartColumn(7)
    .setEndRow(16)
    .setEndColumn(16)
    .setXAxisTitle("月份")
    .setYAxisTitle("金额")
    .setShowLegend(true)
    .setLegendPosition(ExcelChart.LegendPosition.BOTTOM);

FastExcelWeb.writeTo(
    FastExcelPlus.export(chartData)
        .fileName("编程式图表报表")
        .sheetName("销售趋势")
        .dataClass(ChartDataDTO.class)
        .chart(chart),
    response
);
```

## `@ExcelChart` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `title` | 图表标题 | `String` | `""` |
| `enabled` | 是否启用图表（在 `@ExportExcel` 默认注解中为 `false`） | `boolean` | `true` |
| `type` | 图表类型：`LINE`、`BAR`、`COLUMN`、`PIE`、`AREA`、`SCATTER` | `ExcelChart.ChartType` | `ChartType.LINE` |
| `xAxisField` | X 轴（分类轴）对应的字段名或表头名 | `String` | `""` |
| `yAxisFields` | Y 轴（数值轴）对应的字段名或表头名数组，支持多系列 | `String[]` | `{}` |
| `startRow` | 图表锚点起始行索引（从 0 开始） | `int` | `0` |
| `startColumn` | 图表锚点起始列索引（从 0 开始） | `int` | `0` |
| `endRow` | 图表锚点结束行索引 | `int` | `15` |
| `endColumn` | 图表锚点结束列索引 | `int` | `10` |
| `xAxisTitle` | X 轴标题 | `String` | `""` |
| `yAxisTitle` | Y 轴标题 | `String` | `""` |
| `showLegend` | 是否显示图例 | `boolean` | `true` |
| `legendPosition` | 图例位置：`TOP`、`BOTTOM`、`LEFT`、`RIGHT`、`TOP_RIGHT` | `ExcelChart.LegendPosition` | `LegendPosition.BOTTOM` |

::: tip 说明
- 实体类需使用标准的 `@ExcelProperty` 标注对应列。
- 导出图表要求使用 `.xlsx` 格式并在内存模式（`inMemory = true`）下生成 `XSSFSheet`，框架在检测到图表配置时会自动处理。
- 合理规划多个图表的 `startRow` / `startColumn` / `endRow` / `endColumn`，避免图表区域与数据列或相邻图表重叠。
:::
