---
title: Nested Object Export
outline: [2, 3]
---

# Nested Object Export

In real-world applications, DTOs often contain nested objects, collections, or `Map` fields. `fast-excel-plus` provides two complementary annotations for exporting nested structures:

| Annotation | Use Case | Highlights |
| :--- | :--- | :--- |
| `@NestedProperty` | **Precisely extract** a single field value by path from nested objects, collections, or arrays | Supports `a.b.c`, collection indexing `[0]`, collection joining `[*]`, and `Map` key access |
| `@FlattenProperty` | **Automatically flatten** all fields of a nested object into multiple columns | No need to declare each field manually; supports unified prefix/suffix and recursive flattening |

---

## 1. Precise Path Extraction with `@NestedProperty`

Supports dot-separated paths, collection indexing, wildcard joining, and `Map` key lookup. Works with `NestedObjectConverter` (automatically registered by the framework during export, or can be specified explicitly):

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NestedPropertyExampleDTO {

    @ExcelProperty("Employee ID")
    private Long id;

    @ExcelProperty("Employee Name")
    private String name;

    // 1. Single-level nested object
    @ExcelProperty(value = "Department Name", converter = NestedObjectConverter.class)
    @NestedProperty("name")
    private Department department;

    @ExcelProperty(value = "Department Code", converter = NestedObjectConverter.class)
    @NestedProperty(value = "code", nullValue = "Unassigned")
    private Department department2;

    // 2. Multi-level nested object
    @ExcelProperty(value = "Direct Manager", converter = NestedObjectConverter.class)
    @NestedProperty(value = "leader.name", nullValue = "None")
    private Department department3;

    @ExcelProperty(value = "Manager Phone", converter = NestedObjectConverter.class)
    @NestedProperty(value = "leader.phone", nullValue = "-")
    private Department department4;

    // 3. Collection index and wildcard joining
    @ExcelProperty(value = "Primary Skill", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[0]", nullValue = "None")
    private List<String> mainSkill;

    @ExcelProperty(value = "All Skills", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[*]", separator = ",", maxJoinSize = 5)
    private List<String> allSkills;

    // 4. Map key access
    @ExcelProperty(value = "Work City", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[city]", nullValue = "-")
    private Map<String, Object> city;

    @ExcelProperty(value = "Join Year", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[joinYear]", nullValue = "-")
    private Map<String, Object> joinYear;
}
```

### `@NestedProperty` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `value` | Nested field path expression supporting object fields (`dept.name`), collection index (`depts[0].name`), collection join (`depts[*].name`), Map keys (`properties[key]` or `properties.key`), and array index (`tags[0]`) | `String` | Required |
| `nullValue` | Default display value when the nested object or target field value is `null` | `String` | `""` |
| `separator` | Separator used when joining all collection elements with `[*]` | `String` | `","` |
| `ignoreException` | Whether to ignore path access exceptions (`true` returns `nullValue`; `false` throws the exception) | `boolean` | `true` |
| `maxJoinSize` | Maximum number of elements to join when using `[*]`; `0` means unlimited | `int` | `0` |

---

## 2. Automatic Object Flattening with `@FlattenProperty`

Use `@FlattenProperty` when you want to expand all `@ExcelProperty`-annotated fields of a nested object directly into columns. Supports `prefix` / `suffix` to prevent header collisions across multiple fields, as well as `recursive = true` for multi-level flattening:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FlattenPropertyExampleDTO {

    @ExcelProperty("Employee ID")
    private Long id;

    @ExcelProperty("Employee Name")
    private String name;

    @ExcelProperty("Age")
    private Integer age;

    // Automatically flatten all @ExcelProperty fields of Department
    @FlattenProperty(prefix = "Dept-")
    @ExcelIgnore
    private Department department;

    // Automatically flatten parent department fields with a distinct prefix to avoid header conflicts
    @FlattenProperty(prefix = "Parent Dept-")
    @ExcelIgnore
    private Department parentDept;

    // Recursive flattening (also flattens the nested leader object inside department)
    @FlattenProperty(prefix = "Manager-", recursive = true, maxDepth = 2)
    @ExcelIgnore
    private Department managerDept;
}
```

Assuming `Department` has `@ExcelProperty("Code")` and `@ExcelProperty("Name")`, the exported headers will automatically expand to:

`Employee ID` | `Employee Name` | `Age` | `Dept-Code` | `Dept-Name` | `Parent Dept-Code` | `Parent Dept-Name` | ...

### `@FlattenProperty` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `prefix` | Header prefix for flattened fields to avoid naming conflicts across nested objects (e.g., `"Dept-"`) | `String` | `""` |
| `suffix` | Header suffix for flattened fields | `String` | `""` |
| `recursive` | Whether to recursively flatten fields inside the nested object that are also annotated with `@FlattenProperty` | `boolean` | `false` |
| `maxDepth` | Maximum recursion depth when `recursive = true` | `int` | `3` |
| `orderOffset` | Column order offset (positive shifts right, negative shifts left, `0` keeps original position) | `int` | `0` |
| `nullStrategy` | Strategy when the nested object is `null`: `EMPTY_STRING` (fill with empty string), `SKIP` (skip without filling), `CUSTOM` (use custom `nullValue`) | `FlattenProperty.NullStrategy` | `NullStrategy.EMPTY_STRING` |
| `nullValue` | Custom `null` display value, effective when `nullStrategy = NullStrategy.CUSTOM` | `String` | `""` |

---

## 3. Export Usage

Both `@NestedProperty` and `@FlattenProperty` are automatically recognized and handled by `ExcelExportEngine`, working out of the box in both declarative and programmatic exports.

### 1. Declarative Annotation (`@ExportExcel`)

```java
@GetMapping("/nested-property")
@ExportExcel(
    name = "Nested Property Example",
    sheets = @Sheet(sheetName = "Employee Info")
)
public List<NestedPropertyExampleDTO> nestedPropertyExport() {
    return testDataService.generateNestedPropertyExamples(10);
}

@GetMapping("/flatten-property")
@ExportExcel(
    name = "Flatten Property Example",
    sheets = @Sheet(sheetName = "Employee Info")
)
public List<FlattenPropertyExampleDTO> flattenPropertyExport() {
    return testDataService.generateFlattenPropertyExamples(10);
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

```java
// Programmatic export with @NestedProperty
FastExcelPlus.export(nestedList)
    .dataClass(NestedPropertyExampleDTO.class)
    .sheetName("Employee Info")
    .writeTo(outputStream);

// Programmatic export with @FlattenProperty
FastExcelPlus.export(flattenList)
    .dataClass(FlattenPropertyExampleDTO.class)
    .sheetName("Employee Info")
    .writeTo(outputStream);
```
