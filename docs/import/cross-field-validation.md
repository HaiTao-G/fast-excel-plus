---
title: 跨字段校验
outline: [2, 3]
---

# 🔗 跨字段校验

除了标准的 Jakarta / JSR-380 单字段校验（如 `@NotBlank`、`@Email`）外，`fast-excel-plus` 内置了完整的**跨字段组合校验引擎**（`CrossFieldValidationListener`），可在导入时自动校验同一行多个字段之间的依赖、互斥、匹配、比较、计算、SpEL 表达式以及跨行唯一组合约束。

## 启用方式

### 1. 注解式导入启用

在 `@ImportExcel` 中将 `readListener` 指定为 `CrossFieldValidationListener.class`（参考 `CrossValidationController`）：

```java
@PostMapping("/import")
public ResponseEntity<Map<String, Object>> importExcel(
        @ImportExcel(readListener = CrossFieldValidationListener.class)
        List<CrossValidationDemoDTO> dataList,
        @RequestAttribute(name = "excelErrors", required = false) List<ErrorMessage> errors
) {
    Map<String, Object> result = new HashMap<>();
    result.put("successCount", dataList.size());
    result.put("errorCount", errors != null ? errors.size() : 0);
    result.put("data", dataList);
    result.put("errors", errors);
    return ResponseEntity.ok(result);
}
```

### 2. 编程式导入启用（支持校验分组）

```java
// 默认启用全部跨字段规则
ImportResult<CrossValidationDemoDTO> result = FastExcelPlus.read(inputStream, CrossValidationDemoDTO.class)
    .readListener(new CrossFieldValidationListener())
    .doReadWithResult();

// 指定校验分组（仅执行匹配分组的跨字段规则）
ImportResult<CrossValidationDemoDTO> submitResult = FastExcelPlus.read(inputStream, CrossValidationDemoDTO.class)
    .readListener(new CrossFieldValidationListener(true, ValidationGroups.Submit.class))
    .doReadWithResult();
```

## 内置跨字段校验注解一览

所有跨字段校验注解均位于 `io.gitee.annotation.cross` 包下，分为**类级别（5 个）**和**字段级别（5 个）**：

| 注解 | 作用域（`@Target`） | 是否可重复 | 说明 |
| :--- | :--- | :--- | :--- |
| `@AtLeastOne` | 类（`TYPE`） | 是 | 指定字段组中至少有 `min` 个非空 |
| `@FieldsCompare` | 类（`TYPE`） | 是 | 比较两个数值或日期字段的大小关系 |
| `@FieldsCalculation` | 类（`TYPE`） | 是 | 校验多个数值字段的算术结果是否等于目标字段 |
| `@UniqueCombination` | 类（`TYPE`） | 是 | 校验指定字段组合在整张 Excel 中唯一（跨行去重） |
| `@CrossFieldExpression` | 类（`TYPE`） | 是 | 使用 SpEL 表达式编写任意复杂跨字段逻辑 |
| `@RequiredIf` | 字段（`FIELD`） | 是 | 依赖字段满足单条件或多条件时，当前字段必填 |
| `@AllowedValuesIf` | 字段（`FIELD`） | 是 | 依赖字段满足条件时，当前字段的值必须在允许列表/正则/数值范围内 |
| `@ConditionalPattern` | 字段（`FIELD`） | 否 | 根据依赖字段的不同取值切换不同的正则表达式 |
| `@MutualExclusive` | 字段（`FIELD`） | 否 | 当前字段非空时，指定的互斥字段必须为空（双向互斥需在双方各标注一次） |
| `@FieldsMatch` | 字段（`FIELD`） | 否 | 当前字段的值必须与目标字段一致 |

## 类级别注解参数详情

### 1. `@AtLeastOne`（至少填写 N 项）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `fields` | 参与校验的字段名数组 | `String[]` | 必填 |
| `min` | 至少需要填写的非空字段数量 | `int` | `1` |
| `message` | 校验失败提示消息 | `String` | `"至少需要填写一个字段"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

### 2. `@FieldsCompare`（两字段大小比较）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `first` | 比较左侧字段名 | `String` | 必填 |
| `second` | 比较右侧字段名 | `String` | 必填 |
| `operator` | 比较操作符枚举（见下方 `CompareOperator`） | `CompareOperator` | 必填 |
| `allowBothNull` | 两个字段同时为空时是否视为通过 | `boolean` | `true` |
| `message` | 校验失败提示消息 | `String` | `"字段比较校验失败"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

**`CompareOperator` 枚举可选值**：

| 枚举常量 | 符号 | 含义 |
| :--- | :--- | :--- |
| `CompareOperator.EQUAL` | `==` | 等于 |
| `CompareOperator.NOT_EQUAL` | `!=` | 不等于 |
| `CompareOperator.LESS_THAN` | `<` | 小于 |
| `CompareOperator.LESS_THAN_OR_EQUAL` | `<=` | 小于或等于 |
| `CompareOperator.GREATER_THAN` | `>` | 大于 |
| `CompareOperator.GREATER_THAN_OR_EQUAL` | `>=` | 大于或等于 |

### 3. `@FieldsCalculation`（多字段算术校验）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `fields` | 参与计算的字段名数组 | `String[]` | 必填 |
| `resultField` | 预期计算结果所在的字段名 | `String` | 必填 |
| `operator` | 计算操作符枚举：`SUM`（求和）、`SUBTRACT`（差值：首项减其余项）、`MULTIPLY`（乘积）、`AVERAGE`（平均值）、`MAX`（最大值）、`MIN`（最小值） | `CalculationOperator` | 必填 |
| `tolerance` | 浮点数比较允许误差范围 | `double` | `0.001` |
| `ignoreNull` | 是否忽略空值（`true` 时将空值视为 `0`） | `boolean` | `true` |
| `message` | 校验失败提示消息 | `String` | `"计算结果校验失败"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

### 4. `@UniqueCombination`（跨行唯一组合）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `fields` | 参与唯一性校验的字段名数组 | `String[]` | 必填 |
| `ignoreCase` | 字符串比较是否忽略大小写 | `boolean` | `false` |
| `ignoreNull` | 组合中任一字段为空时是否跳过唯一性校验 | `boolean` | `false` |
| `message` | 校验失败提示消息 | `String` | `"数据重复"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

### 5. `@CrossFieldExpression`（SpEL 表达式校验）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `expression` | 返回 `boolean` 的 SpEL 表达式（`true` 表示通过）；支持 `#root.字段名` 或在 `fields` 声明后通过 `#字段名` 访问 | `String` | 必填 |
| `fields` | 表达式中使用的字段名数组（声明后可作为 SpEL 变量使用） | `String[]` | `{}` |
| `message` | 校验失败提示消息 | `String` | `"表达式校验失败"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

## 字段级别注解参数详情

### 6. `@RequiredIf`（条件必填）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `field` | 单条件模式：依赖的字段名 | `String` | 必填 |
| `hasValue` | 单条件模式：依赖字段期望值（为空字符串时表示只要依赖字段非空即触发） | `String` | `""` |
| `conditions` | 多条件联合模式（AND 关系），见下方 `@Condition` | `Condition[]` | `{}` |
| `message` | 校验失败提示消息 | `String` | `"条件必填校验失败"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

### 7. `@AllowedValuesIf`（条件允许值 / 范围）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `dependField` | 单条件模式：依赖字段名（与 `conditions` 二选一，`conditions` 优先级更高） | `String` | `""` |
| `dependValue` | 单条件模式：依赖字段期望值 | `String` | `""` |
| `conditions` | 多条件联合模式（AND 关系），见下方 `@Condition` | `Condition[]` | `{}` |
| `allowedValues` | 允许的枚举值列表 | `String[]` | `{}` |
| `pattern` | 允许值的正则表达式（当 `allowedValues` 为空时生效） | `String` | `""` |
| `minValue` | 数值类型字段允许的最小值 | `double` | `-Double.MAX_VALUE` |
| `maxValue` | 数值类型字段允许的最大值 | `double` | `Double.MAX_VALUE` |
| `message` | 校验失败提示消息 | `String` | `"字段值不在允许的范围内"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

### 8. `@ConditionalPattern`（条件正则）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `dependField` | 依赖的字段名 | `String` | 必填 |
| `patterns` | 正则规则数组（`@ConditionalPattern.PatternRule`） | `PatternRule[]` | 必填 |
| `defaultPattern` | 当依赖字段值未命中任何 `patterns` 规则时使用的默认正则 | `String` | `""` |
| `message` | 校验失败提示消息 | `String` | `"格式校验失败"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

**`@ConditionalPattern.PatternRule` 参数**：

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `value` | 依赖字段匹配的取值 | `String` | 必填 |
| `pattern` | 命中该取值时应用的正则表达式 | `String` | 必填 |

### 9. `@MutualExclusive`（字段互斥）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `fields` | 与当前字段互斥的字段名数组（单向检查：仅在当前字段非空时检查，双向互斥请在双方字段上各标注一次） | `String[]` | 必填 |
| `message` | 校验失败提示消息 | `String` | `"这些字段只能填写一个"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

### 10. `@FieldsMatch`（两字段值一致）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `field` | 需要与之保持一致的目标字段名 | `String` | 必填 |
| `ignoreCase` | 字符串比较是否忽略大小写 | `boolean` | `false` |
| `message` | 校验失败提示消息 | `String` | `"字段值不匹配"` |
| `groups` | 校验分组类数组 | `Class<?>[]` | `{}` |

## 辅助注解与校验分组

### `@Condition`（多条件联合子注解）

用于在 `@RequiredIf(conditions = ...)` 和 `@AllowedValuesIf(conditions = ...)` 中组合多个 AND 条件：

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `field` | 依赖的字段名 | `String` | 必填 |
| `value` | 依赖字段期望等于的值 | `String` | `""` |
| `notEmpty` | 设为 `true` 时只要依赖字段非空即成立（忽略 `value`） | `boolean` | `false` |
| `isEmpty` | 设为 `true` 时只有依赖字段为空时才成立 | `boolean` | `false` |

### `ValidationGroups` 预定义分组

所有跨字段注解的 `groups` 属性均支持传入自定义接口或 `ValidationGroups` 内置分组：

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `ValidationGroups.Default` | 默认分组（始终执行的校验） | `interface` | — |
| `ValidationGroups.Create` | 创建场景校验 | `interface` | — |
| `ValidationGroups.Update` | 更新场景校验 | `interface` | — |
| `ValidationGroups.Draft` | 草稿保存校验（宽松模式） | `interface` | — |
| `ValidationGroups.Submit` | 提交审核校验（严格模式） | `interface` | — |
| `ValidationGroups.Import` | 导入场景校验 | `interface` | — |
| `ValidationGroups.Export` | 导出场景校验 | `interface` | — |

## 综合示例（全部 10 种注解）

以下示例完整演示 5 个类级别注解与 5 个字段级别注解的组合使用（来自 `CrossValidationDemoDTO`）：

```java
@Data
@AtLeastOne(fields = {"phone", "email"}, message = "手机号和邮箱至少填写一个")
@FieldsCompare(
    first = "minPrice",
    second = "maxPrice",
    operator = CompareOperator.LESS_THAN_OR_EQUAL,
    message = "最低价必须小于等于最高价"
)
@FieldsCalculation(
    fields = {"unitPrice", "quantity"},
    resultField = "totalAmount",
    operator = CalculationOperator.MULTIPLY,
    tolerance = 0.01,
    message = "总金额计算错误，应为 单价×数量"
)
@UniqueCombination(fields = {"idType", "idNumber"}, message = "证件类型和证件号码组合重复")
@CrossFieldExpression(
    expression = "#startDate == null || #endDate == null || #startDate.before(#endDate)",
    fields = {"startDate", "endDate"},
    message = "开始日期必须早于结束日期"
)
public class CrossValidationDemoDTO {

    @ExcelLine
    private Long lineNum;

    @ExcelProperty("姓名")
    @NotBlank(message = "姓名不能为空")
    private String name;

    @ExcelProperty("手机号")
    private String phone;

    @ExcelProperty("邮箱")
    private String email;

    @ExcelProperty("证件类型")
    private String idType;

    @ExcelProperty("证件号码")
    @RequiredIf(field = "idType", message = "选择证件类型后必须填写证件号码")
    @ConditionalPattern(
        dependField = "idType",
        patterns = {
            @ConditionalPattern.PatternRule(value = "身份证", pattern = "^\\d{17}[\\dXx]$"),
            @ConditionalPattern.PatternRule(value = "护照", pattern = "^[A-Z]\\d{8}$")
        },
        defaultPattern = "^.{1,30}$",
        message = "证件号码格式不正确"
    )
    private String idNumber;

    @ExcelProperty("固定电话")
    @MutualExclusive(fields = {"mobilePhone"}, message = "固定电话和移动电话只能填写一个")
    private String landlinePhone;

    @ExcelProperty("移动电话")
    private String mobilePhone;

    @ExcelProperty("密码")
    private String password;

    @ExcelProperty("确认密码")
    @FieldsMatch(field = "password", message = "两次输入的密码不一致")
    private String confirmPassword;

    @ExcelProperty("支付方式")
    private String paymentMethod;

    @ExcelProperty("银行名称")
    @AllowedValuesIf(
        dependField = "paymentMethod",
        dependValue = "银行转账",
        allowedValues = {"工商银行", "建设银行", "农业银行", "中国银行", "招商银行"},
        message = "银行转账时只能选择指定银行"
    )
    private String bankName;

    @ExcelProperty("最低价格")
    private BigDecimal minPrice;

    @ExcelProperty("最高价格")
    private BigDecimal maxPrice;

    @ExcelProperty("单价")
    private BigDecimal unitPrice;

    @ExcelProperty("数量")
    private Integer quantity;

    @ExcelProperty("总金额")
    private BigDecimal totalAmount;

    @ExcelProperty("开始日期")
    private Date startDate;

    @ExcelProperty("结束日期")
    private Date endDate;
}
```

::: tip 性能优化
跨字段校验器内部通过 `CrossValidationMetadataCache` 和 `FieldAccessorCache` 缓存类元数据与字段访问器，批量导入数万行数据时也能保持极低的反射开销。
:::
