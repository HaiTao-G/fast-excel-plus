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

## 如何使用 List 聚合导入

配置了 `@FlattenList` 和 `@FlattenProperty` 后，框架在导入时会**自动检测并按规则进行多行数据聚合**。

### 1. 注解模式（推荐）

只需在 Controller 方法参数上标注 `@ImportExcel`，框架会自动判断并应用 `FlattenListReadListener`，直接注入聚合后的对象列表：

```java
@PostMapping("/import")
public ResponseEntity<?> importOrders(@ImportExcel List<OrderImportDTO> orders) {
    // 框架已自动完成多行聚合，直接保存即可
    orderService.save(orders);
    return ResponseEntity.ok("导入成功");
}
```

### 2. 编程式模式

如果需要在非 Spring MVC 环境手动解析，可以使用 `FastExcel` 配合 `FlattenListReadListener` 进行读取：

```java
// 创建聚合监听器
FlattenListReadListener<OrderImportDTO> listener =
    new FlattenListReadListener<>(OrderImportDTO.class);

// 使用 FastExcel 读取 Excel 
FastExcel.read(file.getInputStream(), listener)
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

