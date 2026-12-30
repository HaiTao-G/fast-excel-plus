---
title: Auto Row Number
outline: [2, 3]
---

# Auto Row Number (`@ExcelLine`)

The `@ExcelLine` annotation supports both **auto-populating sequential row numbers on export** and **backfilling physical Excel row numbers on import**, eliminating the need to maintain manual counters in business code.

## Scenario 1: Auto-Generate Row Numbers on Export

Annotate a field with both `@ExcelLine` and `@ExcelProperty`. During export, the framework automatically registers `ExcelLineWriteHandler` and writes sequential row numbers `1, 2, 3...` starting from the first data row (automatically skipping header rows).

### Entity Class Definition (Reference: `RowNumberDTO`)

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RowNumberDTO {

    /**
     * Excel row number (auto-populated during export, starting from 1)
     */
    @ExcelLine
    @ExcelProperty(value = "Row No", index = 0)
    private Long rowNum;

    @ExcelProperty(value = "Product Name", index = 1)
    private String productName;

    @ExcelProperty(value = "Product Code", index = 2)
    private String productCode;

    @ExcelProperty(value = "Price", index = 3)
    private Double price;

    @ExcelProperty(value = "Stock", index = 4)
    private Integer stock;

    @ExcelProperty(value = "Category", index = 5)
    private String category;

    /**
     * No need to pass rowNum when constructing in business code
     */
    public RowNumberDTO(String productName, String productCode, Double price, Integer stock, String category) {
        this.productName = productName;
        this.productCode = productCode;
        this.price = price;
        this.stock = stock;
        this.category = category;
    }
}
```

### Controller Export Example (Reference: `AdvancedExportController#exportWithRowNumber`)

```java
@GetMapping("/api/export/advanced/row-number")
@ExportExcel(
    name = "Product List - With Row Numbers",
    sheets = @Sheet(sheetName = "Product List")
)
public List<RowNumberDTO> exportWithRowNumber(@RequestParam(defaultValue = "50") int count) {
    List<RowNumberDTO> products = new ArrayList<>();
    for (int i = 1; i <= count; i++) {
        products.add(new RowNumberDTO("Product-" + i, "P" + String.format("%04d", i), 99.0, 100, "Electronics"));
    }
    return products;
}
```

## Scenario 2: Backfill Physical Excel Row Numbers on Import

During imports, business validations (such as uniqueness checks or relational lookups) often need to tell users the exact row that failed (e.g., "Duplicate data on row N"). Simply add a `Long` field annotated with `@ExcelLine` and `@ExcelIgnore` to your import DTO:

```java
@Data
public class UserImportDTO {

    /**
     * Automatically backfilled with the physical Excel row number by DefaultAnalysisEventListener on import.
     * The header is row 1, and the first data row is row 2.
     */
    @ExcelLine
    @ExcelIgnore
    private Long lineNum;

    @ExcelProperty(value = "User ID", index = 0)
    @NotNull(message = "User ID cannot be null")
    private Long id;

    @ExcelProperty(value = "Username", index = 1)
    @NotBlank(message = "Username cannot be blank")
    private String username;

    @ExcelProperty(value = "Email", index = 2)
    @Email(message = "Invalid email format")
    private String email;
}
```

In your import controller, you can directly use `getLineNum()` on each record for precise business error reporting:

```java
@PostMapping("/api/import/check-duplicate")
public ResponseEntity<?> importUsers(@ImportExcel List<UserImportDTO> users) {
    List<String> bizErrors = new ArrayList<>();
    for (UserImportDTO user : users) {
        if (userRepository.existsByUsername(user.getUsername())) {
            bizErrors.add("Duplicate username on row " + user.getLineNum() + ": " + user.getUsername());
        }
    }
    return ResponseEntity.ok(bizErrors);
}
```

## `@ExcelLine` Annotation Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `@ExcelLine` | Field-level marker annotation (no attributes): pair with `@ExcelProperty` to auto-write sequential numbers on export; pair with `@ExcelIgnore` to backfill physical Excel row numbers on import | `@Target(FIELD)` | — |

::: warning Important Notes
1. **1-Based Row Number Difference**:
   - **On Export** (`ExcelLineWriteHandler`): Skips header rows and writes sequential numbers starting from **`1`** (`1, 2, 3...`) for data rows.
   - **On Import** (`DefaultAnalysisEventListener`): Records the physical Excel row number. With the header on row 1 by default, the first data row is backfilled as **`2`**, matching the exact row number displayed on the left side of Excel.
2. **Field Type Requirement**: When backfilling row numbers on import, the listener checks `field.getType() == Long.class`. Therefore, the field **must be declared as the wrapper type `Long`** (do not use primitive `long` or `Integer`), and must be annotated with `@ExcelIgnore` so it does not occupy an Excel data column.
:::
