---
title: List Expansion Export
outline: [2, 3]
---

# List Expansion Export

`@FlattenList` automatically expands `List` properties of an entity into multiple rows and merges cells of non-`List` fields belonging to the same parent object by default. It is ideal for one-to-many export scenarios such as orders with line items or students with courses and awards.

## Basic Usage (Single List Expansion)

Can be combined with `@FlattenProperty` to export parent fields, nested object fields, and detail lists together:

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

    // Automatically flatten customer info
    @FlattenProperty(prefix = "Customer-")
    private Customer customer;

    // Automatically expand order items and merge cells of non-List fields
    @FlattenList(prefix = "Item-")
    private List<OrderItem> items;
}
```

Exported table preview:

| Order No | Order Time | Order Status | Customer-Name | Item-Name | Item-Quantity |
| :--- | :--- | :--- | :--- | :--- | :--- |
| ORDER001 | 2025-11-17 10:00:00 | Completed | Alice | Product A | 2 |
| *(merged)* | *(merged)* | *(merged)* | *(merged)* | Product B | 1 |
| *(merged)* | *(merged)* | *(merged)* | *(merged)* | Product C | 3 |

## Multi-List Expansion Example

When an entity contains multiple `@FlattenList` fields (for example, a student with multiple courses and multiple awards), the framework aligns and expands them according to `multiListStrategy`:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FlattenListStudentDTO {

    @ExcelProperty("Student Name")
    private String name;

    @ExcelProperty("Student No")
    private String studentNo;

    @ExcelProperty("Class")
    private String className;

    // Multiple lists default to MAX_LENGTH strategy; shorter lists are padded with blanks
    @FlattenList(prefix = "Course-")
    private List<Course> courses;

    @FlattenList(prefix = "Award-")
    private List<Award> awards;
}
```

## Export Usage

`ExcelExportEngine` automatically detects `@FlattenList` annotations on entities. **Both declarative `@ExportExcel` and programmatic `FastExcelPlus.export()` are supported directly**, with no manual row-expansion or cell-merging code required.

### 1. Declarative Annotation (`@ExportExcel`)

```java
@GetMapping("/flatten-list-order")
@ExportExcel(
    name = "Order Item List",
    sheets = @Sheet(sheetName = "Order Items")
)
public List<FlattenListOrderDTO> flattenListOrderExport() {
    return testDataService.generateFlattenListOrders(5);
}

@GetMapping("/flatten-list-student")
@ExportExcel(
    name = "Student Courses & Awards",
    sheets = @Sheet(sheetName = "Student Info")
)
public List<FlattenListStudentDTO> flattenListStudentExport() {
    return testDataService.generateFlattenListStudents(5);
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

```java
FastExcelPlus.export(orders)
    .dataClass(FlattenListOrderDTO.class)
    .sheetName("Order Items")
    .writeTo(outputStream);
```

## `@FlattenList` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `prefix` | Header prefix for expanded fields to avoid column name collisions | `String` | `""` |
| `suffix` | Header suffix for expanded fields | `String` | `""` |
| `emptyStrategy` | Strategy when the list is empty or `null`: `KEEP_ROW` (keep one row with empty values), `SKIP_ROW` (skip the entire row) | `FlattenList.EmptyListStrategy` | `EmptyListStrategy.KEEP_ROW` |
| `multiListStrategy` | Strategy for merging multiple list fields: `MAX_LENGTH` (expand by longest list, pad shorter ones with blanks), `MIN_LENGTH` (expand by shortest list, truncate longer ones), `CARTESIAN` (Cartesian product of all combinations) | `FlattenList.MultiListStrategy` | `MultiListStrategy.MAX_LENGTH` |
| `order` | Controls the column order of expanded list fields in the header; smaller values appear earlier | `int` | `0` |
| `maxRows` | Maximum number of expanded rows per parent object; `0` means unlimited | `int` | `0` |
| `mergeCell` | Whether to automatically merge cells of non-List fields (`true` merges cells; `false` repeats values on every row) | `boolean` | `true` |

::: warning Caution
- When using `MultiListStrategy.CARTESIAN` (Cartesian product), the number of expanded rows grows by the product of all list sizes. Use it carefully with large datasets or pair it with `maxRows` to cap row count.
:::
