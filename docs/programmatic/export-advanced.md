---
title: 水印、图表、进度与自定义扩展
outline: [2, 3]
---

# 🎨 水印、图表、进度与自定义扩展

编程式导出完整支持所有企业级视觉增强与扩展点，且可以直接传入**带构造参数的处理器 / 转换器实例**，突破注解只能传无参 `Class` 的限制。

## 1. 水印、多图表与导出进度综合示例

`WatermarkConfig` 与 `ChartConfig` 均支持链式 Setter（`@Accessors(chain = true)`）。只要配置了水印（`enabled = true` 且 `text` 非空）、图表（`enabled = true` 且 `title` 非空），或实体类包含 `@ExcelComment`，`ExcelExportEngine` 会自动强制开启 `inMemory(true)` 以确保 `XSSFSheet` 完整支持。

参考示例工程 `ProgrammaticExportController#watermarkAndChartExport`：

```java
List<ChartDataDTO> chartData = testDataService.generateChartData(12);

WatermarkConfig watermark = new WatermarkConfig()
    .setText("fast-excel-plus 内部机密")
    .setFontSize(36)
    .setColor("#CCCCCC")
    .setRotation(-30)
    .setOpacity(0.35);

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
    .setYAxisTitle("金额");

ExportProgressListener consoleProgress = new ExportProgressListener() {
    @Override
    public void onStart(int totalRows, String sheetName) {
        log.info("[ProgrammaticExport] 开始导出 Sheet={}, 总行数={}", sheetName, totalRows);
    }

    @Override
    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
        log.info("[ProgrammaticExport] 进度 {}/{} ({}%) - {}", currentRow, totalRows,
                String.format("%.1f", percentage), sheetName);
    }

    @Override
    public void onComplete(int totalRows, String sheetName) {
        log.info("[ProgrammaticExport] 完成导出 Sheet={}, 总行数={}", sheetName, totalRows);
    }

    @Override
    public void onError(Exception exception, String sheetName) {
        log.error("[ProgrammaticExport] 导出失败 Sheet={}", sheetName, exception);
    }
};

FastExcelWeb.writeTo(
    FastExcelPlus.export(chartData)
        .fileName("编程式水印与图表报表")
        .sheetName("销售趋势")
        .dataClass(ChartDataDTO.class)
        .watermark(watermark)
        .chart(chart)                       // 可多次调用添加多个图表
        .progressListener(consoleProgress, 3), // 每 3 行触发一次进度回调
    response
);
```

::: tip 进度回调覆盖范围
`.progressListener(listener, interval)` 同时支持普通导出以及 `@DynamicHeaders`、`@FlattenList`、`@FlattenProperty` 等特殊展开写入路径。
:::

## 2. 注册自定义 `WriteHandler`、`Converter` 与 `HeadGenerator`

与注解不同，编程式 API 允许直接传入运行时构造的实例（方便注入动态上下文参数，如租户主题色、动态字典表），也支持传入 `Class` 交由框架实例化：

```java
FastExcelPlus.export(dataList)
    .sheetName("自定义样式")
    // 支持传实例或传 Class
    .writeHandler(new TenantBrandHeaderStyleHandler(tenantThemeColor))
    .converter(new DynamicDictConverter(dictService.loadMap(tenantId)))
    // 自定义全局或当前 Sheet 表头生成器
    .headGenerator(DynamicI18nHeadGenerator.class)
    .writeTo(outputStream);
```

## 3. 自动识别的实体增强注解

无需任何额外配置，`ExcelExportEngine` 会自动扫描实体类（含父类继承字段）上的增强注解：

- `@ExcelMerge`（配合 `.autoMerge(true)` 或 `.sheetAutoMerge(true)` 实现同值级联合并）
- `@ExcelValidation`（下拉选项与数据验证，支持 `{key}` 国际化、`ValidationOptionsProvider`、`.validationOptions(...)`、映射复用、超 255 字符隐藏 Sheet 降级及 `.validationStartRow(...)` / `.validationEndRow(...)`）
- `@ConditionalStyle` / `@ConditionalFormat` / `@ConditionalFormats`（条件样式与原生条件格式）
- `@ExcelComment`（单元格批注）
- `@ExcelImage`（多来源图片导出，支持 v2.2 锚点模式）
- `@ExcelLine`（行号自动填充）
- `@ExcelSheetStyle`（冻结窗格、筛选、列宽、缩放，支持类继承查找）
- `@DynamicHeaders`、`@FlattenList`、`@FlattenProperty`、`@RelatedSheet`（自动路由至特殊写入路径）

## 4. 自定义引擎实例（非 Spring 或多租户隔离）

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

---

## 5. API 参考

### `WatermarkConfig` 配置项

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `text` | 水印文字内容（非空且 `enabled=true` 时生效） | `String` | `null` |
| `enabled` | 是否启用水印 | `boolean` | `true` |
| `fontName` | 水印字体名称 | `String` | `"Arial"` |
| `fontSize` | 水印字号 | `int` | `48` |
| `color` | 水印颜色（十六进制 RGB） | `String` | `"#D3D3D3"` |
| `rotation` | 水印旋转角度（度） | `int` | `-45` |
| `opacity` | 水印透明度（`0.0` ~ `1.0`） | `double` | `0.3` |
| `horizontalSpacing` | 水平平铺间距（像素） | `int` | `200` |
| `verticalSpacing` | 垂直平铺间距（像素） | `int` | `150` |
| `startRow` | 水印起始行索引 | `int` | `0` |
| `startColumn` | 水印起始列索引 | `int` | `0` |
| `fromAnnotation(ExcelWatermark annotation)` | 静态工厂：从 `@ExcelWatermark` 注解构建 `WatermarkConfig` | `(ExcelWatermark) -> WatermarkConfig` | — |

### `ChartConfig` 配置项

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `title` | 图表标题（非空且 `enabled=true` 时生效） | `String` | `""` |
| `enabled` | 是否启用该图表 | `boolean` | `true` |
| `type` | 图表类型（`LINE` / `BAR` / `PIE` / `AREA` / `SCATTER` 等） | `ExcelChart.ChartType` | `ChartType.LINE` |
| `xAxisField` | X 轴（分类轴）对应的实体字段名 | `String` | `""` |
| `yAxisFields` | Y 轴（数值系列）对应的实体字段名数组 | `String[]` | `{}` |
| `startRow` | 图表左上角锚点行索引 | `int` | `0` |
| `startColumn` | 图表左上角锚点列索引 | `int` | `0` |
| `endRow` | 图表右下角锚点行索引 | `int` | `15` |
| `endColumn` | 图表右下角锚点列索引 | `int` | `10` |
| `xAxisTitle` | X 轴标题 | `String` | `""` |
| `yAxisTitle` | Y 轴标题 | `String` | `""` |
| `showLegend` | 是否显示图例 | `boolean` | `true` |
| `legendPosition` | 图例显示位置（`TOP` / `BOTTOM` / `LEFT` / `RIGHT` 等） | `ExcelChart.LegendPosition` | `LegendPosition.BOTTOM` |
| `fromAnnotation(ExcelChart annotation)` | 静态工厂：从 `@ExcelChart` 注解构建 `ChartConfig` | `(ExcelChart) -> ChartConfig` | — |

### 高阶扩展 Builder 方法（`FastExcelPlusBuilder`）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `watermark(WatermarkConfig watermark)` | 配置工作簿水印（自动强制 `inMemory(true)`） | `(WatermarkConfig) -> FastExcelPlusBuilder` | `null` |
| `chart(ChartConfig chart)` | 追加图表配置，可多次调用添加多个图表（自动强制 `inMemory(true)`） | `(ChartConfig) -> FastExcelPlusBuilder` | 空列表 |
| `progressListener(ExportProgressListener listener)` | 注册导出进度监听器（使用默认间隔） | `(ExportProgressListener) -> FastExcelPlusBuilder` | `null`（间隔 `100` 行） |
| `progressListener(ExportProgressListener listener, int interval)` | 注册导出进度监听器并指定每 `interval` 行回调一次 | `(ExportProgressListener, int) -> FastExcelPlusBuilder` | 间隔 `100` 行 |
| `writeHandler(WriteHandler... handlers)` | 注册自定义 `WriteHandler` 实例（可带构造参数） | `(WriteHandler...) -> FastExcelPlusBuilder` | 空列表 |
| `writeHandler(Class<? extends WriteHandler>... handlers)` | 注册自定义 `WriteHandler` 类（由引擎无参实例化） | `(Class<? extends WriteHandler>...) -> FastExcelPlusBuilder` | 空列表 |
| `converter(Converter<?>... converters)` | 注册自定义 `Converter` 实例（可带构造参数） | `(Converter<?>...) -> FastExcelPlusBuilder` | 空列表 |
| `converter(Class<? extends Converter>... converters)` | 注册自定义 `Converter` 类（由引擎无参实例化） | `(Class<? extends Converter>...) -> FastExcelPlusBuilder` | 空列表 |
| `headGenerator(Class<? extends HeadGenerator> headGeneratorClass)` | 设置全局自定义表头生成器（Spring 环境下优先从容器获取 Bean） | `(Class<? extends HeadGenerator>) -> FastExcelPlusBuilder` | `null` |
| `sheetHeadGenerator(Class<? extends HeadGenerator> headGeneratorClass)` | 设置当前 Sheet 自定义表头生成器（优先级高于全局） | `(Class<? extends HeadGenerator>) -> FastExcelPlusBuilder` | `null` |
| `validationOptions(String key, Collection<String> options)` | 为 `@ExcelValidation(type = LIST)` 动态传入下拉选项（支持 `String...` 与批量 Map 重载） | `(String, Collection<String>) -> FastExcelPlusBuilder` | 空 Map |
| `locale(Locale locale)` | 显式指定导出语种（用于异步任务或非 Spring 环境的国际化与动态选项） | `(Locale) -> FastExcelPlusBuilder` | `null` |
| `i18nResolver(UnaryOperator<String> i18nResolver)` | 自定义 `{key}` 占位符翻译函数（非 Spring 环境或覆盖 `MessageSource`） | `(UnaryOperator<String>) -> FastExcelPlusBuilder` | `null` |
| `engine(ExcelExportEngine engine)` | 显式覆盖本次导出使用的 `ExcelExportEngine` 实例 | `(ExcelExportEngine) -> FastExcelPlusBuilder` | `FastExcelPlus.getDefaultExportEngine()` |
