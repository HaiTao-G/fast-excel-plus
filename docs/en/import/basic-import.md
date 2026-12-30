---
title: Basic Import
outline: [2, 3]
---

# 📥 Basic Import

Annotate a `List<T>` parameter in a Spring MVC Controller method with `@ImportExcel` to automatically parse uploaded Excel files and perform Jakarta / JSR-380 data validation. In non-web scenarios, you can also use `FastExcelPlus.read(...)` for programmatic imports.

## Quick Start

### 1. Define the Entity Class

Define your import model using FastExcel's `@ExcelProperty` together with Jakarta Validation annotations (see `UserDTO`):

```java
@Data
public class UserDTO {

    @ExcelLine // Optional: automatically populates the row number in Excel
    @ExcelIgnore
    private Long lineNum;

    @ExcelProperty(value = "User ID", index = 0)
    @NotNull(message = "User ID cannot be null")
    private Long id;

    @ExcelProperty(value = "Username", index = 1)
    @NotBlank(message = "Username cannot be blank")
    @Size(min = 2, max = 20, message = "Username length must be between 2 and 20")
    private String username;

    @ExcelProperty(value = "Email", index = 2)
    @Email(message = "Invalid email format")
    private String email;

    @ExcelProperty(value = "Created At", index = 3)
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @ExcelProperty(value = "Age", index = 4)
    private Integer age;

    @ExcelProperty(value = "Status", index = 5)
    private String status;
}
```

::: tip About `@ExcelLine`
To automatically populate row numbers during import or export, see [Automatic Row Numbers](/en/advanced/row-number).
:::

### 2. Receive Imported Data in a Controller

#### Minimal Import

```java
@PostMapping("/simple")
public ResponseEntity<?> simpleImport(@ImportExcel List<UserDTO> users) {
    Map<String, Object> result = new HashMap<>();
    result.put("success", true);
    result.put("message", "Import succeeded");
    result.put("count", users.size());
    result.put("data", users);
    return ResponseEntity.ok(result);
}
```

#### Import with Data Validation

Rows that fail validation are collected into the request attribute `excelErrors` (or an adjacent `BindingResult`), while `users` contains only the rows that passed validation:

```java
@PostMapping("/validate")
public ResponseEntity<?> importWithValidation(
        @ImportExcel List<UserDTO> users,
        @RequestAttribute(name = "excelErrors", required = false) List<ErrorMessage> excelErrors
) {
    Map<String, Object> result = new HashMap<>();
    if (!CollectionUtils.isEmpty(excelErrors)) {
        List<String> errors = excelErrors.stream()
                .flatMap(em -> em.getErrorMessages().stream()
                        .map(msg -> "Row " + em.getLineNum() + ": " + msg))
                .collect(Collectors.toList());
        result.put("success", false);
        result.put("errors", errors);
        result.put("validCount", users.size());
        result.put("errorCount", excelErrors.size());
        return ResponseEntity.badRequest().body(result);
    }

    result.put("success", true);
    result.put("count", users.size());
    result.put("data", users);
    return ResponseEntity.ok(result);
}
```

#### Skip Empty Rows and Customize the Upload Field Name

```java
// Skip empty rows
@PostMapping("/skip-empty")
public ResponseEntity<?> importSkipEmpty(
        @ImportExcel(ignoreEmptyRow = true) List<UserDTO> users) {
    return ResponseEntity.ok(users);
}

// Customize the MultipartFile form field name (defaults to "file")
@PostMapping("/custom-field")
public ResponseEntity<?> importCustomField(
        @ImportExcel(fileName = "excelFile") List<UserDTO> users) {
    return ResponseEntity.ok(users);
}
```

## `@ImportExcel` Annotation Parameters

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `fileName` | Frontend form upload field name (`MultipartFile` parameter name) | `String` | `"file"` |
| `readListener` | Custom read listener class (e.g., `CrossFieldValidationListener.class` to enable cross-field validation) | `Class<? extends ListAnalysisEventListener<?>>` | `DefaultAnalysisEventListener.class` |
| `ignoreEmptyRow` | Whether to skip empty rows | `boolean` | `false` |
| `imageReadMode` | Image read mode enum: `AUTO` (auto-detect, prefers `DRAWING`), `DRAWING` (read actual embedded images), `BASE64` (read Base64 text in cells) | `ImportExcel.ImageReadMode` | `ImageReadMode.AUTO` |

## Programmatic Import Equivalent

In service layers, scheduled jobs, message queues, or other contexts without an HTTP request, use `FastExcelPlus.read(...)` to perform the same import and validation:

```java
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .sheetNo(0)
    .ignoreEmptyRow(true)
    .doReadWithResult();

List<UserDTO> validList = result.getData();
List<ErrorMessage> errors = result.getErrors();
```

::: tip Related Documentation
- Need to generate blank or sample-filled import templates for users? See [Import Template Generator](/en/import/template-generator)
- Need to import embedded images from cells? See [Image Import](/en/import/image-import)
- Need to validate field dependencies, comparisons, or unique combinations? See [Cross-Field Validation](/en/import/cross-field-validation)
- Need import progress tracking and fine-grained error handling? See [Import Progress & Error Handling](/en/import/progress-and-errors)
:::
