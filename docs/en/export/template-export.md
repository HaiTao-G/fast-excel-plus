---
title: Template Export & Fill
outline: [2, 3]
---

# 📋 Template Export & Fill

When an exported report requires complex fixed headers, merged layouts, headers/footers, or preset formulas, you can prepare an `.xlsx` template file in advance and export using either **Template Append Mode (`fill = false`)** or **Template Fill Mode (`fill = true`)**.

## 1. Template Path Configuration

By default, templates are stored under `src/main/resources/excel/`. You can customize the root template directory in `application.yml`:

```yaml
excel:
  template-path: templates/excel
```

## 2. Template Fill Mode (`fill = true`)

Use `{.fieldName}` as list fill placeholders in your template Excel file (such as `{.username}`, `{.email}`, `{.amount}`), specify `template` in `@ExportExcel`, and set `fill = true`:

```java
@GetMapping("/export-template")
@ExportExcel(
    name = "UserReport",
    template = "user-template.xlsx",
    fill = true,
    sheets = @Sheet(sheetNo = 0, sheetName = "User Info")
)
public List<UserDTO> exportWithTemplate() {
    return userService.findAll();
}
```

## 3. Template Append Mode (`fill = false`)

If the template only contains preset headers and styles and you want to append data rows directly below the template by column, simply keep the default `fill = false`:

```java
@GetMapping("/export-with-header-template")
@ExportExcel(
    name = "UserList",
    template = "header-template.xlsx",
    sheets = @Sheet(sheetNo = 0, sheetName = "User Info")
)
public List<UserDTO> exportWithHeaderTemplate() {
    return userService.findAll();
}
```

## 4. Programmatic Template Fill

In service layers or background jobs, use `FastExcelPlus.fill(...)` to fill a template directly and write to any file or stream. You can also temporarily override the template directory:

```java
FastExcelPlus.fill(userList)
    .template("user-template.xlsx")
    .templatePath("templates/excel") // Optional; defaults to global excel.template-path
    .sheetNo(0)
    .writeToFile("/tmp/filled-report.xlsx");
```

## Template Export Parameters

### Declarative `@ExportExcel` / `@Sheet`

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `template` | `@ExportExcel` attribute: template file path (relative to `excel.template-path`) | `String` | `""` |
| `fill` | `@ExportExcel` attribute: `true` for placeholder fill mode; `false` for template append mode | `boolean` | `false` |
| `inMemory` | `@ExportExcel` attribute: whether to enable in-memory mode (recommended to set `true` for complex templates with formulas/comments) | `boolean` | `false` |
| `sheetNo` | `@Sheet` attribute: target sheet index (0-based; recommended to specify explicitly for multi-sheet templates) | `int` | `-1` |

### Programmatic `FastExcelPlus.fill(...)`

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.fill(List<?> data)` | Creates a template fill builder (automatically sets `fill = true`) | `FastExcelPlusBuilder` | Required |
| `template(String template)` | Specifies the template filename or relative path | `String` | `""` |
| `templatePath(String templatePath)` | Temporarily overrides the global `excel.template-path` directory | `String` | Global config |
| `sheetNo(int sheetNo)` | Specifies the target sheet index to fill | `int` | `-1` |
| `inMemory(boolean inMemory)` | Whether to enable in-memory mode | `boolean` | `false` |

::: warning Notes
- Template paths use standard classpath separators (`/`). If the template file does not exist, an `ExcelException` is thrown.
- For multi-sheet template exports, it is recommended to explicitly specify the target sheet index via `@Sheet(sheetNo = 0)` or `.sheetNo(0)`.
:::

::: tip Need to generate blank or sample-data import templates?
If you want to generate **data import templates** for users to download (with auto-generated headers and smart sample data), see [Import Template Generator](/en/import/template-generator).
:::
