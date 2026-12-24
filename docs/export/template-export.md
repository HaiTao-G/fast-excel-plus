---
title: 模板导出与填充
outline: [2, 3]
---

# 📋 模板导出与填充

当导出报表具有复杂的固定表头、合并布局、页眉页脚或预设公式时，可以提前制作 `.xlsx` 模板文件，通过**模板追加写入（`fill = false`）**或**模板填充（`fill = true`）**模式导出。

## 一、模板路径配置

默认模板存放于 `src/main/resources/excel/` 目录下，可通过 `application.yml` 自定义模板根目录：

```yaml
excel:
  template-path: templates/excel
```

## 二、模板填充模式（`fill = true`）

在模板 Excel 中使用 `{.字段名}` 作为列表填充占位符（如 `{.username}`、`{.email}`、`{.amount}`），在 `@ExportExcel` 中指定 `template` 并设置 `fill = true`：

```java
@GetMapping("/export-template")
@ExportExcel(
    name = "用户报表",
    template = "user-template.xlsx",
    fill = true,
    sheets = @Sheet(sheetNo = 0, sheetName = "用户信息")
)
public List<UserDTO> exportWithTemplate() {
    return userService.findAll();
}
```

## 三、模板追加写入模式（`fill = false`）

如果模板仅包含预设表头和样式，希望直接在模板下方按列追加写入数据，保持默认 `fill = false` 即可：

```java
@GetMapping("/export-with-header-template")
@ExportExcel(
    name = "用户列表",
    template = "header-template.xlsx",
    sheets = @Sheet(sheetNo = 0, sheetName = "用户信息")
)
public List<UserDTO> exportWithHeaderTemplate() {
    return userService.findAll();
}
```

## 四、编程式模板填充

在 Service 层或后台任务中，可通过 `FastExcelPlus.fill(...)` 直接填充模板并输出到任意文件或流，还支持临时覆盖模板目录：

```java
FastExcelPlus.fill(userList)
    .template("user-template.xlsx")
    .templatePath("templates/excel") // 可选，不设则使用全局 excel.template-path
    .sheetNo(0)
    .writeToFile("/tmp/filled-report.xlsx");
```

## 模板导出相关参数

### 声明式 `@ExportExcel` / `@Sheet`

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `template` | `@ExportExcel` 属性：模板文件路径（相对于 `excel.template-path`） | `String` | `""` |
| `fill` | `@ExportExcel` 属性：`true` 为占位符填充模式，`false` 为模板追加写入模式 | `boolean` | `false` |
| `inMemory` | `@ExportExcel` 属性：是否启用内存模式（复杂模板含公式/批注时建议设为 `true`） | `boolean` | `false` |
| `sheetNo` | `@Sheet` 属性：目标 Sheet 索引（从 0 开始，多 Sheet 模板建议显式指定） | `int` | `-1` |

### 编程式 `FastExcelPlus.fill(...)`

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.fill(List<?> data)` | 创建模板填充构建器（自动设置 `fill = true`） | `FastExcelPlusBuilder` | 必填 |
| `template(String template)` | 指定模板文件名或相对路径 | `String` | `""` |
| `templatePath(String templatePath)` | 临时覆盖全局 `excel.template-path` 目录 | `String` | 全局配置 |
| `sheetNo(int sheetNo)` | 指定填充的目标 Sheet 索引 | `int` | `-1` |
| `inMemory(boolean inMemory)` | 是否启用内存模式 | `boolean` | `false` |

::: warning 注意事项
- 模板路径使用标准 classpath 路径（`/` 分隔），若模板文件不存在会抛出 `ExcelException`。
- 多 Sheet 模板导出时，建议在 `@Sheet(sheetNo = 0)` 或 `.sheetNo(0)` 中显式指定目标 Sheet 索引。
:::

::: tip 需要生成空白或带示例数据的导入模板？
如果是面向用户下载的**数据导入模板**（自动生成表头 + 智能示例数据），请查看 [导入模板生成器](/import/template-generator)。
:::
