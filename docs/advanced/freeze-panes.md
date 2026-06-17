# 冻结窗格

支持冻结指定行和列，方便查看大表格数据。

## 基本使用

```java
@GetMapping("/export-freeze")
@ExportExcel(
    name = "大数据报表",
    sheets = @Sheet(
        sheetName = "数据",
        freezeRow = 2,  // 冻结前2行
        freezeCol = 1   // 冻结第1列
    )
)
public List<LargeDataDTO> exportWithFreeze() {
    return largeDataService.findAll();
}
```

::: tip 说明
冻结窗格可以让用户在滚动时始终看到表头和关键列。
:::

