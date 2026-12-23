# 跨字段校验

除了标准的 JSR-380 单字段注解（如 `@NotNull`、`@Email`、`@Pattern`）外，`fast-excel-plus` 还内置了强大的**跨字段组合校验引擎**（`CrossFieldValidationListener`），可在导入时自动校验同一行多个字段之间的逻辑关系以及跨行的唯一组合约束。

## 启用方式

### 1. 注解式导入启用
在 `@ImportExcel` 中将 `readListener` 指定为 `CrossFieldValidationListener.class`：

```java
@PostMapping("/import-orders")
public ResponseEntity<?> importOrders(
        @ImportExcel(readListener = CrossFieldValidationListener.class)
        List<OrderImportDTO> orders,
        BindingResult bindingResult) {
    List<ErrorMessage> errors = (List<ErrorMessage>) bindingResult.getTarget();
    if (errors != null && !errors.isEmpty()) {
        return ResponseEntity.badRequest().body(errors);
    }
    return ResponseEntity.ok(orders);
}
```

### 2. 编程式导入启用
```java
ImportResult<OrderImportDTO> result = FastExcelPlus.read(inputStream, OrderImportDTO.class)
    .readListener(new CrossFieldValidationListener())
    .doReadWithResult();
```

---

## 内置跨字段校验注解一览

所有跨字段注解位于 `io.gitee.annotation.cross` 包下：

| 注解 | 作用域 | 说明 | 典型场景 |
| :--- | :--- | :--- | :--- |
| `@FieldsCompare` | 类 | 比较两个字段的大小关系（`GT`/`GTE`/`LT`/`LTE`/`EQ`/`NE`） | 结束时间必须晚于开始时间、最高价 >= 最低价 |
| `@FieldsMatch` | 类 | 校验两个字段的值必须完全一致 | 密码与确认密码一致 |
| `@RequiredIf` | 类 | 当条件字段满足指定条件时，目标字段必填 | 支付方式为“银行转账”时，银行账号必填 |
| `@MutualExclusive` | 类 | 多个字段互斥，不能同时填写 | 个人身份证号与企业统一社会信用代码二选一 |
| `@AtLeastOne` | 类 | 多个字段中至少填写一个 | 手机号、邮箱、微信号至少填一项 |
| `@FieldsCalculation` | 类 | 校验字段间的算术计算关系（加减乘除） | `单价 × 数量 = 总金额` |
| `@AllowedValuesIf` | 类 | 当条件字段为某值时，目标字段只能在允许值集合内 | 订单类型为“跨境”时，币种只能为 `USD`/`EUR` |
| `@ConditionalPattern` | 类 | 根据条件字段动态切换目标字段的正则校验规则 | 证件类型为身份证/护照时采用不同正则 |
| `@CrossFieldExpression` | 类 | 使用 SpEL 表达式编写任意复杂跨字段校验逻辑 | 任意自定义多字段组合规则 |
| `@UniqueCombination` | 类 | 校验多列组合在整张导入表中唯一（跨行去重） | 同一张表中“部门 + 工号”不能重复 |

---

## 综合示例

```java
@Data
@FieldsCompare(
    first = "startDate",
    second = "endDate",
    operator = CompareOperator.LTE,
    message = "开始日期不能晚于结束日期"
)
@FieldsCalculation(
    fields = {"unitPrice", "quantity"},
    operator = CalculationOperator.MULTIPLY,
    resultField = "totalAmount",
    message = "总金额必须等于单价乘以数量"
)
@AtLeastOne(
    fields = {"phone", "email"},
    message = "手机号和邮箱至少填写一项"
)
@UniqueCombination(
    fields = {"orderNo", "skuCode"},
    message = "订单号与商品编码组合重复"
)
public class OrderImportDTO {

    @ExcelProperty("订单号")
    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    @ExcelProperty("商品编码")
    @NotBlank(message = "商品编码不能为空")
    private String skuCode;

    @ExcelProperty("单价")
    private BigDecimal unitPrice;

    @ExcelProperty("数量")
    private Integer quantity;

    @ExcelProperty("总金额")
    private BigDecimal totalAmount;

    @ExcelProperty("开始日期")
    private LocalDate startDate;

    @ExcelProperty("结束日期")
    private LocalDate endDate;

    @ExcelProperty("手机号")
    private String phone;

    @ExcelProperty("邮箱")
    private String email;
}
```

::: tip 性能优化
跨字段校验器内部使用 `CrossValidationMetadataCache` 和 `FieldAccessorCache` 对类元数据和字段访问器进行缓存，批量导入数万行数据时也能保持极低的反射开销。
:::
