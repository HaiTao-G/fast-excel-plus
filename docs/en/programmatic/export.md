---
title: Single / Multi-Sheet & Streaming Export
outline: [2, 3]
---

# 📤 Single / Multi-Sheet & Streaming Export

`FastExcelPlus.export(...)` is the unified fluent entry point for programmatic export. Powered by `ExcelExportEngine` under the hood, it has **zero dependency on the Servlet API or Spring MVC**, making it suitable for the service layer, scheduled jobs, MQ consumers, batch jobs, and non-Spring applications.

::: tip Stream Management Policy
Programmatic export defaults to `autoCloseStream(false)` and **does not automatically close an externally supplied `OutputStream`** after writing completes (making it convenient to keep writing to reusable streams such as `ZipOutputStream`). When using `writeToFile(path)`, the underlying file stream is closed automatically.
:::

## 1. Single-Sheet Export

### Write to a Local File or Any OutputStream

```java
List<UserDTO> users = testDataService.generateUsers(20);

// 1. Write to a local file
FastExcelPlus.export(users)
    .dataClass(UserDTO.class) // Inferred automatically for non-empty lists; specify explicitly for empty lists to emit headers
    .sheetName("User Info")
    .onlyExcelProperty(true)
    .writeToFile("/tmp/user_report.xlsx");

// 2. Write to any OutputStream
try (OutputStream out = new FileOutputStream("/tmp/out.xlsx")) {
    FastExcelPlus.export(users)
        .sheetName("User Info")
        .dataClass(UserDTO.class)
        .writeTo(out);
}
```

### Export as `InputStream` (Ideal for OSS / COS Uploads and Email Attachments)

Reference example: `ProgrammaticExportController#exportAsStream`:

```java
List<UserDTO> users = testDataService.generateUsers(25);
try (InputStream is = FastExcelPlus.export(users)
        .sheetName("Stream Export")
        .dataClass(UserDTO.class)
        .asInputStream()) {
    // Upload directly to object storage or attach to an email
    ossClient.putObject("my-bucket", "reports/users.xlsx", is, metadata);
}
```

## 2. Multi-Sheet Export

Use the no-arg entry point `FastExcelPlus.export()` and chain `.sheet(...)` calls. Subsequent sheet-scoped methods such as `.sheetNo(...)`, `.sheetAutoMerge(...)`, `.sheetIncludes(...)`, and `.sheetExcludes(...)` automatically apply to the **most recently added sheet**. You can also pass a `Consumer<SheetConfig>` customizer or a `SheetConfig` object directly.

Reference example: `ProgrammaticExportController#multiSheetExport`:

```java
FastExcelPlus.export()
    .fileName("Programmatic-Multi-Sheet-Report")
    // Approach 1: Configure the current sheet with chained shorthand methods
    .sheet("Employees (Auto-Merge)", EmployeeDTO.class, employees)
        .sheetNo(0)
        .sheetAutoMerge(true)
    // Approach 2: Fine-grained configuration via Consumer<SheetConfig>
    .sheet("Orders (Selected Columns)", OrderDTO.class, orders,
        s -> s.setSheetNo(1).getIncludes().addAll(
            Arrays.asList("orderNo", "customerName", "amount", "status")))
    // Approach 3: Pass a SheetConfig object directly
    .sheet(new SheetConfig()
        .setSheetNo(2)
        .setSheetName("Summary")
        .setDataClass(SummaryDTO.class)
        .setData(summaryList))
    .writeToFile("/tmp/multi_sheet_report.xlsx");
```

## 3. Field Filtering & Workbook Encryption

`onlyExcelProperty(true)` and `sheetExcludes(...)` can be safely combined (the engine merges excluded field sets automatically without overwriting). Reference example: `ProgrammaticExportController#encryptedExport`:

```java
FastExcelPlus.export(users)
    .fileName("Programmatic-Encrypted-Report")
    .sheetName("Confidential Data")
    .dataClass(UserDTO.class)
    .suffix(ExcelTypeEnum.XLSX)
    .password("123456")              // Workbook open password
    .onlyExcelProperty(true)         // Export only fields annotated with @ExcelProperty (supports superclass inheritance)
    .sheetExcludes("phone", "email") // Additionally exclude specific fields
    .writeTo(outputStream);
```

## 4. Template Fill Export

Enter template fill mode quickly via `FastExcelPlus.fill(...)` (which automatically enables `fill(true)`). Use `.templatePath(...)` to override the global `excel.template-path` setting (defaults to `classpath:excel/`):

```java
FastExcelPlus.fill(orderItems)
    .template("order-template.xlsx")
    .templatePath("templates/excel") // Override the engine's default excel/ directory
    .writeToFile("/tmp/order_filled.xlsx");
```

## 5. Automatic Routing for Special Write Paths

Consistent with annotation mode, programmatic export automatically inspects each non-empty sheet's entity class (including inherited superclass fields) for advanced structural annotations and routes writing to the corresponding dedicated processor in the following priority order:

1. **`@DynamicHeaders`** (with `enabled = true`): Dynamically expands `Map` fields into dynamic headers (reuses `DynamicHeaderProcessor`).
2. **`@FlattenList`**: Expands one-to-many master-detail lists vertically and automatically merges master-row cells (reuses `ListEntityExpander`).
3. **`@FlattenProperty`**: Flattens nested object properties into multiple columns (reuses `FlattenFieldProcessor`).
4. **`@RelatedSheet`** (with `enabled = true`): Exports master-detail related sheets and automatically generates navigation hyperlinks (reuses `MultiSheetRelationProcessor`).

Reference example: `ProgrammaticExportController#specialExport`. Usage is identical to standard export, with no extra configuration required:

```java
// 1. Dynamic header export (entity annotated with @DynamicHeaders)
FastExcelPlus.export(dynamicList)
    .sheetName("Dynamic Headers")
    .dataClass(DynamicHeaderDTO.class)
    .writeTo(outputStream);

// 2. Master-detail list expansion export (entity annotated with @FlattenList)
FastExcelPlus.export(flattenListOrders)
    .sheetName("Order Details")
    .dataClass(FlattenListOrderDTO.class)
    .writeTo(outputStream);

// 3. Nested property flattening export (entity annotated with @FlattenProperty)
FastExcelPlus.export(flattenProps)
    .sheetName("Flattened Properties")
    .dataClass(FlattenPropertyExampleDTO.class)
    .writeTo(outputStream);

// 4. Related multi-sheet export (entity annotated with @RelatedSheet)
FastExcelPlus.export(relatedOrders)
    .sheetName("Master Orders")
    .dataClass(MultiSheetOrderDTO.class)
    .writeTo(outputStream);
```

---

## 6. API Reference

### `FastExcelPlus` Export Entry Points & `FastExcelPlusBuilder`

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.export(List<?> data)` | Single-sheet export entry point; automatically creates the first sheet and binds data | `(List<?>) -> FastExcelPlusBuilder` | — |
| `FastExcelPlus.export()` | Multi-sheet export entry point; append sheets via `.sheet(...)` | `() -> FastExcelPlusBuilder` | — |
| `FastExcelPlus.fill(List<?> data)` | Template fill export entry point (automatically enables `fill(true)`) | `(List<?>) -> FastExcelPlusBuilder` | — |
| `fileName(String fileName)` | Sets the export file name without extension (used by `FastExcelWeb`) | `(String) -> FastExcelPlusBuilder` | `null` |
| `suffix(ExcelTypeEnum suffix)` | Sets the file format (`XLSX` / `XLS`) | `(ExcelTypeEnum) -> FastExcelPlusBuilder` | `ExcelTypeEnum.XLSX` |
| `password(String password)` | Sets the workbook encryption open password | `(String) -> FastExcelPlusBuilder` | `null` |
| `inMemory(boolean inMemory)` | Enables in-memory mode (automatically forced when watermarks, charts, or comments are used) | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `autoCloseStream(boolean autoCloseStream)` | Whether to automatically close the target `OutputStream` after writing | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `template(String template)` | Specifies the template file name under the classpath | `(String) -> FastExcelPlusBuilder` | `null` |
| `templatePath(String templatePath)` | Overrides the global template root directory (e.g., `"templates/excel"`) | `(String) -> FastExcelPlusBuilder` | Engine default `"excel"` |
| `include(String... fields)` | Global list of fields to include in export | `(String...) -> FastExcelPlusBuilder` | Empty list |
| `exclude(String... fields)` | Global list of fields to exclude from export | `(String...) -> FastExcelPlusBuilder` | Empty list |
| `onlyExcelProperty(boolean onlyExcelProperty)` | Globally exports only fields annotated with `@ExcelProperty` | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `autoMerge(boolean autoMerge)` | Globally enables `@ExcelMerge` same-value cell merging | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `fill(boolean fill)` | Whether to use template fill mode (`writer.fill`) | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `i18nHeader(boolean i18nHeader)` | Whether to enable header i18n (requires `I18nHeaderCellWriteHandler` in the container) | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `sheetName(String sheetName)` | Sets the name of the current sheet | `(String) -> FastExcelPlusBuilder` | `"Sheet1"` |
| `sheetNo(int sheetNo)` | Sets the 0-based index of the current sheet | `(int) -> FastExcelPlusBuilder` | `-1` (auto-increment) |
| `dataClass(Class<?> dataClass)` | Sets the data model class for the current sheet (required to emit headers for empty lists) | `(Class<?>) -> FastExcelPlusBuilder` | Auto-inferred for non-empty data |
| `sheetIncludes(String... fields)` | Fields to include in the current sheet | `(String...) -> FastExcelPlusBuilder` | Empty list |
| `sheetExcludes(String... fields)` | Fields to exclude from the current sheet | `(String...) -> FastExcelPlusBuilder` | Empty list |
| `sheetOnlyExcelProperty(boolean onlyExcelProperty)` | Exports only `@ExcelProperty` fields for the current sheet | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `sheetAutoMerge(boolean autoMerge)` | Enables `@ExcelMerge` same-value merging for the current sheet | `(boolean) -> FastExcelPlusBuilder` | `false` |
| `validationStartRow(int row)` | Start row index for data validation on the current sheet | `(int) -> FastExcelPlusBuilder` | `-1` (engine defaults to `1`) |
| `validationEndRow(int row)` | End row index for data validation on the current sheet | `(int) -> FastExcelPlusBuilder` | `-1` (engine defaults to `65535`) |
| `sheet(String sheetName, Class<?> dataClass, List<?> data)` | Appends a sheet and makes it the current sheet | `(String, Class<?>, List<?>) -> FastExcelPlusBuilder` | — |
| `sheet(String sheetName, Class<?> dataClass, List<?> data, Consumer<SheetConfig> customizer)` | Appends a sheet and customizes its `SheetConfig` via a callback | `(String, Class<?>, List<?>, Consumer<SheetConfig>) -> FastExcelPlusBuilder` | — |
| `sheet(SheetConfig sheetConfig)` | Appends a pre-built `SheetConfig` object directly | `(SheetConfig) -> FastExcelPlusBuilder` | — |
| `writeTo(OutputStream outputStream)` | Terminal operation: exports to the specified `OutputStream` | `(OutputStream) -> void` | — |
| `writeToFile(String filePath)` | Terminal operation: exports to a local file (closes the stream automatically) | `(String) -> void` (`throws IOException`) | — |
| `asInputStream()` | Terminal operation: exports to an in-memory buffer and returns an `InputStream` | `() -> InputStream` | — |

> For watermarks, charts, progress listeners, custom `WriteHandler` / `Converter` / `HeadGenerator`, and `.engine(...)`, see [Watermarks, Charts, Progress & Custom Extensions](/en/programmatic/export-advanced).

### `ExportConfig` Configuration Options

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `fileName` | Export file name (without extension) | `String` | `null` |
| `suffix` | Excel file format extension | `ExcelTypeEnum` | `ExcelTypeEnum.XLSX` |
| `password` | Workbook encryption password | `String` | `null` |
| `inMemory` | Whether to force in-memory mode | `boolean` | `false` |
| `autoCloseStream` | Whether to automatically close the output stream | `boolean` | `false` |
| `template` | Template file name (relative to `templatePath`) | `String` | `null` |
| `templatePath` | Template root directory; uses engine default when `null` | `String` | `null` |
| `includeFields` | Global collection of fields to include | `List<String>` | Empty `ArrayList` |
| `excludeFields` | Global collection of fields to exclude | `List<String>` | Empty `ArrayList` |
| `onlyExcelProperty` | Globally exports only `@ExcelProperty` fields | `boolean` | `false` |
| `autoMerge` | Globally enables auto-merging | `boolean` | `false` |
| `fill` | Whether to enable template fill mode | `boolean` | `false` |
| `i18nHeader` | Whether to enable header i18n | `boolean` | `false` |
| `headGeneratorClass` | Global custom header generator class | `Class<? extends HeadGenerator>` | `null` |
| `writeHandlerClasses` | List of custom `WriteHandler` classes | `List<Class<? extends WriteHandler>>` | Empty `ArrayList` |
| `writeHandlers` | List of custom `WriteHandler` instances | `List<WriteHandler>` | Empty `ArrayList` |
| `converterClasses` | List of custom `Converter` classes | `List<Class<? extends Converter>>` | Empty `ArrayList` |
| `converters` | List of custom `Converter` instances | `List<Converter<?>>` | Empty `ArrayList` |
| `progressListener` | Export progress callback listener | `ExportProgressListener` | `null` |
| `progressInterval` | Progress callback trigger interval (in rows) | `int` | `100` |
| `watermark` | Watermark configuration object | `WatermarkConfig` | `null` |
| `charts` | List of chart configurations (supports multiple charts) | `List<ChartConfig>` | Empty `ArrayList` |
| `sheets` | List of sheet configurations | `List<SheetConfig>` | Empty `ArrayList` |
| `writerBuilderCustomizer` | Post-processor customizer for `ExcelWriterBuilder` | `UnaryOperator<ExcelWriterBuilder>` | `null` |
| `fromAnnotation(ExportExcel annotation)` | Static factory: builds `ExportConfig` from `@ExportExcel` (excludes `sheets`; sets `autoCloseStream=true`) | `(ExportExcel) -> ExportConfig` | — |

### `SheetConfig` Configuration Options

Supports chained setters (`@Accessors(chain = true)`):

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `sheetNo` | Sheet index (`< 0` assigns sequentially by addition order) | `int` | `-1` |
| `sheetName` | Sheet name | `String` | `"Sheet1"` |
| `dataClass` | Data entity class (auto-inferred by the engine for non-empty data) | `Class<?>` | `null` |
| `data` | Data list to export for the current sheet | `List<?>` | Empty `ArrayList` |
| `includes` | Fields to include in the current sheet | `List<String>` | Empty `ArrayList` |
| `excludes` | Fields to exclude from the current sheet | `List<String>` | Empty `ArrayList` |
| `onlyExcelProperty` | Exports only `@ExcelProperty` fields for the current sheet | `boolean` | `false` |
| `autoMerge` | Enables same-value merging for the current sheet | `boolean` | `false` |
| `validationStartRow` | Start row index for data validation (`< 0` defaults to `1` in the engine) | `int` | `-1` |
| `validationEndRow` | End row index for data validation (`< 0` defaults to `65535` in the engine) | `int` | `-1` |
| `headGenerateClass` | Custom header generator class for the current sheet (takes precedence over global) | `Class<? extends HeadGenerator>` | `null` |
| `fromAnnotation(Sheet annotation, List<?> data)` | Static factory: builds `SheetConfig` from a `@Sheet` annotation and data list | `(Sheet, List<?>) -> SheetConfig` | — |
