---
title: 合并单元格
outline: [2, 3]
---

# 合并单元格

`@ExcelMerge` 用于标记导出时需要自动纵向合并相同值的列，支持通过 `dependOn` 声明级联依赖关系（如部门 → 姓名 → 职位），适用于分组明细报表展示。

## 实体类配置

```java
@Data
public class EmployeeDTO {

    @ExcelProperty(value = "部门", index = 0)
    @ExcelMerge  // 标记需要合并的字段
    private String department;

    @ExcelProperty(value = "姓名", index = 1)
    @ExcelMerge(dependOn = "department")  // 依赖部门列：只有部门相同时才合并姓名
    private String name;

    @ExcelProperty(value = "职位", index = 2)
    @ExcelMerge(dependOn = "name")  // 依赖姓名列：只有姓名相同时才合并职位
    private String position;

    @ExcelProperty(value = "工资", index = 3)
    private BigDecimal salary;

    @ExcelProperty(value = "入职日期", index = 4)
    private String joinDate;
}
```

### 导出效果示意

| 部门 | 姓名 | 职位 | 工资 |
| :--- | :--- | :--- | :--- |
| 技术部 | 张三 | Java 工程师 | 15000 |
| *(合并)* | *(合并)* | 前端工程师 | 12000 |
| *(合并)* | 李四 | Python 工程师 | 14000 |
| 市场部 | 王五 | 市场专员 | 8000 |

## 导出调用方式

除了在实体字段上标注 `@ExcelMerge`，还需要开启合并开关（`autoMerge = true`）。

### 1. 声明式注解（`@ExportExcel` / `@Sheet`）

可以在 `@Sheet` 级别（推荐，仅作用于当前 Sheet）或 `@ExportExcel` 全局级别开启 `autoMerge = true`：

```java
@GetMapping("/merge")
@ExportExcel(
    name = "部门员工列表",
    sheets = @Sheet(
        sheetName = "员工信息",
        autoMerge = true  // Sheet 级别启用自动合并
    )
)
public List<EmployeeDTO> mergeExport() {
    return testDataService.generateEmployees(20);
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

在编程式导出中，可通过 `.sheetAutoMerge(true)`（当前 Sheet 级别）或 `.autoMerge(true)`（全局级别）开启：

```java
// 单 Sheet 编程式合并
FastExcelPlus.export(employees)
    .dataClass(EmployeeDTO.class)
    .sheetName("员工信息")
    .sheetAutoMerge(true)
    .writeTo(outputStream);

// 多 Sheet 按需开启合并
FastExcelPlus.export()
    .sheet("员工信息", EmployeeDTO.class, employees).sheetAutoMerge(true)
    .sheet("汇总数据", SummaryDTO.class, summaries)
    .writeTo(outputStream);
```

## `@ExcelMerge` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `enabled` | 是否启用当前字段的单元格合并，设为 `false` 可临时禁用 | `boolean` | `true` |
| `dependOn` | 依赖的字段名称数组；仅当所有依赖字段在相邻行的值均相同时，当前字段才合并 | `String[]` | `{}` |

## 合并开关配置

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `@ExportExcel(autoMerge)` | 全局开启所有 Sheet 的自动合并单元格 | `boolean` | `false` |
| `@Sheet(autoMerge)` | 当前 Sheet 开启自动合并单元格（优先级高于 `@ExportExcel`） | `boolean` | `false` |
| `FastExcelPlusBuilder.autoMerge(boolean)` | 编程式全局开启自动合并 | `boolean` | `false` |
| `FastExcelPlusBuilder.sheetAutoMerge(boolean)` | 编程式为当前 Sheet 开启自动合并 | `boolean` | `false` |

::: warning 注意事项
自动合并仅对**相邻且值相同**的单元格生效。建议在查询导出数据时按合并字段顺序进行排序（如 SQL `ORDER BY department, name`），避免相同分组被拆散导致未合并。
:::
