# 模板导出与填充

当导出报表具有复杂的固定表头、合并布局、页眉页脚或预设公式时，可以提前制作 `.xlsx` 模板文件，通过**模板写入**或**模板填充（`fill = true`）**模式导出。

## 一、模板路径配置

默认模板存放于 `src/main/resources/excel/` 目录下，可通过 `application.yml` 自定义根目录：

```yaml
excel:
  template-path: templates/excel
```

## 二、模板填充模式（`fill = true`）

在模板 Excel 中使用 `{.字段名}` 作为列表填充占位符（如 `{.username}`、`{.email}`、`{.amount}`），在 `@ExportExcel` 中设置 `template` 和 `fill = true`：

```java
@GetMapping("/export-template")
@ExportExcel(
    name = "用户报表",
    template = "user-template.xlsx",
    fill = true,
    sheets = @Sheet(sheetName = "用户信息")
)
public List<UserDTO> exportWithTemplate() {
    return userService.findAll();
}
```

## 三、模板追加写入模式（`fill = false`）

如果模板只包含预设表头和样式，希望直接在模板下方按列追加写入数据，保持默认 `fill = false` 即可：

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

在 Service 层或后台任务中，可通过 `FastExcelPlus.fill(...)` 直接填充模板并输出到任意流或文件，还支持临时覆盖模板目录：

```java
FastExcelPlus.fill(userList)
    .template("user-template.xlsx")
    .templatePath("templates/excel") // 可选，不设则使用全局 excel.template-path
    .writeToFile("/tmp/filled-report.xlsx");
```

::: warning 注意事项
- 模板路径使用标准 classpath 路径（`/` 分隔），若模板文件不存在会抛出 `ExcelException`。
- 多 Sheet 模板导出时，建议在 `@Sheet(sheetNo = 0)` / `.sheetNo(0)` 中显式指定目标 Sheet 索引。
:::
