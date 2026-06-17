# List聚合导入

使用 `FlattenListReadListener` 可以将多行 Excel 数据聚合回包含 List 的对象。

## 示例

```java
@Data
public class OrderImportDTO {
    @ExcelProperty("订单号")
    private String orderNo;

    @ExcelProperty("下单时间")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime orderTime;

    @FlattenProperty(prefix = "客户-")
    private Customer customer;

    @FlattenList(prefix = "商品-")
    private List<OrderItem> items;
}
```

## 导入代码

```java
// 创建聚合监听器
FlattenListReadListener<OrderImportDTO> listener =
    new FlattenListReadListener<>(OrderImportDTO.class);

// 读取 Excel
EasyExcel.read(file.getInputStream(), listener)
    .sheet()
    .doRead();

// 获取聚合后的结果
List<OrderImportDTO> result = listener.getResult();
```

## 工作原理

1. 监听器读取每一行数据
2. 通过普通字段（非 List 字段）判断是否属于同一个对象
3. 如果是同一个对象，将当前行的 List 元素添加到该对象的 List 中
4. 如果是新对象，保存上一个对象并创建新对象
5. 最后返回聚合后的对象列表

::: warning 注意事项
- Excel 中同一个对象的多行数据必须连续
- 普通字段在同一对象的多行中必须相同
- List 字段的表头需要使用前缀（如 "商品-名称"、"商品-数量"）
:::

