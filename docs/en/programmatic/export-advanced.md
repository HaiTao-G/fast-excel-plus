---
title: Watermarks, Charts, Progress & Custom Extensions
outline: [2, 3]
---

# 🎨 Watermarks, Charts, Progress & Custom Extensions

Programmatic export fully supports all enterprise visual enhancements and extension points, and allows passing **handler / converter instances with constructor arguments**—overcoming the annotation limitation of only accepting no-arg `Class` references.

## 1. Comprehensive Example: Watermarks, Multiple Charts & Export Progress

Both `WatermarkConfig` and `ChartConfig` support chained setters (`@Accessors(chain = true)`). Whenever a watermark (`enabled = true` and non-empty `text`), a chart (`enabled = true` and non-empty `title`), or an entity with `@ExcelComment` is detected, `ExcelExportEngine` automatically forces `inMemory(true)` to ensure full `XSSFSheet` support.

Reference example: `ProgrammaticExportController#watermarkAndChartExport`:

```java
List<ChartDataDTO> chartData = testDataService.generateChartData(12);

WatermarkConfig watermark = new WatermarkConfig()
    .setText("fast-excel-plus Internal Confidential")
    .setFontSize(36)
    .setColor("#CCCCCC")
    .setRotation(-30)
    .setOpacity(0.35);

ChartConfig chart = new ChartConfig()
    .setTitle("Annual Sales & Profit Trend")
    .setType(ExcelChart.ChartType.LINE)
    .setXAxisField("month")
    .setYAxisFields(new String[]{"sales", "profit"})
    .setStartRow(1)
    .setStartColumn(7)
    .setEndRow(16)
    .setEndColumn(16)
    .setXAxisTitle("Month")
    .setYAxisTitle("Amount");

ExportProgressListener consoleProgress = new ExportProgressListener() {
    @Override
    public void onStart(int totalRows, String sheetName) {
        log.info("[ProgrammaticExport] Starting export Sheet={}, totalRows={}", sheetName, totalRows);
    }

    @Override
    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
        log.info("[ProgrammaticExport] Progress {}/{} ({}%) - {}", currentRow, totalRows,
                String.format("%.1f", percentage), sheetName);
    }

    @Override
    public void onComplete(int totalRows, String sheetName) {
        log.info("[ProgrammaticExport] Export completed Sheet={}, totalRows={}", sheetName, totalRows);
    }

    @Override
    public void onError(Exception exception, String sheetName) {
        log.error("[ProgrammaticExport] Export failed Sheet={}", sheetName, exception);
    }
};

FastExcelWeb.writeTo(
    FastExcelPlus.export(chartData)
        .fileName("Programmatic-Watermark-Chart-Report")
        .sheetName("Sales Trend")
        .dataClass(ChartDataDTO.class)
        .watermark(watermark)
        .chart(chart)                          // Can be called multiple times to add multiple charts
        .progressListener(consoleProgress, 3), // Trigger progress callback every 3 rows
    response
);
```

::: tip Progress Callback Coverage
`.progressListener(listener, interval)` works for both standard exports and special expansion write paths including `@DynamicHeaders`, `@FlattenList`, and `@FlattenProperty`.
:::

## 2. Registering Custom `WriteHandler`, `Converter`, and `HeadGenerator`

Unlike annotations, the programmatic API lets you pass instances constructed at runtime (ideal for injecting dynamic context such as tenant theme colors or dynamic dictionary maps), as well as `Class` references instantiated by the framework:

```java
FastExcelPlus.export(dataList)
    .sheetName("Custom Styles")
    // Supports passing either instances or Class references
    .writeHandler(new TenantBrandHeaderStyleHandler(tenantThemeColor))
    .converter(new DynamicDictConverter(dictService.loadMap(tenantId)))
    // Custom global or current-sheet header generator
    .headGenerator(DynamicI18nHeadGenerator.class)
    .writeTo(outputStream);
```

## 3. Automatically Recognized Entity Enhancement Annotations

Without any extra configuration, `ExcelExportEngine` automatically scans entity classes (including inherited superclass fields) for enhancement annotations:

- `@ExcelMerge` (works with `.autoMerge(true)` or `.sheetAutoMerge(true)` for cascading same-value cell merging)
- `@ExcelValidation` (dropdown lists and data validation, supporting `{key}` i18n, `ValidationOptionsProvider`, `.validationOptions(...)`, mapping reuse, hidden-sheet fallback for lists exceeding 255 characters, and `.validationStartRow(...)` / `.validationEndRow(...)`)
- `@ConditionalStyle` / `@ConditionalFormat` / `@ConditionalFormats` (conditional styling and native Excel conditional formatting)
- `@ExcelComment` (cell comments)
- `@ExcelImage` (multi-source image export, supporting v2.2 anchor modes)
- `@ExcelLine` (automatic row number population)
- `@ExcelSheetStyle` (freeze panes, filters, column widths, zoom; supports superclass lookup)
- `@DynamicHeaders`, `@FlattenList`, `@FlattenProperty`, `@RelatedSheet` (automatically routed to special write paths)

## 4. Custom Engine Instances (Non-Spring or Multi-Tenant Isolation)

```java
ExcelExportEngine customEngine = new ExcelExportEngine(
    configProperties,
    List.of(new CustomMoneyConverter()),
    new CustomWriterBuilderEnhancer()
);

FastExcelPlus.export(dataList)
    .engine(customEngine)
    .sheetName("Isolated Engine")
    .writeTo(outputStream);
```

---

## 5. API Reference

### `WatermarkConfig` Configuration Options

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `text` | Watermark text (active when non-empty and `enabled=true`) | `String` | `null` |
| `enabled` | Whether the watermark is enabled | `boolean` | `true` |
| `fontName` | Watermark font family | `String` | `"Arial"` |
| `fontSize` | Watermark font size | `int` | `48` |
| `color` | Watermark color (hex RGB) | `String` | `"#D3D3D3"` |
| `rotation` | Watermark rotation angle (degrees) | `int` | `-45` |
| `opacity` | Watermark opacity (`0.0` ~ `1.0`) | `double` | `0.3` |
| `horizontalSpacing` | Horizontal tiling spacing (pixels) | `int` | `200` |
| `verticalSpacing` | Vertical tiling spacing (pixels) | `int` | `150` |
| `startRow` | Starting row index for the watermark | `int` | `0` |
| `startColumn` | Starting column index for the watermark | `int` | `0` |
| `fromAnnotation(ExcelWatermark annotation)` | Static factory: builds `WatermarkConfig` from `@ExcelWatermark` | `(ExcelWatermark) -> WatermarkConfig` | — |

### `ChartConfig` Configuration Options

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `title` | Chart title (active when non-empty and `enabled=true`) | `String` | `""` |
| `enabled` | Whether the chart is enabled | `boolean` | `true` |
| `type` | Chart type (`LINE` / `BAR` / `PIE` / `AREA` / `SCATTER`, etc.) | `ExcelChart.ChartType` | `ChartType.LINE` |
| `xAxisField` | Entity field name for the X-axis (category axis) | `String` | `""` |
| `yAxisFields` | Entity field names for Y-axis value series | `String[]` | `{}` |
| `startRow` | Top-left anchor row index | `int` | `0` |
| `startColumn` | Top-left anchor column index | `int` | `0` |
| `endRow` | Bottom-right anchor row index | `int` | `15` |
| `endColumn` | Bottom-right anchor column index | `int` | `10` |
| `xAxisTitle` | X-axis title | `String` | `""` |
| `yAxisTitle` | Y-axis title | `String` | `""` |
| `showLegend` | Whether to display the legend | `boolean` | `true` |
| `legendPosition` | Legend position (`TOP` / `BOTTOM` / `LEFT` / `RIGHT`, etc.) | `ExcelChart.LegendPosition` | `LegendPosition.BOTTOM` |
| `fromAnnotation(ExcelChart annotation)` | Static factory: builds `ChartConfig` from `@ExcelChart` | `(ExcelChart) -> ChartConfig` | — |

### Advanced Builder Methods (`FastExcelPlusBuilder`)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `watermark(WatermarkConfig watermark)` | Configures a workbook watermark (automatically forces `inMemory(true)`) | `(WatermarkConfig) -> FastExcelPlusBuilder` | `null` |
| `chart(ChartConfig chart)` | Appends a chart configuration; callable multiple times (automatically forces `inMemory(true)`) | `(ChartConfig) -> FastExcelPlusBuilder` | Empty list |
| `progressListener(ExportProgressListener listener)` | Registers an export progress listener with the default interval | `(ExportProgressListener) -> FastExcelPlusBuilder` | `null` (interval `100` rows) |
| `progressListener(ExportProgressListener listener, int interval)` | Registers an export progress listener triggered every `interval` rows | `(ExportProgressListener, int) -> FastExcelPlusBuilder` | Interval `100` rows |
| `writeHandler(WriteHandler... handlers)` | Registers custom `WriteHandler` instances (may have constructor arguments) | `(WriteHandler...) -> FastExcelPlusBuilder` | Empty list |
| `writeHandler(Class<? extends WriteHandler>... handlers)` | Registers custom `WriteHandler` classes (instantiated via no-arg constructor) | `(Class<? extends WriteHandler>...) -> FastExcelPlusBuilder` | Empty list |
| `converter(Converter<?>... converters)` | Registers custom `Converter` instances (may have constructor arguments) | `(Converter<?>...) -> FastExcelPlusBuilder` | Empty list |
| `converter(Class<? extends Converter>... converters)` | Registers custom `Converter` classes (instantiated via no-arg constructor) | `(Class<? extends Converter>...) -> FastExcelPlusBuilder` | Empty list |
| `headGenerator(Class<? extends HeadGenerator> headGeneratorClass)` | Sets the global custom header generator (prefers Spring bean lookup when available) | `(Class<? extends HeadGenerator>) -> FastExcelPlusBuilder` | `null` |
| `sheetHeadGenerator(Class<? extends HeadGenerator> headGeneratorClass)` | Sets the current sheet's custom header generator (takes precedence over global) | `(Class<? extends HeadGenerator>) -> FastExcelPlusBuilder` | `null` |
| `validationOptions(String key, Collection<String> options)` | Supplies dynamic dropdown options for `@ExcelValidation(type = LIST)` (also supports `String...` and batch `Map` overloads) | `(String, Collection<String>) -> FastExcelPlusBuilder` | Empty Map |
| `locale(Locale locale)` | Explicitly sets the export locale (for async tasks or non-Spring i18n and dynamic options) | `(Locale) -> FastExcelPlusBuilder` | `null` |
| `i18nResolver(UnaryOperator<String> i18nResolver)` | Custom `{key}` placeholder resolver (for non-Spring environments or overriding `MessageSource`) | `(UnaryOperator<String>) -> FastExcelPlusBuilder` | `null` |
| `engine(ExcelExportEngine engine)` | Explicitly overrides the `ExcelExportEngine` instance for this export | `(ExcelExportEngine) -> FastExcelPlusBuilder` | `FastExcelPlus.getDefaultExportEngine()` |
