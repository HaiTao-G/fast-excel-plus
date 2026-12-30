---
title: Basic Export
outline: [2, 3]
---

# 📤 Basic Export

Annotate a Spring MVC Controller method with `@ExportExcel` and return a `List<T>` directly to automatically convert the result into an Excel file and write it to the HTTP response stream.

## Basic Usage

```java
@GetMapping("/simple")
@ExportExcel(
    name = "UserList",
    sheets = @Sheet(sheetName = "User Info")
)
public List<UserDTO> simpleExport(@RequestParam(defaultValue = "10") int count) {
    return testDataService.generateUsers(count);
}
```

Accessing this endpoint will directly download `UserList.xlsx`.

## Exporting Empty Data (with Headers)

When the returned `List` is empty, if you still want to export an Excel file with headers, you must specify the `clazz` attribute in `@Sheet`:

```java
@GetMapping("/empty")
@ExportExcel(
    name = "EmptyUserList",
    sheets = @Sheet(
        sheetName = "User Info",
        clazz = UserDTO.class // Required: specifies the data type to generate headers
    )
)
public List<UserDTO> emptyExport() {
    return Collections.emptyList();
}
```

::: tip Note
- When `clazz` is specified, empty data automatically generates headers based on the `@ExcelProperty` definitions on the entity class.
- When `clazz` is omitted, empty data only creates an empty sheet without headers.
:::

## Column Order, Column Width, and Row Height

Use FastExcel's `@ExcelProperty(index = ...)`, `@ColumnWidth`, and `@ContentRowHeight` annotations to control the exported column order and cell dimensions (see `ProductDTO`):

```java
@Data
@ContentRowHeight(25)
public class ProductDTO {

    @ExcelProperty(value = "Product ID", index = 0)
    @ColumnWidth(10)
    private Long id;

    @ExcelProperty(value = "Product Name", index = 1)
    @ColumnWidth(20)
    private String name;

    @ExcelProperty(value = "Category", index = 2)
    @ColumnWidth(15)
    private String category;

    @ExcelProperty(value = "Price", index = 3)
    @ColumnWidth(15)
    private BigDecimal price;

    @ExcelProperty(value = "Stock", index = 4)
    @ColumnWidth(10)
    private Integer stock;

    @ExcelProperty(value = "Description", index = 5)
    @ColumnWidth(50)
    private String description;
}
```

```java
@GetMapping("/styled")
@ExportExcel(
    name = "ProductList",
    sheets = @Sheet(sheetName = "Product Info")
)
public List<ProductDTO> styledExport(@RequestParam(defaultValue = "15") int count) {
    return testDataService.generateProducts(count);
}
```

::: tip Column Order Tips
- `index` does not need to start from `0` or be contiguous; columns are ordered in ascending order of `index`.
- Fields without an explicit `index` are ordered according to their declaration order in the class.
:::

## Export Only Annotated Fields

By default, all fields not annotated with `@ExcelIgnore` are exported. If you only want to export fields annotated with `@ExcelProperty`, set `onlyExcelProperty = true`:

```java
@GetMapping("/only-annotated")
@ExportExcel(
    name = "UserList-AnnotatedOnly",
    sheets = @Sheet(sheetName = "User Info"),
    onlyExcelProperty = true // Only export fields annotated with @ExcelProperty
)
public List<UserDTO> onlyAnnotatedExport(@RequestParam(defaultValue = "10") int count) {
    return testDataService.generateUsers(count);
}
```

::: tip Precedence
Both `onlyExcelProperty` and `autoMerge` can be configured on `@ExportExcel` and `@Sheet`. **Sheet-level configuration takes precedence over `@ExportExcel`-level configuration.**
:::

## `@ExportExcel` Annotation Parameters

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `name` | Exported filename (without extension); supports dynamic SpEL expressions | `String` | `""` |
| `suffix` | File format enum: `ExcelTypeEnum.XLSX`, `ExcelTypeEnum.XLS`, or `ExcelTypeEnum.CSV` | `ExcelTypeEnum` | `ExcelTypeEnum.XLSX` |
| `password` | File open password (native encryption; leave empty for no encryption) | `String` | `""` |
| `sheets` | Array of sheet configurations supporting single-sheet and multi-sheet exports | `Sheet[]` | `@Sheet(sheetName = "sheet1")` |
| `inMemory` | Whether to use in-memory mode (recommended for certain styling, comment, or formula features) | `boolean` | `false` |
| `template` | Relative path to the template file (relative to `excel.template-path`) | `String` | `""` |
| `include` | Global array of field names to include in export (no filtering if empty) | `String[]` | `{}` |
| `exclude` | Global array of field names to exclude from export | `String[]` | `{}` |
| `writeHandler` | Array of custom FastExcel `WriteHandler` interceptor classes | `Class<? extends WriteHandler>[]` | `{}` |
| `converter` | Array of custom data type `Converter` classes | `Class<? extends Converter>[]` | `{}` |
| `headGenerator` | Global custom header generator | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `i18nHeader` | Whether to enable header internationalization (resolved via Spring `MessageSource`) | `boolean` | `false` |
| `fill` | Whether to enable template fill mode (used together with `template`) | `boolean` | `false` |
| `onlyExcelProperty` | Whether to export only fields annotated with `@ExcelProperty` | `boolean` | `false` |
| `autoMerge` | Whether to automatically merge cells with identical values annotated with `@ExcelMerge` | `boolean` | `false` |
| `watermark` | Global watermark configuration (automatically adds watermarks to all sheets when enabled) | `ExcelWatermark` | `@ExcelWatermark(text = "", enabled = false)` |
| `chart` | Single chart configuration (automatically generates a chart in the sheet) | `ExcelChart` | `@ExcelChart(title = "", enabled = false)` |
| `charts` | Multiple chart configurations (supports generating multiple charts in the same sheet) | `ExcelChart[]` | `{}` |

## `@Sheet` Annotation Parameters

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `sheetNo` | Sheet index (0-based; `-1` assigns automatically in declaration order) | `int` | `-1` |
| `sheetName` | Sheet name | `String` | Required |
| `includes` | Array of field names to include in this sheet | `String[]` | `{}` |
| `excludes` | Array of field names to exclude from this sheet | `String[]` | `{}` |
| `headGenerateClass` | Custom header generator for this sheet | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `clazz` | Data entity class (required to generate headers when exporting empty data) | `Class<?>` | `Void.class` |
| `onlyExcelProperty` | Whether to export only fields annotated with `@ExcelProperty` in this sheet (overrides global setting) | `boolean` | `false` |
| `autoMerge` | Whether to automatically merge cells with identical values in this sheet (overrides global setting) | `boolean` | `false` |
| `validationStartRow` | Starting row for data validation (0-based; `-1` uses the default first data row) | `int` | `-1` |
| `validationEndRow` | Ending row for data validation (0-based; `-1` uses the default last row) | `int` | `-1` |
