# 图表导出

在 Excel 中自动生成图表。

## 支持的图表类型

- 折线图（LINE）
- 柱状图（BAR）
- 饼图（PIE）
- 面积图（AREA）
- 散点图（SCATTER）

## 基本使用

```java
@ExcelChart(
    type = ExcelChart.ChartType.BAR,
    title = "销售统计",
    categoryField = "月份",
    valueFields = {"销售额", "利润"}
)
private Map<String, Object> chartData;
```

::: tip 说明
使用 `@ExcelChart` 注解标记图表数据源，配置图表类型、标题和数据字段。
:::

