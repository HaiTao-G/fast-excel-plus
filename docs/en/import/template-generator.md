---
title: Import Template Generator
outline: [2, 3]
---

# 🧩 Import Template Generator

`ExcelTemplateGenerator` (in the `io.gitee.template` package) automatically generates standardized Excel import templates based on `@ExcelProperty` annotations on your entity class. It supports both **header-only blank templates (`sampleRows = 0`)** and **demo templates populated with smart sample data (`sampleRows > 0`)**, while automatically applying an adaptive column-width strategy (`LongestMatchColumnWidthStyleStrategy`).

## 1. Generate to a Local File

See `TemplateGeneratorTest`:

```java
// 1. Generate a blank template (headers only, sampleRows = 0)
ExcelTemplateGenerator.generateTemplate(
    "/tmp/user_import_template_empty.xlsx",
    UserImportTemplate.class,
    0,
    "User Import Template"
);

// 2. Generate a template with 3 rows of smart sample data
ExcelTemplateGenerator.generateTemplate(
    "/tmp/user_import_template_with_samples.xlsx",
    UserImportTemplate.class,
    3,
    "User Import Template"
);
```

## 2. Download Directly in a Controller

Write directly to `HttpServletResponse`'s output stream so the frontend can switch between a blank template and a sample-filled template via the `sampleRows` parameter (see `AdvancedExportController.downloadTemplate`):

```java
@GetMapping("/template")
public void downloadTemplate(
        @RequestParam(defaultValue = "0") int sampleRows,
        HttpServletResponse response) throws IOException {
    response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    response.setCharacterEncoding("utf-8");
    String fileName = URLEncoder.encode("Employee Import Template", "UTF-8").replaceAll("\\+", "%20");
    response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");

    ExcelTemplateGenerator.generateTemplate(
        response.getOutputStream(),
        DataValidationDTO.class,
        sampleRows,
        "Employee Info"
    );
}
```

## 3. Generate Sample Data List Only

If you only need to generate a list of sample objects first—for example, to export with `@ExportExcel` or a custom `WriteHandler`—call `generateSampleData(...)` directly:

```java
List<UserDTO> sampleList = ExcelTemplateGenerator.generateSampleData(UserDTO.class, 5);
```

## 4. Smart Sample Data Generation Rules

`ExcelTemplateGenerator` generates sample values only for fields annotated with `@ExcelProperty`, automatically inferring sensible formats based on field types and field name keywords:

| Field Type | Field Name Keyword (Case-Insensitive) | Generated Sample |
| :--- | :--- | :--- |
| `String` | `name` / `email` / `phone` / `address` / `id` / `code` / other | `Sample Name 1`, `user1@example.com`, `138xxxxxxxx`, `Sample Address 1`, `ID0001`, `CODE0001`, `Sample Text 1` |
| `Integer` / `int` | `age` / `quantity` or `count` / `year` / other | `20`–`69`, `1`–`100`, `2020`–`2024`, `(rowIndex + 1) * 10` |
| `Long` / `long` | Any | `(rowIndex + 1) * 1000L` |
| `Double` / `double` | `rate` or `percent` / other | `50.0`–`100.0`, `100.0`–`1000.0` |
| `Float` / `float` | Any | `10.0f`–`100.0f` |
| `BigDecimal` | `price` / `amount` / `salary` / other | `1000`–`9999`, `100`–`999` |
| `Boolean` / `boolean` | Any | Random `true` / `false` |
| `Date` / `LocalDate` / `LocalDateTime` | Any | Current time or a random past date within the last 365 days |
| `List` | Any | Empty list `new ArrayList<>()` |

::: warning Note
The entity class must provide a **no-arg constructor** (private constructors are supported); otherwise sample rows cannot be instantiated via reflection.
:::

## `ExcelTemplateGenerator` Method Parameters

| API | Description | Return Type | Default |
| :--- | :--- | :--- | :--- |
| `generateTemplate(String outputPath, Class<T> dataClass, int sampleRows, String sheetName)` | Writes the template to the specified file path; exports headers only when `sampleRows = 0`, and uses the default sheet name when `sheetName` is `null` | `void` | — |
| `generateTemplate(File outputFile, Class<T> dataClass, int sampleRows, String sheetName)` | Writes the template to the specified `File` object | `void` | — |
| `generateTemplate(OutputStream outputStream, Class<T> dataClass, int sampleRows, String sheetName)` | Writes the template to any output stream (e.g., `HttpServletResponse.getOutputStream()`) | `void` | — |
| `generateSampleData(Class<T> dataClass, int rowCount)` | Generates a list of sample data rows based on field types and naming rules (returns an empty list when `rowCount <= 0`) | `List<T>` | — |
