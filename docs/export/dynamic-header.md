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

## 使用方式

```java
// 1. 展开动态字段
DynamicHeaderProcessor.DynamicHeaderMetadata metadata =
    DynamicHeaderProcessor.analyzeClass(DynamicHeaderDTO.class, products);
List<Map<String, Object>> expandedData = DynamicHeaderProcessor.expandData(products);

// 2. 生成表头
List<String> headers = DynamicHeaderProcessor.generateHeaders(metadata);

// 3. 导出
EasyExcel.write(response.getOutputStream())
    .head(head)
    .sheet("产品列表")
    .doWrite(expandedData);
```

