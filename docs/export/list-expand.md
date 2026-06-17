# List展开

将 List 集合展开为多行，自动合并单元格。需要手动处理导出流程。

## 基本用法

```java
@Data
public class OrderDTO {
    @ExcelProperty("订单号")
    private String orderNo;

    @FlattenList(prefix = "商品-")
    private List<OrderItem> items;
}
```

## 多List合并策略

| 策略 | 说明 | 场景 |
|------|------|------|
| `MAX_LENGTH` | 按最长 List 展开 | 默认推荐 |
| `MIN_LENGTH` | 按最短 List 展开 | 只显示完整数据 |
| `CARTESIAN` | 笛卡尔积展开 | 需要所有组合 |

## @FlattenList 参数

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `prefix` | String | "" | 字段名前缀 |
| `suffix` | String | "" | 字段名后缀 |
| `multiListStrategy` | Enum | MAX_LENGTH | 多 List 合并策略 |
| `maxRows` | int | 0 | 最大展开行数，0 表示不限制 |
| `mergeCell` | boolean | true | 是否合并单元格 |

::: warning 注意事项
- `@FlattenList` 需要手动处理导出流程，不能使用 `@ExportExcel` 注解
- 笛卡尔积策略会导致数据量指数增长，慎用
:::

