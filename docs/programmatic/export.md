---
title: 单 / 多 Sheet 与流式导出
outline: [2, 3]
---

# 📤 单 / 多 Sheet 与流式导出

`FastExcelPlus.export(...)` 是编程式导出的统一链式入口，底层由 `ExcelExportEngine` 驱动，**完全不依赖 Servlet API 与 Spring MVC**，适用于 Service 层、定时任务、MQ 消费者、批处理作业以及非 Spring 应用。

::: tip 流管理策略
编程式导出默认 `autoCloseStream(false)`，写入完成后**不会自动关闭外部传入的 `OutputStream`**（方便向 `ZipOutputStream` 等复用流继续写入）。使用 `writeToFile(path)` 时内部会自动关闭文件流。
:::

## 1. 单 Sheet 导出

### 写入本地文件或任意输出流

```java
List<UserDTO> users = testDataService.generateUsers(20);

// 1. 写入本地文件
FastExcelPlus.export(users)
    .dataClass(UserDTO.class) // 非空列表可自动推断；空列表建议显式指定以输出表头
    .sheetName("用户信息")
    .onlyExcelProperty(true)
    .writeToFile("/tmp/user_report.xlsx");

// 2. 写入任意 OutputStream
try (OutputStream out = new FileOutputStream("/tmp/out.xlsx")) {
    FastExcelPlus.export(users)
        .sheetName("用户信息")
        .dataClass(UserDTO.class)
        .writeTo(out);
}
```

### 导出为 `InputStream`（适合上传 OSS / COS、邮件附件）

参考示例工程 `ProgrammaticExportController#exportAsStream`：

```java
List<UserDTO> users = testDataService.generateUsers(25);
try (InputStream is = FastExcelPlus.export(users)
        .sheetName("流式导出")
        .dataClass(UserDTO.class)
        .asInputStream()) {
    // 直接上传对象存储或作为邮件附件发送
    ossClient.putObject("my-bucket", "reports/users.xlsx", is, metadata);
}
```

## 2. 多 Sheet 导出

通过 `FastExcelPlus.export()` 无参入口连续追加 `.sheet(...)`。追加后紧跟的 `.sheetNo(...)`、`.sheetAutoMerge(...)`、`.sheetIncludes(...)`、`.sheetExcludes(...)` 等方法会自动作用于**当前刚添加的 Sheet**，也支持直接传入 `Consumer<SheetConfig>` 定制器或 `SheetConfig` 对象。

参考示例工程 `ProgrammaticExportController#multiSheetExport`：

```java
FastExcelPlus.export()
    .fileName("编程式多Sheet综合报表")
    // 方式一：紧跟快捷方法配置当前 Sheet
    .sheet("员工信息(自动合并)", EmployeeDTO.class, employees)
        .sheetNo(0)
        .sheetAutoMerge(true)
    // 方式二：通过 Consumer<SheetConfig> 精细配置
    .sheet("订单信息(指定列)", OrderDTO.class, orders,
        s -> s.setSheetNo(1).getIncludes().addAll(
            Arrays.asList("orderNo", "customerName", "amount", "status")))
    // 方式三：直接传入 SheetConfig 对象
    .sheet(new SheetConfig()
        .setSheetNo(2)
        .setSheetName("汇总")
        .setDataClass(SummaryDTO.class)
        .setData(summaryList))
    .writeToFile("/tmp/multi_sheet_report.xlsx");
```

## 3. 字段过滤与工作簿加密

`onlyExcelProperty(true)` 与 `sheetExcludes(...)` 可安全组合使用（引擎自动合并排除字段集合，互不覆盖）。参考示例工程 `ProgrammaticExportController#encryptedExport`：

```java
FastExcelPlus.export(users)
    .fileName("编程式加密报表")
    .sheetName("机密数据")
    .dataClass(UserDTO.class)
    .suffix(ExcelTypeEnum.XLSX)
    .password("123456")              // 工作簿打开密码
    .onlyExcelProperty(true)         // 仅导出标注了 @ExcelProperty 的字段（支持父类继承）
    .sheetExcludes("phone", "email") // 额外排除指定字段
    .writeTo(outputStream);
```

## 4. 模板填充导出

通过 `FastExcelPlus.fill(...)` 快速进入模板填充模式（底层自动设置 `fill(true)`），可用 `.templatePath(...)` 覆盖全局 `excel.template-path`（默认读取 `classpath:excel/`）：

```java
FastExcelPlus.fill(orderItems)
    .template("order-template.xlsx")
    .templatePath("templates/excel") // 覆盖引擎默认的 excel/ 目录
    .writeToFile("/tmp/order_filled.xlsx");
```

## 5. 特殊写入路径自动路由

与注解模式一致，编程式导出在写入每个非空 Sheet 时，会自动检测实体类（含父类继承字段）上的高阶结构注解，并按以下优先级路由至对应专用处理器：

1. **`@DynamicHeaders`**（且 `enabled = true`）：动态展开 `Map` 字段生成动态表头（复用 `DynamicHeaderProcessor`）。
2. **`@FlattenList`**：主子表一对多列表纵向展开并自动合并主表单元格（复用 `ListEntityExpander`）。
3. **`@FlattenProperty`**：嵌套对象属性扁平化展平为多列（复用 `FlattenFieldProcessor`）。
4. **`@RelatedSheet`**（且 `enabled = true`）：主从多 Sheet 关联导出并自动生成跳转超链接（复用 `MultiSheetRelationProcessor`）。

参考示例工程 `ProgrammaticExportController#specialExport`，调用方式与普通导出完全一致，无需额外配置：

```java
// 1. 动态表头导出（实体含 @DynamicHeaders）
FastExcelPlus.export(dynamicList)
    .sheetName("动态表头")
    .dataClass(DynamicHeaderDTO.class)
    .writeTo(outputStream);

// 2. 主子表展开导出（实体含 @FlattenList）
FastExcelPlus.export(flattenListOrders)
    .sheetName("订单明细")
    .dataClass(FlattenListOrderDTO.class)
    .writeTo(outputStream);

// 3. 嵌套属性展平导出（实体含 @FlattenProperty）
FastExcelPlus.export(flattenProps)
    .sheetName("扁平属性")
    .dataClass(FlattenPropertyExampleDTO.class)
    .writeTo(outputStream);

// 4. 关联多 Sheet 导出（实体含 @RelatedSheet）
FastExcelPlus.export(relatedOrders)
    .sheetName("主订单")
    .dataClass(MultiSheetOrderDTO.class)
    .writeTo(outputStream);
```

---

## 6. API 参考

### `FastExcelPlus` 导出入口与 `FastExcelPlusBuilder`

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.export(List<?> data)` | 单 Sheet 导出入口，自动创建首个 Sheet 并绑定数据 | `(List<?>) -> FastExcelPlusBuilder` | — |
| `FastExcelPlus.export()` | 多 Sheet 导出入口，配合 `.sheet(...)` 追加 Sheet | `() -> FastExcelPlusBuilder` | — |
| `FastExcelPlus.fill(List<?> data)` | 模板填充导出入口（自动开启 `fill(true)`） | `(List<?>) -> FastExcelPlusBuilder` | — |
| `fileName(String fileName)` | 设置导出文件名（不含后缀，供 `FastExcelWeb` 使用） | `(String) -> FastExcelPlusBuilder` | `null` |
| `suffix(ExcelTypeEnum suffix)` | 设置文件类型（`XLSX` / `XLS`） | `(ExcelTypeEnum) -> FastExcelPlusBuilder` | `ExcelTypeEnum.XLSX` |
| `password(String password)` | 设置工作簿加密打开密码 | `(String) -> FastExcelPlusBuilder` | `null` |
| `inMemory(boolean inMemory)` | 是否启用内存模式（水印/图表/批注会自动强制开启） | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `autoCloseStream(boolean autoCloseStream)` | 写入完成后是否自动关闭目标 `OutputStream` | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `template(String template)` | 指定 classpath 下的模板文件名 | `(String) -> FastExcelPlusBuilder` | `null` |
| `templatePath(String templatePath)` | 覆盖全局模板根目录（如 `"templates/excel"`） | `(String) -> FastExcelPlusBuilder` | 引擎默认 `"excel"` |
| `include(String... fields)` | 全局包含导出字段列表 | `(String...) -> FastExcelPlusBuilder` | 空列表 |
| `exclude(String... fields)` | 全局排除导出字段列表 | `(String...) -> FastExcelPlusBuilder` | 空列表 |
| `onlyExcelProperty(boolean onlyExcelProperty)` | 全局仅导出标注 `@ExcelProperty` 的字段 | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `autoMerge(boolean autoMerge)` | 全局开启 `@ExcelMerge` 同值合并 | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `fill(boolean fill)` | 是否使用模板填充模式（`writer.fill`） | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `i18nHeader(boolean i18nHeader)` | 是否开启表头国际化（需容器存在 `I18nHeaderCellWriteHandler`） | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `sheetName(String sheetName)` | 设置当前 Sheet 名称 | `(String) -> FastExcelPlusBuilder` | `"Sheet1"` |
| `sheetNo(int sheetNo)` | 设置当前 Sheet 序号（从 0 开始） | `(int) -> FastExcelPlusBuilder` | `-1`（自动递增） |
| `dataClass(Class<?> dataClass)` | 设置当前 Sheet 数据模型类型（空列表导出表头必填） | `(Class<?>) -> FastExcelPlusBuilder` | 非空数据时自动推断 |
| `sheetIncludes(String... fields)` | 当前 Sheet 包含导出字段列表 | `(String...) -> FastExcelPlusBuilder` | 空列表 |
| `sheetExcludes(String... fields)` | 当前 Sheet 排除导出字段列表 | `(String...) -> FastExcelPlusBuilder` | 空列表 |
| `sheetOnlyExcelProperty(boolean onlyExcelProperty)` | 当前 Sheet 仅导出 `@ExcelProperty` 字段 | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `sheetAutoMerge(boolean autoMerge)` | 当前 Sheet 开启 `@ExcelMerge` 同值合并 | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `validationStartRow(int row)` | 当前 Sheet 数据校验起始行索引 | `(int) -> FastExcelPlusBuilder` | `-1`（引擎生效为 `1`） |
| `validationEndRow(int row)` | 当前 Sheet 数据校验结束行索引 | `(int) -> FastExcelPlusBuilder` | `-1`（引擎生效为 `65535`） |
| `sheet(String sheetName, Class<?> dataClass, List<?> data)` | 追加一个 Sheet 并将其设为当前 Sheet | `(String, Class<?>, List<?>) -> FastExcelPlusBuilder` | — |
| `sheet(String sheetName, Class<?> dataClass, List<?> data, Consumer<SheetConfig> customizer)` | 追加一个 Sheet 并通过回调精细定制 `SheetConfig` | `(String, Class<?>, List<?>, Consumer<SheetConfig>) -> FastExcelPlusBuilder` | — |
| `sheet(SheetConfig sheetConfig)` | 直接追加已构建的 `SheetConfig` 对象 | `(SheetConfig) -> FastExcelPlusBuilder` | — |
| `writeTo(OutputStream outputStream)` | 终端方法：导出写入到指定 `OutputStream` | `(OutputStream) -> void` | — |
| `writeToFile(String filePath)` | 终端方法：导出写入本地文件（内部自动关闭流） | `(String) -> void`（`throws IOException`） | — |
| `asInputStream()` | 终端方法：导出到内存缓冲并返回 `InputStream` | `() -> InputStream` | — |

> 水印、图表、进度监听、自定义 `WriteHandler` / `Converter` / `HeadGenerator` 与 `.engine(...)` 等高阶扩展方法见 [水印、图表、进度与自定义扩展](/programmatic/export-advanced)。

### `ExportConfig` 配置项

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `fileName` | 导出文件名（不含后缀） | `String` | `null` |
| `suffix` | Excel 文件格式后缀 | `ExcelTypeEnum` | `ExcelTypeEnum.XLSX` |
| `password` | 工作簿加密密码 | `String` | `null` |
| `inMemory` | 是否强制内存模式 | `boolean` | `false` |
| `autoCloseStream` | 是否自动关闭输出流 | `boolean` | `false` |
| `template` | 模板文件名（相对 `templatePath`） | `String` | `null` |
| `templatePath` | 模板根目录，为 `null` 时使用引擎默认配置 | `String` | `null` |
| `includeFields` | 全局包含导出字段集合 | `List<String>` | 空 `ArrayList` |
| `excludeFields` | 全局排除导出字段集合 | `List<String>` | 空 `ArrayList` |
| `onlyExcelProperty` | 全局仅导出 `@ExcelProperty` 字段 | `boolean` | `false` |
| `autoMerge` | 全局启用自动合并 | `boolean` | `false` |
| `fill` | 是否启用模板填充模式 | `boolean` | `false` |
| `i18nHeader` | 是否启用表头国际化 | `boolean` | `false` |
| `headGeneratorClass` | 全局自定义表头生成器类 | `Class<? extends HeadGenerator>` | `null` |
| `writeHandlerClasses` | 自定义 `WriteHandler` 类型列表 | `List<Class<? extends WriteHandler>>` | 空 `ArrayList` |
| `writeHandlers` | 自定义 `WriteHandler` 实例列表 | `List<WriteHandler>` | 空 `ArrayList` |
| `converterClasses` | 自定义 `Converter` 类型列表 | `List<Class<? extends Converter>>` | 空 `ArrayList` |
| `converters` | 自定义 `Converter` 实例列表 | `List<Converter<?>>` | 空 `ArrayList` |
| `progressListener` | 导出进度回调监听器 | `ExportProgressListener` | `null` |
| `progressInterval` | 进度回调触发间隔（行数） | `int` | `100` |
| `watermark` | 水印配置对象 | `WatermarkConfig` | `null` |
| `charts` | 图表配置列表（支持多图表） | `List<ChartConfig>` | 空 `ArrayList` |
| `sheets` | Sheet 配置列表 | `List<SheetConfig>` | 空 `ArrayList` |
| `writerBuilderCustomizer` | `ExcelWriterBuilder` 后置定制器 | `UnaryOperator<ExcelWriterBuilder>` | `null` |
| `fromAnnotation(ExportExcel annotation)` | 静态工厂：从 `@ExportExcel` 注解构建 `ExportConfig`（不含 `sheets`，且 `autoCloseStream=true`） | `(ExportExcel) -> ExportConfig` | — |

### `SheetConfig` 配置项

支持链式 Setter（`@Accessors(chain = true)`）：

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `sheetNo` | Sheet 序号（`< 0` 表示按添加顺序自动分配） | `int` | `-1` |
| `sheetName` | Sheet 名称 | `String` | `"Sheet1"` |
| `dataClass` | 数据实体类（非空数据时引擎自动推断） | `Class<?>` | `null` |
| `data` | 当前 Sheet 待导出数据列表 | `List<?>` | 空 `ArrayList` |
| `includes` | 当前 Sheet 包含字段列表 | `List<String>` | 空 `ArrayList` |
| `excludes` | 当前 Sheet 排除字段列表 | `List<String>` | 空 `ArrayList` |
| `onlyExcelProperty` | 当前 Sheet 仅导出 `@ExcelProperty` 字段 | `boolean` | `false` |
| `autoMerge` | 当前 Sheet 开启同值合并 | `boolean` | `false` |
| `validationStartRow` | 数据校验起始行索引（`< 0` 时引擎生效为 `1`） | `int` | `-1` |
| `validationEndRow` | 数据校验结束行索引（`< 0` 时引擎生效为 `65535`） | `int` | `-1` |
| `headGenerateClass` | 当前 Sheet 自定义表头生成器类（优先级高于全局） | `Class<? extends HeadGenerator>` | `null` |
| `fromAnnotation(Sheet annotation, List<?> data)` | 静态工厂：从 `@Sheet` 注解与数据列表构建 `SheetConfig` | `(Sheet, List<?>) -> SheetConfig` | — |
