---
title: 多 Sheet 导出
outline: [2, 3]
---

# 📑 多 Sheet 导出

导出多个 Sheet 时，在 `@ExportExcel(sheets = { ... })` 中配置多个 `@Sheet`，方法返回值类型为 `List<List<?>>`，外层列表的每个元素按顺序对应一个 Sheet 的数据。

## 基本用法

```java
@GetMapping("/multi-sheet")
@ExportExcel(
    name = "综合报表",
    sheets = {
        @Sheet(sheetName = "用户信息", clazz = UserDTO.class),
        @Sheet(sheetName = "订单信息", clazz = OrderDTO.class)
    }
)
public List<List<?>> multiSheetExport(
    @RequestParam(defaultValue = "10") int userCount,
    @RequestParam(defaultValue = "20") int orderCount
) {
    List<UserDTO> users = testDataService.generateUsers(userCount);
    List<OrderDTO> orders = testDataService.generateOrders(orderCount);
    return Arrays.asList(users, orders);
}
```

## 多 Sheet 空数据导出

当部分或全部 Sheet 的数据为空时，只要在对应的 `@Sheet` 上配置了 `clazz`，空 Sheet 依然会正确生成完整表头：

```java
@GetMapping("/multi-sheet-empty")
@ExportExcel(
    name = "综合报表-空数据",
    sheets = {
        @Sheet(sheetName = "用户信息", clazz = UserDTO.class),
        @Sheet(sheetName = "订单信息", clazz = OrderDTO.class)
    }
)
public List<List<?>> multiSheetEmptyExport() {
    return Arrays.asList(
        Collections.emptyList(), // 空用户数据，保留表头
        Collections.emptyList()  // 空订单数据，保留表头
    );
}
```

## 为不同 Sheet 单独配置行为

每个 `@Sheet` 可以独立控制导出字段、自动合并、只导出注解字段以及数据验证行范围，优先级高于 `@ExportExcel` 全局配置：

```java
@GetMapping("/multi-sheet-custom")
@ExportExcel(
    name = "部门综合报表",
    sheets = {
        @Sheet(
            sheetNo = 0,
            sheetName = "员工信息",
            clazz = EmployeeDTO.class,
            autoMerge = true,
            excludes = {"remark"}
        ),
        @Sheet(
            sheetNo = 1,
            sheetName = "数据验证模板",
            clazz = DataValidationDTO.class,
            onlyExcelProperty = true,
            validationStartRow = 1,
            validationEndRow = 1000
        )
    }
)
public List<List<?>> customMultiSheet() {
    return Arrays.asList(
        testDataService.generateEmployees(20),
        testDataService.generateDataValidationData(10)
    );
}
```

## `@Sheet` 注解参数

完整 `@ExportExcel` 全局参数请参考 [基本导出](/export/basic-export)。以下为多 Sheet 场景下常用的 `@Sheet` 属性一览：

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `sheetNo` | Sheet 索引（从 0 开始，`-1` 表示按声明顺序自动分配） | `int` | `-1` |
| `sheetName` | Sheet 名称 | `String` | 必填 |
| `clazz` | 数据实体类型（空数据导出表头时必填） | `Class<?>` | `Void.class` |
| `includes` | 当前 Sheet 包含导出的字段名数组 | `String[]` | `{}` |
| `excludes` | 当前 Sheet 排除导出的字段名数组 | `String[]` | `{}` |
| `headGenerateClass` | 当前 Sheet 自定义表头生成器 | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `onlyExcelProperty` | 当前 Sheet 是否只导出标注了 `@ExcelProperty` 的字段 | `boolean` | `false` |
| `autoMerge` | 当前 Sheet 是否自动合并标注了 `@ExcelMerge` 的相同值单元格 | `boolean` | `false` |
| `validationStartRow` | 数据验证起始行（从 0 开始，`-1` 表示使用默认首行数据） | `int` | `-1` |
| `validationEndRow` | 数据验证结束行（从 0 开始，`-1` 表示使用默认末行） | `int` | `-1` |

::: tip 进阶用法
如果需要导出主从表结构并自动生成跨 Sheet 超链接，请查看 [多 Sheet 关联导出](/advanced/multi-sheet-linked)。
:::
