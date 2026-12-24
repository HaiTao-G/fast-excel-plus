---
title: 动态表头导出
outline: [2, 3]
---

# 动态表头导出

`@DynamicHeaders` 用于根据数据或配置动态生成表头列，适用于商品自定义属性、EAV 模型、动态扩展字段等列数不固定的导出场景。

## 实体定义示例（`FROM_DATA` 与 `FROM_CONFIG`）

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DynamicHeaderDTO {

    @ExcelProperty("产品ID")
    private Long productId;

    @ExcelProperty("产品名称")
    private String productName;

    @ExcelProperty("分类")
    private String category;

    // 1. FROM_DATA：从所有数据行的 Map 中自动提取键作为表头，并按升序排列
    @DynamicHeaders(
        strategy = DynamicHeaderStrategy.FROM_DATA,
        headerPrefix = "属性-",
        order = DynamicHeaders.SortOrder.ASC
    )
    private Map<String, Object> properties;

    // 2. FROM_CONFIG：使用注解中预定义的表头列表
    @DynamicHeaders(
        strategy = DynamicHeaderStrategy.FROM_CONFIG,
        headers = { "备注1", "备注2", "备注3", "备注4" },
        headerPrefix = "扩展-"
    )
    private Map<String, Object> extFields;
}
```

对于 `MIXED` 混合模式，框架会先输出 `headers` 中预定义的必选表头，再追加数据中存在但未在配置里列出的动态键：

```java
@DynamicHeaders(
    strategy = DynamicHeaderStrategy.MIXED,
    headers = { "颜色", "尺寸" },
    headerPrefix = "规格-"
)
private Map<String, Object> specs;
```

## 导出调用方式

配置了 `@DynamicHeaders` 后，`ExcelExportEngine` 会在导出时**自动检测并展开动态表头与对应列数据**。

### 1. 声明式注解（`@ExportExcel`）

```java
@GetMapping("/dynamic-header")
@ExportExcel(
    name = "动态表头示例",
    sheets = @Sheet(sheetName = "产品列表")
)
public List<DynamicHeaderDTO> dynamicHeaderExport() {
    return testDataService.generateDynamicHeaderData(15);
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

```java
FastExcelPlus.export(products)
    .dataClass(DynamicHeaderDTO.class)
    .sheetName("产品列表")
    .writeTo(outputStream);
```

## `@DynamicHeaders` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `strategy` | 动态表头生成策略：`FROM_DATA`（从数据提取）、`FROM_CONFIG`（从配置读取）、`MIXED`（混合模式） | `DynamicHeaderStrategy` | `DynamicHeaderStrategy.FROM_DATA` |
| `headers` | 预定义表头列表，当 `strategy` 为 `FROM_CONFIG` 或 `MIXED` 时使用 | `String[]` | `{}` |
| `headerPrefix` | 为动态生成的表头添加统一前缀（如 `"属性-"`） | `String` | `""` |
| `headerSuffix` | 为动态生成的表头添加统一后缀（如 `"-值"`） | `String` | `""` |
| `sourceField` | 源字段名，指定从哪个字段提取动态表头（当字段本身不是 `Map` 而是包含 `Map` 的对象时使用） | `String` | `""` |
| `order` | 动态表头键的排序方式：`NONE`（保持原顺序）、`ASC`（升序）、`DESC`（降序） | `DynamicHeaders.SortOrder` | `SortOrder.NONE` |
| `maxColumns` | 最大动态列数限制，`-1` 表示不限制 | `int` | `-1` |
| `enabled` | 是否启用动态表头，设为 `false` 可临时禁用 | `boolean` | `true` |

## 枚举说明

### `DynamicHeaderStrategy` 生成策略

| 枚举值 | 作用 | 适用场景 |
| :--- | :--- | :--- |
| `FROM_DATA` | 遍历所有数据行，自动收集 `Map` 中的所有键作为表头 | 属性完全动态，无法预先确定列名 |
| `FROM_CONFIG` | 仅使用注解 `headers` 属性中预定义的表头列表 | 列名已知且固定，按固定顺序输出 |
| `MIXED` | 先输出 `headers` 中的预定义表头，再补充数据中其余动态键 | 核心字段固定 + 允许动态扩展字段 |

### `DynamicHeaders.SortOrder` 排序方式

| 枚举值 | 作用 |
| :--- | :--- |
| `NONE` | 不排序，保持插入顺序或数据遍历顺序 |
| `ASC` | 按表头键字典序升序排列 |
| `DESC` | 按表头键字典序降序排列 |
