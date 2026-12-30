---
title: Dynamic Header Export
outline: [2, 3]
---

# Dynamic Header Export

`@DynamicHeaders` dynamically generates header columns from data or configuration, making it ideal for exports with a variable number of columns such as custom product attributes, EAV models, and dynamic extension fields.

## Entity Definition Example (`FROM_DATA` & `FROM_CONFIG`)

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DynamicHeaderDTO {

    @ExcelProperty("Product ID")
    private Long productId;

    @ExcelProperty("Product Name")
    private String productName;

    @ExcelProperty("Category")
    private String category;

    // 1. FROM_DATA: Automatically extract keys from Maps across all rows as headers, sorted ascending
    @DynamicHeaders(
        strategy = DynamicHeaderStrategy.FROM_DATA,
        headerPrefix = "Attr-",
        order = DynamicHeaders.SortOrder.ASC
    )
    private Map<String, Object> properties;

    // 2. FROM_CONFIG: Use predefined header list from the annotation
    @DynamicHeaders(
        strategy = DynamicHeaderStrategy.FROM_CONFIG,
        headers = { "Note 1", "Note 2", "Note 3", "Note 4" },
        headerPrefix = "Ext-"
    )
    private Map<String, Object> extFields;
}
```

With `MIXED` mode, the framework outputs the predefined required `headers` first, then appends any additional dynamic keys found in the data that are not listed in the configuration:

```java
@DynamicHeaders(
    strategy = DynamicHeaderStrategy.MIXED,
    headers = { "Color", "Size" },
    headerPrefix = "Spec-"
)
private Map<String, Object> specs;
```

## Export Usage

Once `@DynamicHeaders` is configured, `ExcelExportEngine` **automatically detects and expands dynamic headers and their corresponding column data** during export.

### 1. Declarative Annotation (`@ExportExcel`)

```java
@GetMapping("/dynamic-header")
@ExportExcel(
    name = "Dynamic Header Example",
    sheets = @Sheet(sheetName = "Product List")
)
public List<DynamicHeaderDTO> dynamicHeaderExport() {
    return testDataService.generateDynamicHeaderData(15);
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

```java
FastExcelPlus.export(products)
    .dataClass(DynamicHeaderDTO.class)
    .sheetName("Product List")
    .writeTo(outputStream);
```

## `@DynamicHeaders` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `strategy` | Dynamic header generation strategy: `FROM_DATA` (extract from data), `FROM_CONFIG` (read from config), `MIXED` (hybrid mode) | `DynamicHeaderStrategy` | `DynamicHeaderStrategy.FROM_DATA` |
| `headers` | Predefined header list used when `strategy` is `FROM_CONFIG` or `MIXED` | `String[]` | `{}` |
| `headerPrefix` | Unified prefix added to dynamically generated headers (e.g., `"Attr-"`) | `String` | `""` |
| `headerSuffix` | Unified suffix added to dynamically generated headers (e.g., `"-Value"`) | `String` | `""` |
| `sourceField` | Source field name specifying which field to extract dynamic headers from (used when the annotated field is an object containing a `Map` rather than a `Map` itself) | `String` | `""` |
| `order` | Sort order for dynamic header keys: `NONE` (preserve original order), `ASC` (ascending), `DESC` (descending) | `DynamicHeaders.SortOrder` | `SortOrder.NONE` |
| `maxColumns` | Maximum number of dynamic columns; `-1` means unlimited | `int` | `-1` |
| `enabled` | Whether dynamic headers are enabled; set to `false` to temporarily disable | `boolean` | `true` |

## Enum Reference

### `DynamicHeaderStrategy`

| Enum Value | Description | Use Case |
| :--- | :--- | :--- |
| `FROM_DATA` | Iterates over all data rows and collects all `Map` keys as headers | Attributes are completely dynamic and column names cannot be predetermined |
| `FROM_CONFIG` | Uses only the predefined header list specified in `headers` | Column names are known and fixed, output in a fixed order |
| `MIXED` | Outputs predefined `headers` first, then appends remaining dynamic keys from data | Fixed core fields plus optional dynamic extension fields |

### `DynamicHeaders.SortOrder`

| Enum Value | Description |
| :--- | :--- |
| `NONE` | No sorting; preserves insertion order or data traversal order |
| `ASC` | Sorts header keys in ascending lexicographical order |
| `DESC` | Sorts header keys in descending lexicographical order |
