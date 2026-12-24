---
title: List 聚合导入
outline: [2, 3]
---

# List 聚合导入

当 Excel 中是一对多展开后的多行明细数据（例如通过 `@FlattenList` 导出的订单明细表）时，框架可通过 `FlattenListReadListener` 自动将连续的同组多行数据聚合还原为包含 `List` 的主表对象。

## 实体定义示例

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

    // 支持同时还原 @FlattenProperty 嵌套对象
    @FlattenProperty(prefix = "客户-")
    private Customer customer;

    // 聚合还原为订单明细列表
    @FlattenList(prefix = "商品-")
    private List<OrderItem> items;
}
```

## 导入调用方式

当目标实体类标注了 `@FlattenList` 时，框架在导入阶段会**自动检测并切换至 `FlattenListReadListener`**，无论是声明式注解还是编程式 API 都无需手动创建监听器。

### 1. 声明式注解（`@ImportExcel`）

在 Controller 方法参数上标注 `@ImportExcel`：

```java
@PostMapping("/flatten-list-order")
public Map<String, Object> flattenListOrderImport(@ImportExcel List<FlattenListOrderDTO> data) {
    Map<String, Object> response = new HashMap<>();
    response.put("success", true);
    response.put("count", data.size());
    response.put("data", data);
    return response;
}
```

### 2. 编程式导入（`FastExcelPlus.read()`）

在非 Web 环境或 Service 层中，使用 `FastExcelPlus.read(...)` 会由 `ExcelImportEngine` 自动检测 `@FlattenList` 并完成多行聚合：

```java
// 直接读取并返回聚合后的对象列表
List<FlattenListOrderDTO> orders = FastExcelPlus.read(inputStream, FlattenListOrderDTO.class)
    .doRead();

// 也可使用 doReadWithResult() 获取封装结果，或从本地 File 读取
ImportResult<FlattenListOrderDTO> result = FastExcelPlus.read(new File("orders.xlsx"), FlattenListOrderDTO.class)
    .sheetName("订单明细")
    .doReadWithResult();
```

## `@FlattenList` 聚合相关属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `prefix` | 导入时匹配 List 元素表头的前缀，需与 Excel 表头一致（如 `"商品-"` 匹配 `"商品-名称"`） | `String` | `""` |
| `suffix` | 导入时匹配 List 元素表头的后缀，需与 Excel 表头一致 | `String` | `""` |
| `emptyStrategy` | 导出时控制空 List 策略（`KEEP_ROW` / `SKIP_ROW`），导入时自动跳过空元素行 | `FlattenList.EmptyListStrategy` | `EmptyListStrategy.KEEP_ROW` |
| `multiListStrategy` | 导出时控制多 List 展开策略（`MAX_LENGTH` / `MIN_LENGTH` / `CARTESIAN`） | `FlattenList.MultiListStrategy` | `MultiListStrategy.MAX_LENGTH` |
| `order` | 导出时控制表头顺序 | `int` | `0` |
| `maxRows` | 导出时限制最大展开行数（`0` 表示不限制） | `int` | `0` |
| `mergeCell` | 导出时是否合并非 List 字段单元格 | `boolean` | `true` |

## 聚合工作原理

1. `FlattenListReadListener` 读取表头行，建立列索引与列名的映射，并结合 `@FlattenList` / `@FlattenProperty` 的 `prefix` 与 `suffix` 解析出普通字段、嵌套字段和列表元素字段对应的列。
2. 逐行读取数据，提取所有普通字段（标注了 `@ExcelProperty` 的非 List 字段）的值。
3. 对比当前行与上一行的普通字段值：
   - 若完全一致，视为同一主对象，将本行的明细数据构造为元素对象并追加到对应的 `List` 中；
   - 若不一致，保存上一个主对象并创建新的主对象（同时填充普通字段和 `@FlattenProperty` 嵌套对象）。
4. 读取结束后保存最后一个主对象，返回聚合后的列表。

::: warning 注意事项
- Excel 中属于同一个主对象的多行数据必须**连续排列**。
- 同一主对象各行的普通字段值必须相同（若导出时合并了单元格，读取前请确保分组标识一致）。
- List 元素字段与 `@FlattenProperty` 字段的表头名称必须与注解中配置的 `prefix` / `suffix` + `@ExcelProperty` 名称一致。
- 支持自动转换常见基础类型及 `BigDecimal`、`LocalDate`、`LocalDateTime`。
:::
