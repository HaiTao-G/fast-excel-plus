---
title: Multi-Sheet Linked Export
outline: [2, 3]
---

# Multi-Sheet Linked Export

`@RelatedSheet` automatically splits and exports nested detail collections from a master entity (such as Orders & Order Items, or Departments & Employees) into separate child Sheets, and optionally creates hyperlinks in the master Sheet's relation column that jump directly to the corresponding child Sheet.

## Use Cases

- Master orders and order line items
- Departments and employee rosters
- Customers and contact lists
- Products and SKU specifications

## Entity Definition Example

### 1. Master Entity

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MultiSheetOrderDTO {

    @ExcelProperty(value = "Order No", index = 0)
    private String orderNo;

    @ExcelProperty(value = "Customer Name", index = 1)
    private String customerName;

    @ExcelProperty(value = "Total Amount", index = 2)
    private BigDecimal totalAmount;

    @ExcelProperty(value = "Order Status", index = 3)
    private String status;

    @ExcelProperty(value = "Create Time", index = 4)
    private LocalDateTime createTime;

    @ExcelProperty(value = "Item Count", index = 5)
    private Integer itemCount;

    // Related order items, automatically exported to a child Sheet named "Order Items" with hyperlinks in this column
    @ExcelProperty(value = "Action", index = 6)
    @RelatedSheet(
        sheetName = "Order Items",
        relationKey = "orderNo",
        dataType = MultiSheetOrderItemDTO.class,
        createHyperlink = true,
        hyperlinkText = "View Details"
    )
    private List<MultiSheetOrderItemDTO> items;
}
```

### 2. Child Entity

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MultiSheetOrderItemDTO {

    @ExcelProperty(value = "Order No", index = 0)
    private String orderNo;

    @ExcelProperty(value = "Line No", index = 1)
    private Integer itemNo;

    @ExcelProperty(value = "Product Name", index = 2)
    private String productName;

    @ExcelProperty(value = "SKU", index = 3)
    private String sku;

    @ExcelProperty(value = "Quantity", index = 4)
    private Integer quantity;

    @ExcelProperty(value = "Unit Price", index = 5)
    private BigDecimal price;

    @ExcelProperty(value = "Subtotal", index = 6)
    private BigDecimal subtotal;

    @ExcelProperty(value = "Remark", index = 7)
    private String remark;
}
```

## Export Invocation

When the master entity contains an enabled `@RelatedSheet` field, `ExcelExportEngine` automatically detects it and generates both the master Sheet and all linked child Sheets.

### 1. Declarative Annotation (`@ExportExcel`)

```java
@GetMapping("/multi-sheet")
@ExportExcel(
    name = "Orders & Items - Multi-Sheet",
    sheets = @Sheet(sheetName = "Orders")
)
public List<MultiSheetOrderDTO> multiSheetExport() {
    return testDataService.generateMultiSheetOrders(5);
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

```java
FastExcelPlus.export(orders)
    .dataClass(MultiSheetOrderDTO.class)
    .sheetName("Orders")
    .writeTo(outputStream);
```

## `@RelatedSheet` Attribute Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `sheetName` | Name of the linked child Sheet | `String` | Required |
| `relationKey` | Relation key field name in the master entity (e.g. `"orderNo"`) | `String` | Required |
| `childRelationKey` | Corresponding relation field name in the child entity; defaults to `relationKey` when empty | `String` | `""` |
| `createHyperlink` | Whether to create hyperlinks in the master Sheet's relation column linking to the child Sheet | `boolean` | `true` |
| `hyperlinkText` | Display text for the hyperlink; when empty, defaults to showing the related record count (e.g. `"View Details(3)"`) | `String` | `""` |
| `dataType` | Entity type of the child Sheet data (explicit specification is recommended for generic `List` fields) | `Class<?>` | `Object.class` |
| `orderBy` | Field name used to sort child Sheet data; no sorting when empty | `String` | `""` |
| `enabled` | Whether this related Sheet export is enabled; set to `false` to temporarily disable | `boolean` | `true` |
