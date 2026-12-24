---
title: 多 Sheet 关联导出
outline: [2, 3]
---

# 多 Sheet 关联导出

`@RelatedSheet` 用于将主表对象中的关联明细集合（如订单与订单明细、部门与员工）自动拆分导出到独立的子 Sheet，并可在主表关联列中自动创建跳转到子表的超链接。

## 使用场景

- 订单主表与订单明细表
- 部门与员工清单
- 客户与联系人列表
- 商品与 SKU 规格表

## 实体定义示例

### 1. 主表实体

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MultiSheetOrderDTO {

    @ExcelProperty(value = "订单号", index = 0)
    private String orderNo;

    @ExcelProperty(value = "客户名称", index = 1)
    private String customerName;

    @ExcelProperty(value = "订单金额", index = 2)
    private BigDecimal totalAmount;

    @ExcelProperty(value = "订单状态", index = 3)
    private String status;

    @ExcelProperty(value = "创建时间", index = 4)
    private LocalDateTime createTime;

    @ExcelProperty(value = "明细数量", index = 5)
    private Integer itemCount;

    // 关联的订单明细，自动导出到名为 "订单明细" 的子 Sheet，并在当前列创建超链接
    @ExcelProperty(value = "操作", index = 6)
    @RelatedSheet(
        sheetName = "订单明细",
        relationKey = "orderNo",
        dataType = MultiSheetOrderItemDTO.class,
        createHyperlink = true,
        hyperlinkText = "查看明细"
    )
    private List<MultiSheetOrderItemDTO> items;
}
```

### 2. 子表实体

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MultiSheetOrderItemDTO {

    @ExcelProperty(value = "订单号", index = 0)
    private String orderNo;

    @ExcelProperty(value = "序号", index = 1)
    private Integer itemNo;

    @ExcelProperty(value = "商品名称", index = 2)
    private String productName;

    @ExcelProperty(value = "SKU", index = 3)
    private String sku;

    @ExcelProperty(value = "数量", index = 4)
    private Integer quantity;

    @ExcelProperty(value = "单价", index = 5)
    private BigDecimal price;

    @ExcelProperty(value = "小计", index = 6)
    private BigDecimal subtotal;

    @ExcelProperty(value = "备注", index = 7)
    private String remark;
}
```

## 导出调用方式

当主表实体包含启用的 `@RelatedSheet` 字段时，`ExcelExportEngine` 会自动识别并生成主 Sheet 及所有关联子 Sheet。

### 1. 声明式注解（`@ExportExcel`）

```java
@GetMapping("/multi-sheet")
@ExportExcel(
    name = "订单及明细-多Sheet",
    sheets = @Sheet(sheetName = "订单")
)
public List<MultiSheetOrderDTO> multiSheetExport() {
    return testDataService.generateMultiSheetOrders(5);
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

```java
FastExcelPlus.export(orders)
    .dataClass(MultiSheetOrderDTO.class)
    .sheetName("订单")
    .writeTo(outputStream);
```

## `@RelatedSheet` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `sheetName` | 关联子 Sheet 的名称 | `String` | 必填 |
| `relationKey` | 主表中的关联键字段名（如 `"orderNo"`） | `String` | 必填 |
| `childRelationKey` | 子表中对应的关联字段名；为空时默认与 `relationKey` 相同 | `String` | `""` |
| `createHyperlink` | 是否在主表的关联列创建跳转到子表的超链接 | `boolean` | `true` |
| `hyperlinkText` | 超链接显示文本；为空时默认显示关联数据数量（如 `"查看明细(3)"`） | `String` | `""` |
| `dataType` | 子表数据的实体类型（泛型 `List` 建议显式指定） | `Class<?>` | `Object.class` |
| `orderBy` | 子表数据的排序字段名，为空时不排序 | `String` | `""` |
| `enabled` | 是否启用当前关联 Sheet 导出，设为 `false` 可临时禁用 | `boolean` | `true` |
