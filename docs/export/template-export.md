# 模板导出

使用预定义的 Excel 模板进行导出。

## 基本用法

```java
@GetMapping("/export-template")
@ExportExcel(
    name = "用户报表",
    template = "user-template.xlsx",  // 模板文件
    sheets = @Sheet(sheetName = "用户信息")
)
public List<UserDTO> exportWithTemplate() {
    return userService.findAll();
}
```

::: tip 模板文件位置
模板文件放在 `src/main/resources/excel/` 目录下。
:::

