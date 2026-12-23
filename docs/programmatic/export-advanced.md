---
title: 水印、图表、进度与自定义扩展
outline: [2, 3]
---

# 🎨 水印、图表、进度与自定义扩展

编程式导出完整支持所有企业级视觉增强与扩展点，且可以直接传入**带构造参数的处理器 / 转换器实例**，突破注解只能传无参 `Class` 的限制。

## 1. 水印与多图表配置

`WatermarkConfig` 与 `ChartConfig` 均支持链式 Setter；只要配置了水印、图表，或实体类包含 `@ExcelComment`，引擎会自动强制开启 `inMemory(true)` 以确保 `XSSFSheet` 完整支持：

```java
WatermarkConfig watermark = new WatermarkConfig()
    .setText("内部机密 - " + currentUser)
    .setOpacity(0.25)
    .setRotation(-45)
    .setColor("#B0BEC5");

ChartConfig trendChart = new ChartConfig()
    .setTitle("月度营收趋势")
    .setType(ExcelChart.ChartType.LINE)
    .setXAxisField("month")
    .setYAxisFields(new String[]{"revenue", "profit"})
    .setStartRow(1).setStartColumn(5)
    .setEndRow(16).setEndColumn(13);

FastExcelPlus.export(salesList)
    .sheetName("销售统计")
    .watermark(watermark)
    .chart(trendChart) // 可多次调用添加多个图表
    .writeToFile("/tmp/sales_chart.xlsx");
```

## 2. 导出进度回调

通过 `.progressListener(listener, interval)` 注册回调，支持普通导出以及 `@DynamicHeaders`、`@FlattenList`、`@FlattenProperty` 等特殊展开写入路径：

```java
FastExcelPlus.export(bigList)
    .sheetName("全量明细")
    .progressListener(new ExportProgressListener() {
        @Override
        public void onStart(int totalRows, String sheetName) {
            log.info("[{}] 开始导出，共 {} 行", sheetName, totalRows);
        }

        @Override
        public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
            sseEmitter.send(Map.of("percent", percentage, "current", currentRow));
        }

        @Override
        public void onComplete(int totalRows, String sheetName) {
            log.info("[{}] 导出完成", sheetName);
        }

        @Override
        public void onError(Exception e, String sheetName) {
            log.error("[{}] 导出失败", sheetName, e);
        }
    }, 200) // 每 200 行通知一次
    .writeTo(outputStream);
```

## 3. 注册自定义 `WriteHandler` 与 `Converter` 实例

与注解不同，编程式 API 允许直接传入运行时构造的实例（方便注入动态上下文参数，如租户主题色、动态字典表）：

```java
FastExcelPlus.export(dataList)
    .sheetName("自定义样式")
    // 支持传实例或传 Class
    .writeHandler(new TenantBrandHeaderStyleHandler(tenantThemeColor))
    .converter(new DynamicDictConverter(dictService.loadMap(tenantId)))
    // 自定义表头生成器
    .headGenerator(DynamicI18nHeadGenerator.class)
    .writeTo(outputStream);
```

## 4. 自动识别的实体增强注解

无需任何额外配置，编程式导出会自动扫描实体类（含父类继承字段）上的增强注解：

- `@ExcelMerge`（同值级联合并）
- `@ExcelValidation`（下拉选项与数据验证）
- `@ConditionalStyle` / `@ConditionalFormat` / `@ConditionalFormats`（条件样式与原生条件格式）
- `@ExcelComment`（单元格批注）
- `@ExcelImage`（多来源图片导出）
- `@ExcelLine`（行号自动填充）
- `@ExcelSheetStyle`（冻结窗格、筛选、列宽、缩放）
- `@DynamicHeaders`、`@FlattenList`、`@FlattenProperty`、`@RelatedSheet`

## 5. 自定义引擎实例（非 Spring 或多租户隔离）

```java
ExcelExportEngine customEngine = new ExcelExportEngine(
    configProperties,
    List.of(new CustomMoneyConverter()),
    new CustomWriterBuilderEnhancer()
);

FastExcelPlus.export(dataList)
    .engine(customEngine)
    .sheetName("独立引擎")
    .writeTo(outputStream);
```
