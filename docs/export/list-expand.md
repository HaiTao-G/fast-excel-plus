---
title: List 展开导出
outline: [2, 3]
---

# List 展开导出

`@FlattenList` 用于将实体中的 `List` 集合属性自动展开为多行，并默认合并同一主对象下非 `List` 字段的单元格，适用于订单与订单明细、学生与课程/奖项等一对多导出场景。

## 基本用法（单 List 展开）

可以与 `@FlattenProperty` 组合使用，将主表普通字段、嵌套对象字段和明细列表统一展开导出：

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FlattenListOrderDTO {

    @ExcelProperty("订单号")
    private String orderNo;

    @ExcelProperty("下单时间")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime orderTime;

    @ExcelProperty("订单状态")
    private String status;

    // 自动展开客户信息
    @FlattenProperty(prefix = "客户-")
    private Customer customer;

    // 自动展开订单明细并合并非 List 字段单元格
    @FlattenList(prefix = "商品-")
    private List<OrderItem> items;
}
```

导出效果示意：

| 订单号 | 下单时间 | 订单状态 | 客户-姓名 | 商品-名称 | 商品-数量 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| ORDER001 | 2025-11-17 10:00:00 | 已完成 | 张三 | 商品A | 2 |
| *(合并)* | *(合并)* | *(合并)* | *(合并)* | 商品B | 1 |
| *(合并)* | *(合并)* | *(合并)* | *(合并)* | 商品C | 3 |

## 多 List 展开示例

当一个实体包含多个 `@FlattenList` 字段时（例如学生同时拥有多个课程和多个奖项），框架会根据 `multiListStrategy` 自动对齐展开：

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FlattenListStudentDTO {

    @ExcelProperty("学生姓名")
    private String name;

    @ExcelProperty("学号")
    private String studentNo;

    @ExcelProperty("班级")
    private String className;

    // 多个 List 默认采用 MAX_LENGTH 策略，短的列表自动补空
    @FlattenList(prefix = "课程-")
    private List<Course> courses;

    @FlattenList(prefix = "奖项-")
    private List<Award> awards;
}
```

## 导出调用方式

`ExcelExportEngine` 会自动检测实体类中的 `@FlattenList` 注解，**声明式 `@ExportExcel` 与编程式 `FastExcelPlus.export()` 均直接支持**，无需手动编写展开或合并单元格代码。

### 1. 声明式注解（`@ExportExcel`）

```java
@GetMapping("/flatten-list-order")
@ExportExcel(
    name = "订单明细列表",
    sheets = @Sheet(sheetName = "订单明细")
)
public List<FlattenListOrderDTO> flattenListOrderExport() {
    return testDataService.generateFlattenListOrders(5);
}

@GetMapping("/flatten-list-student")
@ExportExcel(
    name = "学生课程奖项列表",
    sheets = @Sheet(sheetName = "学生信息")
)
public List<FlattenListStudentDTO> flattenListStudentExport() {
    return testDataService.generateFlattenListStudents(5);
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

```java
FastExcelPlus.export(orders)
    .dataClass(FlattenListOrderDTO.class)
    .sheetName("订单明细")
    .writeTo(outputStream);
```

## `@FlattenList` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `prefix` | 展开后的字段表头前缀，用于避免多字段名冲突 | `String` | `""` |
| `suffix` | 展开后的字段表头后缀 | `String` | `""` |
| `emptyStrategy` | 当 List 为空或 `null` 时的处理策略：`KEEP_ROW`（保留一行并显示空值）、`SKIP_ROW`（跳过整行） | `FlattenList.EmptyListStrategy` | `EmptyListStrategy.KEEP_ROW` |
| `multiListStrategy` | 多个 List 字段的合并策略：`MAX_LENGTH`（按最长 List 展开，短的补空）、`MIN_LENGTH`（按最短 List 展开，长的截断）、`CARTESIAN`（笛卡尔积，所有组合） | `FlattenList.MultiListStrategy` | `MultiListStrategy.MAX_LENGTH` |
| `order` | 控制 List 展开字段在表头中的顺序，数值越小越靠前 | `int` | `0` |
| `maxRows` | 限制单个对象 List 展开的最大行数，`0` 表示不限制 | `int` | `0` |
| `mergeCell` | 是否自动合并非 List 字段的单元格（`true` 合并，`false` 每行重复显示） | `boolean` | `true` |

::: warning 注意事项
- 使用 `MultiListStrategy.CARTESIAN`（笛卡尔积）策略时，展开行数会按各列表长度乘积增长，大数据量下请谨慎使用或配合 `maxRows` 限制。
:::
