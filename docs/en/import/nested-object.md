---
title: Nested Object Import
outline: [2, 3]
---

# Nested Object Import

By combining `@NestedProperty` with `NestedObjectConverter`, `fast-excel-plus` automatically instantiates nested objects and populates their properties according to path expressions during Excel import. Single-level nesting, multi-level nesting, collections, and `Map` fields are all supported.

## Entity Definition Example

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NestedPropertyExampleDTO {

    @ExcelProperty("Employee ID")
    private Long id;

    @ExcelProperty("Employee Name")
    private String name;

    // Automatically creates a Department instance and populates its name field during import
    @ExcelProperty(value = "Department Name", converter = NestedObjectConverter.class)
    @NestedProperty("name")
    private Department department;

    @ExcelProperty(value = "Department Code", converter = NestedObjectConverter.class)
    @NestedProperty(value = "code", nullValue = "Unassigned")
    private Department department2;

    // Supports multi-level paths, automatically creating Department -> Leader instances
    @ExcelProperty(value = "Direct Manager", converter = NestedObjectConverter.class)
    @NestedProperty(value = "leader.name", nullValue = "None")
    private Department department3;

    // Supports restoring collections and Maps
    @ExcelProperty(value = "All Skills", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[*]", separator = ",")
    private List<String> allSkills;

    @ExcelProperty(value = "Work City", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[city]", nullValue = "-")
    private Map<String, Object> city;
}
```

## How to Import

When the target entity class contains fields annotated with `@NestedProperty`, both `ExcelImportEngine` and the `@ImportExcel` argument resolver **automatically detect and register `NestedObjectConverter`**—no manual registration is required.

### 1. Declarative Annotation (`@ImportExcel`)

Annotate your Controller method parameter with `@ImportExcel`:

```java
@PostMapping("/nested-property")
public Map<String, Object> nestedPropertyImport(@ImportExcel List<NestedPropertyExampleDTO> data) {
    Map<String, Object> result = new HashMap<>();
    result.put("success", true);
    result.put("count", data.size());
    result.put("data", data);
    return result;
}
```

### 2. Programmatic Import (`FastExcelPlus.read()`)

In non-web environments, scheduled tasks, or service layers, `FastExcelPlus.read(...)` also automatically detects `@NestedProperty` and assembles nested objects:

```java
// Read directly and return the data list
List<NestedPropertyExampleDTO> list = FastExcelPlus.read(inputStream, NestedPropertyExampleDTO.class)
    .doRead();

// Or retrieve JSR-303 validation errors alongside the data
ImportResult<NestedPropertyExampleDTO> result = FastExcelPlus.read(inputStream, NestedPropertyExampleDTO.class)
    .doReadWithResult();
List<NestedPropertyExampleDTO> data = result.getData();
```

## `@NestedProperty` Import-Related Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `value` | Target nested property path expression (e.g., `"name"`, `"leader.name"`, `"[0]"`, `"[*]"`, `"[city]"`). Objects are instantiated and populated level by level during import | `String` | Required |
| `nullValue` | Placeholder for null values; used alongside null-handling logic when the cell is empty or matches the placeholder | `String` | `""` |
| `separator` | Collection delimiter; when the path contains `[*]`, splits the cell string into collection elements using this delimiter | `String` | `","` |
| `ignoreException` | Whether to ignore exceptions during path resolution or property assignment (`true` ignores and continues; `false` throws) | `boolean` | `true` |
| `maxJoinSize` | Primarily used on export to limit the number of joined elements (`0` means unlimited) | `int` | `0` |

::: tip Notes
- Nested object classes (such as `Department` and `Leader`) must provide a **no-arg constructor** so the framework can instantiate them via reflection.
- The converter automatically handles common primitive and standard types (`String`, `Integer`, `Long`, `Double`, `Boolean`, `BigDecimal`, etc.).
:::
