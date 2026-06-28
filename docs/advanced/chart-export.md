# 图表导出

在 Excel 中自动生成图表。

## 支持的图表类型

- 折线图（LINE）
- 柱状图（BAR）
- 饼图（PIE）
- 面积图（AREA）
- 散点图（SCATTER）

## 使用方式

支持通过**注解模式**（在 `@ExportExcel` 中配置）和**编程式模式**（使用 `ChartConfig`）导出图表。

### 1. 注解模式

在 Controller 方法上的 `@ExportExcel` 注解中配置 `chart` 属性：

```java
@GetMapping("/export-chart")
@ExportExcel(
    name = "销售统计表",
    sheets = @Sheet(sheetName = "数据"),
    chart = @ExcelChart(
        type = ExcelChart.ChartType.COLUMN,
        title = "销售统计",
        xAxisField = "month",              // ⭐ X轴对应的实体类属性名（如月份）
        yAxisFields = {"sales", "profit"}   // ⭐ Y轴对应的数据列属性名（支持多个）
    )
)
public List<SalesDTO> exportSales() {
    return salesService.findAll();
}
```

### 2. 编程式模式

使用 `FastExcelPlus` 导出时，通过 `chart()` 方法进行配置：

```java
ChartConfig chartConfig = new ChartConfig();
chartConfig.setType(ExcelChart.ChartType.COLUMN);
chartConfig.setTitle("销售统计");
chartConfig.setXAxisField("month");
chartConfig.setYAxisFields(new String[]{"sales", "profit"});

FastExcelPlus.export(salesData)
    .dataClass(SalesDTO.class)
    .sheetName("数据")
    .chart(chartConfig)  // ⭐ 注册图表配置
    .writeTo(response.getOutputStream());
```

::: tip 说明
- 图表导出要求必须在实体类中使用标准的 `@ExcelProperty` 标注对应的字段。
- 导出的 Excel 默认会使用内存模式（`inMemory = true`）以支持 POI XSSF 图表绘制。
:::

