---
title: 自动行号
outline: [2, 3]
---

# 自动行号（`@ExcelLine`）

`@ExcelLine` 注解同时支持**导出自动填充行号**与**导入回填 Excel 物理行号**两种场景，无需在业务代码中手工维护计数器。

## 场景一：导出自动生成行号

在实体类字段上同时标注 `@ExcelLine` 与 `@ExcelProperty`，导出时框架会自动注册 `ExcelLineWriteHandler`，从第一条数据行开始按 `1, 2, 3...` 顺序自动写入行号（自动跳过表头行）。

### 实体类定义（参考 `RowNumberDTO`）

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RowNumberDTO {

    /**
     * Excel 行号（导出时自动填充，从 1 开始）
     */
    @ExcelLine
    @ExcelProperty(value = "行号", index = 0)
    private Long rowNum;

    @ExcelProperty(value = "产品名称", index = 1)
    private String productName;

    @ExcelProperty(value = "产品代码", index = 2)
    private String productCode;

    @ExcelProperty(value = "价格", index = 3)
    private Double price;

    @ExcelProperty(value = "库存", index = 4)
    private Integer stock;

    @ExcelProperty(value = "分类", index = 5)
    private String category;

    /**
     * 业务构造时无需传入 rowNum
     */
    public RowNumberDTO(String productName, String productCode, Double price, Integer stock, String category) {
        this.productName = productName;
        this.productCode = productCode;
        this.price = price;
        this.stock = stock;
        this.category = category;
    }
}
```

### Controller 导出示例（参考 `AdvancedExportController#exportWithRowNumber`）

```java
@GetMapping("/api/export/advanced/row-number")
@ExportExcel(
    name = "产品清单-带行号",
    sheets = @Sheet(sheetName = "产品列表")
)
public List<RowNumberDTO> exportWithRowNumber(@RequestParam(defaultValue = "50") int count) {
    List<RowNumberDTO> products = new ArrayList<>();
    for (int i = 1; i <= count; i++) {
        products.add(new RowNumberDTO("产品-" + i, "P" + String.format("%04d", i), 99.0, 100, "电子产品"));
    }
    return products;
}
```

## 场景二：导入回填 Excel 物理行号

在导入场景下，业务校验（如唯一性校验、关联查询）经常需要向用户精确提示“第 N 行数据重复”。只需在导入 DTO 中增加一个 `Long` 类型字段并标注 `@ExcelLine` 与 `@ExcelIgnore`：

```java
@Data
public class UserImportDTO {

    /**
     * 导入时由 DefaultAnalysisEventListener 自动回填 Excel 物理行号
     * 表头为第 1 行，首条数据为第 2 行
     */
    @ExcelLine
    @ExcelIgnore
    private Long lineNum;

    @ExcelProperty(value = "用户ID", index = 0)
    @NotNull(message = "用户ID不能为空")
    private Long id;

    @ExcelProperty(value = "用户名", index = 1)
    @NotBlank(message = "用户名不能为空")
    private String username;

    @ExcelProperty(value = "邮箱", index = 2)
    @Email(message = "邮箱格式不正确")
    private String email;
}
```

导入 Controller 中即可直接使用每条数据的 `getLineNum()` 进行精准业务报错：

```java
@PostMapping("/api/import/check-duplicate")
public ResponseEntity<?> importUsers(@ImportExcel List<UserImportDTO> users) {
    List<String> bizErrors = new ArrayList<>();
    for (UserImportDTO user : users) {
        if (userRepository.existsByUsername(user.getUsername())) {
            bizErrors.add("第 " + user.getLineNum() + " 行用户名重复：" + user.getUsername());
        }
    }
    return ResponseEntity.ok(bizErrors);
}
```

## `@ExcelLine` 注解说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `@ExcelLine` | 字段级标记注解（无属性）：配合 `@ExcelProperty` 在导出时自动写入数据序号；配合 `@ExcelIgnore` 在导入时回填 Excel 物理行号 | `@Target(FIELD)` | — |

::: warning 注意事项
1. **1-based 行号差异**：
   - **导出时**（`ExcelLineWriteHandler`）：跳过表头，为数据行写入从 **`1`** 开始的序号（`1, 2, 3...`）。
   - **导入时**（`DefaultAnalysisEventListener`）：记录的是 Excel 物理行号，默认第 1 行为表头，首条数据回填为 **`2`**，与用户在 Excel 左侧看到的行号完全一致。
2. **字段类型要求**：导入回填行号时，监听器会校验 `field.getType() == Long.class`，因此字段类型**必须声明为包装类型 `Long`**（不要使用基本类型 `long` 或 `Integer`），并加上 `@ExcelIgnore` 避免占用 Excel 数据列。
:::
