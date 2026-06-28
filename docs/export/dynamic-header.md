# 动态表头

根据数据动态生成表头列，适用于属性不固定的场景（如自定义字段、EAV模型）。

## 示例

```java
@Data
public class DynamicHeaderDTO {
    @ExcelProperty("产品ID")
    private Long productId;

    @ExcelProperty("产品名称")
    private String productName;

    // 动态表头：从数据中自动提取
    @DynamicHeaders(
        strategy = DynamicHeaderStrategy.FROM_DATA,
        headerPrefix = "属性-",
        order = DynamicHeaders.SortOrder.ASC
    )
    private Map<String, Object> properties;
}
```

## 生成策略

| 策略 | 说明 | 使用场景 |
|-----|------|----------|
| `FROM_DATA` | 从数据中自动提取所有键作为表头 | 属性完全动态 |
| `FROM_CONFIG` | 使用预定义的表头列表 | 属性固定且已知 |
| `MIXED` | 先使用配置的表头，再补充数据中的其他键 | 必选字段+可选动态字段 |

## 如何使用动态表头

在实体类的 Map 字段上配置了 `@DynamicHeaders` 后，框架在导出时会**自动检测并按规则处理**数据展开和表头生成。

### 1. 注解模式

在 Controller 方法上标注 `@ExportExcel`，返回数据列表即可：

```java
@GetMapping("/export")
@ExportExcel(
    name = "产品列表",
    sheets = @Sheet(sheetName = "产品")
)
public List<DynamicHeaderDTO> exportProducts() {
    return productService.findAll();
}
```

### 2. 编程式模式

使用 `FastExcelPlus` 导出时，也会自动展开动态字段：

```java
FastExcelPlus.export(products)
    .dataClass(DynamicHeaderDTO.class)
    .sheetName("产品")
    .writeTo(response.getOutputStream());
```

