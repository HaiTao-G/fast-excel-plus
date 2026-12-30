---
title: List Aggregation Import
outline: [2, 3]
---

# List Aggregation Import

When an Excel sheet contains flattened one-to-many detail rows (for example, an order detail sheet exported with `@FlattenList`), the framework uses `FlattenListReadListener` to automatically aggregate consecutive rows belonging to the same parent record back into parent objects containing a `List`.

## Entity Definition Example

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FlattenListOrderDTO {

    @ExcelProperty("Order No")
    private String orderNo;

    @ExcelProperty("Order Time")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime orderTime;

    @ExcelProperty("Order Status")
    private String status;

    // Also supports restoring @FlattenProperty nested objects at the same time
    @FlattenProperty(prefix = "Customer-")
    private Customer customer;

    // Aggregates detail rows back into an order items list
    @FlattenList(prefix = "Item-")
    private List<OrderItem> items;
}
```

## How to Import

When the target entity class contains `@FlattenList`, the framework **automatically detects it and switches to `FlattenListReadListener`** during import. You do not need to create the listener manually in either declarative or programmatic mode.

### 1. Declarative Annotation (`@ImportExcel`)

Annotate your Controller method parameter with `@ImportExcel`:

```java
@PostMapping("/flatten-list-order")
public Map<String, Object> flattenListOrderImport(@ImportExcel List<FlattenListOrderDTO> data) {
    Map<String, Object> response = new HashMap<>();
    response.put("success", true);
    response.put("count", data.size());
    response.put("data", data);
    return response;
}
```

### 2. Programmatic Import (`FastExcelPlus.read()`)

In non-web environments or service layers, `FastExcelPlus.read(...)` relies on `ExcelImportEngine` to automatically detect `@FlattenList` and perform multi-row aggregation:

```java
// Read directly and return the aggregated object list
List<FlattenListOrderDTO> orders = FastExcelPlus.read(inputStream, FlattenListOrderDTO.class)
    .doRead();

// Or use doReadWithResult() to obtain the wrapped result, or read from a local File
ImportResult<FlattenListOrderDTO> result = FastExcelPlus.read(new File("orders.xlsx"), FlattenListOrderDTO.class)
    .sheetName("Order Details")
    .doReadWithResult();
```

## `@FlattenList` Aggregation-Related Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `prefix` | Header prefix matched for `List` element columns during import; must match the Excel headers (e.g., `"Item-"` matches `"Item-Name"`) | `String` | `""` |
| `suffix` | Header suffix matched for `List` element columns during import; must match the Excel headers | `String` | `""` |
| `emptyStrategy` | Export strategy for empty lists (`KEEP_ROW` / `SKIP_ROW`); empty element rows are automatically skipped during import | `FlattenList.EmptyListStrategy` | `EmptyListStrategy.KEEP_ROW` |
| `multiListStrategy` | Export expansion strategy for multiple lists (`MAX_LENGTH` / `MIN_LENGTH` / `CARTESIAN`) | `FlattenList.MultiListStrategy` | `MultiListStrategy.MAX_LENGTH` |
| `order` | Controls column header ordering during export | `int` | `0` |
| `maxRows` | Limits the maximum number of expanded rows during export (`0` means unlimited) | `int` | `0` |
| `mergeCell` | Whether to merge non-`List` cells during export | `boolean` | `true` |

## How Aggregation Works

1. `FlattenListReadListener` reads the header row, builds a mapping between column indices and column names, and uses the `prefix` and `suffix` configured on `@FlattenList` / `@FlattenProperty` to resolve which columns belong to regular fields, nested fields, and list element fields.
2. As each data row is read, it extracts the values of all regular fields (non-`List` fields annotated with `@ExcelProperty`).
3. It compares the current row's regular field values against the previous row's:
   - If they match completely, the row belongs to the same parent object: an element object is constructed from the detail columns and appended to the corresponding `List`.
   - If they differ, the previous parent object is finalized and a new parent object is created (populating both regular fields and `@FlattenProperty` nested objects).
4. Once reading completes, the final parent object is saved and the aggregated list is returned.

::: warning Important Notes
- Multiple rows belonging to the same parent object must appear **consecutively** in the Excel sheet.
- All rows of the same parent object must share identical regular field values (if cells were merged during export, ensure grouping identifiers remain consistent before reading).
- Column headers for `List` element fields and `@FlattenProperty` fields must match the configured `prefix` / `suffix` + `@ExcelProperty` names.
- Automatic type conversion is supported for common primitive types as well as `BigDecimal`, `LocalDate`, and `LocalDateTime`.
:::
