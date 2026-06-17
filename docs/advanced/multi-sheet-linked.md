# 多Sheet关联导出

将主表和关联明细数据自动导出到不同的 Sheet，并建立关联关系。

## 使用场景

- 订单与订单明细
- 部门与员工
- 客户与联系人
- 产品与规格

## 基本使用

```java
@Data
public class OrderDTO {
    @ExcelProperty("订单号")
    private String orderNo;

    @ExcelProperty("客户名称")
    private String customerName;

    @ExcelProperty("订单金额")
    private BigDecimal totalAmount;

    // 关联的订单明细（导出到单独的 Sheet）
    @RelatedSheet(
        sheetName = "订单明细",
        relationKey = "orderNo",
        dataType = OrderItemDTO.class,
        createHyperlink = true,
        hyperlinkText = "查看明细"
    )
    private List<OrderItemDTO> items;
}
```

## 导出代码

```java
ExcelWriter excelWriter = EasyExcel.write(response.getOutputStream()).build();
try {
    MultiSheetRelationProcessor.exportWithRelations(
        excelWriter, orders, "订单", OrderDTO.class
    );
} finally {
    excelWriter.finish();
}
```

## 注解属性说明

| 属性 | 类型 | 说明 | 默认值 |
|------|------|------|--------|
| sheetName | String | 关联 Sheet 名称 | - |
| relationKey | String | 主表关联键字段名 | - |
| childRelationKey | String | 子表关联字段名 | "" |
| createHyperlink | boolean | 是否创建超链接 | true |
| hyperlinkText | String | 超链接显示文本 | "" |
| dataType | Class<?> | 子表数据类型 | Object.class |
| orderBy | String | 子表排序字段 | "" |

