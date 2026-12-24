---
title: 导入模板生成器
outline: [2, 3]
---

# 🧩 导入模板生成器

`ExcelTemplateGenerator`（位于 `io.gitee.template` 包）可根据实体类的 `@ExcelProperty` 注解自动生成标准化 Excel 导入模板，支持**仅表头的空白模板（`sampleRows = 0`）**以及**智能填充示例数据的演示模板（`sampleRows > 0`）**，并自动应用自适应列宽策略（`LongestMatchColumnWidthStyleStrategy`）。

## 一、生成到本地文件

参考 `TemplateGeneratorTest`：

```java
// 1. 生成空白模板（仅包含表头，sampleRows = 0）
ExcelTemplateGenerator.generateTemplate(
    "/tmp/user_import_template_empty.xlsx",
    UserImportTemplate.class,
    0,
    "User Import Template"
);

// 2. 生成带 3 行智能示例数据的模板
ExcelTemplateGenerator.generateTemplate(
    "/tmp/user_import_template_with_samples.xlsx",
    UserImportTemplate.class,
    3,
    "User Import Template"
);
```

## 二、在 Controller 中直接下载模板

结合 `HttpServletResponse` 直接输出到响应流，前端可通过 `sampleRows` 参数切换下载“空白模板”或“带示例模板”（参考 `AdvancedExportController.downloadTemplate`）：

```java
@GetMapping("/template")
public void downloadTemplate(
        @RequestParam(defaultValue = "0") int sampleRows,
        HttpServletResponse response) throws IOException {
    response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    response.setCharacterEncoding("utf-8");
    String fileName = URLEncoder.encode("员工导入模板", "UTF-8").replaceAll("\\+", "%20");
    response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");

    ExcelTemplateGenerator.generateTemplate(
        response.getOutputStream(),
        DataValidationDTO.class,
        sampleRows,
        "员工信息"
    );
}
```

## 三、仅生成示例数据列表

如果只需要先生成示例对象列表，再结合 `@ExportExcel` 或自定义 `WriteHandler` 导出，可直接调用 `generateSampleData(...)`：

```java
List<UserDTO> sampleList = ExcelTemplateGenerator.generateSampleData(UserDTO.class, 5);
```

## 四、智能示例数据生成规则

`ExcelTemplateGenerator` 仅对标注了 `@ExcelProperty` 的字段生成示例值，并根据字段类型和字段名关键词自动推断合理格式：

| 字段类型 | 字段名关键词（不区分大小写） | 生成示例 |
| :--- | :--- | :--- |
| `String` | `name` / `email` / `phone` / `address` / `id` / `code` / 其他 | `Sample Name 1`、`user1@example.com`、`138xxxxxxxx`、`Sample Address 1`、`ID0001`、`CODE0001`、`Sample Text 1` |
| `Integer` / `int` | `age` / `quantity` 或 `count` / `year` / 其他 | `20`–`69`、`1`–`100`、`2020`–`2024`、`(rowIndex + 1) * 10` |
| `Long` / `long` | 任意 | `(rowIndex + 1) * 1000L` |
| `Double` / `double` | `rate` 或 `percent` / 其他 | `50.0`–`100.0`、`100.0`–`1000.0` |
| `Float` / `float` | 任意 | `10.0f`–`100.0f` |
| `BigDecimal` | `price` / `amount` / `salary` / 其他 | `1000`–`9999`、`100`–`999` |
| `Boolean` / `boolean` | 任意 | 随机 `true` / `false` |
| `Date` / `LocalDate` / `LocalDateTime` | 任意 | 当前时间或近 365 天内的随机过去日期 |
| `List` | 任意 | 空列表 `new ArrayList<>()` |

::: warning 注意事项
实体类必须提供**无参构造方法**（支持私有构造），否则反射实例化示例数据时无法生成示例行。
:::

## `ExcelTemplateGenerator` 方法参数

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `generateTemplate(String outputPath, Class<T> dataClass, int sampleRows, String sheetName)` | 将模板写入指定文件路径；`sampleRows = 0` 时仅导出表头，`sheetName` 为 `null` 时使用默认 Sheet 名 | `void` | — |
| `generateTemplate(File outputFile, Class<T> dataClass, int sampleRows, String sheetName)` | 将模板写入指定 `File` 对象 | `void` | — |
| `generateTemplate(OutputStream outputStream, Class<T> dataClass, int sampleRows, String sheetName)` | 将模板写入任意输出流（如 `HttpServletResponse.getOutputStream()`） | `void` | — |
| `generateSampleData(Class<T> dataClass, int rowCount)` | 按字段类型与命名规则生成指定行数的示例数据列表（`rowCount <= 0` 返回空列表） | `List<T>` | — |
