---
title: Cross-Field Validation
outline: [2, 3]
---

# 🔗 Cross-Field Validation

Beyond standard Jakarta / JSR-380 single-field validation (such as `@NotBlank` and `@Email`), `fast-excel-plus` includes a built-in **cross-field validation engine** (`CrossFieldValidationListener`). During import, it automatically validates dependencies, mutual exclusions, matches, comparisons, arithmetic calculations, SpEL expressions across multiple fields in the same row, as well as cross-row unique combinations.

## How to Enable

### 1. Declarative Import via Annotation

Set `readListener` to `CrossFieldValidationListener.class` on `@ImportExcel` (see `CrossValidationController`):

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

### 2. Programmatic Import (with Validation Groups Support)

```java
// Enable all cross-field validation rules by default
ImportResult<CrossValidationDemoDTO> result = FastExcelPlus.read(inputStream, CrossValidationDemoDTO.class)
    .readListener(new CrossFieldValidationListener())
    .doReadWithResult();

// Specify validation groups (only execute cross-field rules matching the group)
ImportResult<CrossValidationDemoDTO> submitResult = FastExcelPlus.read(inputStream, CrossValidationDemoDTO.class)
    .readListener(new CrossFieldValidationListener(true, ValidationGroups.Submit.class))
    .doReadWithResult();
```

## Built-in Cross-Field Validation Annotations

All cross-field validation annotations reside in the `io.gitee.annotation.cross` package and are organized into **class-level (5)** and **field-level (5)** annotations:

| Annotation | Scope (`@Target`) | Repeatable | Description |
| :--- | :--- | :--- | :--- |
| `@AtLeastOne` | Class (`TYPE`) | Yes | Requires at least `min` non-empty fields in the specified field group |
| `@FieldsCompare` | Class (`TYPE`) | Yes | Compares two numeric or date fields |
| `@FieldsCalculation` | Class (`TYPE`) | Yes | Verifies that an arithmetic result of multiple numeric fields equals a target field |
| `@UniqueCombination` | Class (`TYPE`) | Yes | Ensures the specified combination of fields is unique across the entire Excel sheet (cross-row deduplication) |
| `@CrossFieldExpression` | Class (`TYPE`) | Yes | Evaluates arbitrary complex cross-field logic using SpEL expressions |
| `@RequiredIf` | Field (`FIELD`) | Yes | Makes the current field required when dependent field(s) satisfy single or multiple conditions |
| `@AllowedValuesIf` | Field (`FIELD`) | Yes | Restricts the current field to an allowed list, regex pattern, or numeric range when dependent field(s) satisfy conditions |
| `@ConditionalPattern` | Field (`FIELD`) | No | Switches regex patterns dynamically based on the value of a dependent field |
| `@MutualExclusive` | Field (`FIELD`) | No | Requires the specified mutually exclusive fields to be empty when the current field is non-empty (annotate both sides for bidirectional exclusion) |
| `@FieldsMatch` | Field (`FIELD`) | No | Requires the current field's value to match the target field |

## Class-Level Annotation Parameters

### 1. `@AtLeastOne` (At Least N Fields Required)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `fields` | Array of field names participating in the validation | `String[]` | Required |
| `min` | Minimum number of non-empty fields required | `int` | `1` |
| `message` | Validation failure message | `String` | `"至少需要填写一个字段"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

### 2. `@FieldsCompare` (Two-Field Comparison)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `first` | Left-hand field name | `String` | Required |
| `second` | Right-hand field name | `String` | Required |
| `operator` | Comparison operator enum (see `CompareOperator` below) | `CompareOperator` | Required |
| `allowBothNull` | Whether validation passes when both fields are `null` | `boolean` | `true` |
| `message` | Validation failure message | `String` | `"字段比较校验失败"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

**`CompareOperator` Enum Values**:

| Enum Constant | Symbol | Meaning |
| :--- | :--- | :--- |
| `CompareOperator.EQUAL` | `==` | Equal to |
| `CompareOperator.NOT_EQUAL` | `!=` | Not equal to |
| `CompareOperator.LESS_THAN` | `<` | Less than |
| `CompareOperator.LESS_THAN_OR_EQUAL` | `<=` | Less than or equal to |
| `CompareOperator.GREATER_THAN` | `>` | Greater than |
| `CompareOperator.GREATER_THAN_OR_EQUAL` | `>=` | Greater than or equal to |

### 3. `@FieldsCalculation` (Multi-Field Arithmetic Validation)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `fields` | Array of field names participating in the calculation | `String[]` | Required |
| `resultField` | Name of the field holding the expected calculation result | `String` | Required |
| `operator` | Calculation operator enum: `SUM`, `SUBTRACT` (first minus remaining), `MULTIPLY`, `AVERAGE`, `MAX`, `MIN` | `CalculationOperator` | Required |
| `tolerance` | Allowed floating-point comparison tolerance | `double` | `0.001` |
| `ignoreNull` | Whether to ignore `null` values (treats `null` as `0` when `true`) | `boolean` | `true` |
| `message` | Validation failure message | `String` | `"计算结果校验失败"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

### 4. `@UniqueCombination` (Cross-Row Unique Combination)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `fields` | Array of field names forming the unique combination | `String[]` | Required |
| `ignoreCase` | Whether string comparison is case-insensitive | `boolean` | `false` |
| `ignoreNull` | Whether to skip uniqueness validation if any field in the combination is `null` | `boolean` | `false` |
| `message` | Validation failure message | `String` | `"数据重复"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

### 5. `@CrossFieldExpression` (SpEL Expression Validation)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `expression` | SpEL expression returning a `boolean` (`true` means valid); supports `#root.fieldName`, or `#fieldName` when declared in `fields` | `String` | Required |
| `fields` | Array of field names used in the expression (exposed as SpEL variables when declared) | `String[]` | `{}` |
| `message` | Validation failure message | `String` | `"表达式校验失败"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

## Field-Level Annotation Parameters

### 6. `@RequiredIf` (Conditionally Required)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `field` | Single-condition mode: dependent field name | `String` | Required |
| `hasValue` | Single-condition mode: expected value of the dependent field (empty string triggers whenever the dependent field is non-empty) | `String` | `""` |
| `conditions` | Multi-condition mode (logical AND); see `@Condition` below | `Condition[]` | `{}` |
| `message` | Validation failure message | `String` | `"条件必填校验失败"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

### 7. `@AllowedValuesIf` (Conditional Allowed Values / Range)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `dependField` | Single-condition mode: dependent field name (mutually exclusive with `conditions`; `conditions` takes precedence) | `String` | `""` |
| `dependValue` | Single-condition mode: expected value of the dependent field | `String` | `""` |
| `conditions` | Multi-condition mode (logical AND); see `@Condition` below | `Condition[]` | `{}` |
| `allowedValues` | List of allowed enum/string values | `String[]` | `{}` |
| `pattern` | Regex pattern for allowed values (used when `allowedValues` is empty) | `String` | `""` |
| `minValue` | Minimum allowed value for numeric fields | `double` | `-Double.MAX_VALUE` |
| `maxValue` | Maximum allowed value for numeric fields | `double` | `Double.MAX_VALUE` |
| `message` | Validation failure message | `String` | `"字段值不在允许的范围内"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

### 8. `@ConditionalPattern` (Conditional Regex Pattern)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `dependField` | Dependent field name | `String` | Required |
| `patterns` | Array of regex rules (`@ConditionalPattern.PatternRule`) | `PatternRule[]` | Required |
| `defaultPattern` | Default regex applied when the dependent field value does not match any rule in `patterns` | `String` | `""` |
| `message` | Validation failure message | `String` | `"格式校验失败"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

**`@ConditionalPattern.PatternRule` Parameters**:

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `value` | Target value matched against the dependent field | `String` | Required |
| `pattern` | Regex pattern applied when this value matches | `String` | Required |

### 9. `@MutualExclusive` (Mutually Exclusive Fields)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `fields` | Array of field names mutually exclusive with the current field (one-way check: evaluated only when the current field is non-empty; annotate both fields for bidirectional exclusion) | `String[]` | Required |
| `message` | Validation failure message | `String` | `"这些字段只能填写一个"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

### 10. `@FieldsMatch` (Two-Field Equality)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `field` | Target field name that the current field must match | `String` | Required |
| `ignoreCase` | Whether string comparison is case-insensitive | `boolean` | `false` |
| `message` | Validation failure message | `String` | `"字段值不匹配"` |
| `groups` | Validation group classes | `Class<?>[]` | `{}` |

## Helper Annotations & Validation Groups

### `@Condition` (Multi-Condition Sub-Annotation)

Used to combine multiple AND conditions inside `@RequiredIf(conditions = ...)` and `@AllowedValuesIf(conditions = ...)`:

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `field` | Dependent field name | `String` | Required |
| `value` | Expected value of the dependent field | `String` | `""` |
| `notEmpty` | When `true`, matches whenever the dependent field is non-empty (ignores `value`) | `boolean` | `false` |
| `isEmpty` | When `true`, matches only when the dependent field is empty | `boolean` | `false` |

### `ValidationGroups` Predefined Groups

The `groups` attribute on all cross-field annotations accepts either custom interfaces or built-in `ValidationGroups`:

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `ValidationGroups.Default` | Default group (always executed) | `interface` | — |
| `ValidationGroups.Create` | Validation for creation scenarios | `interface` | — |
| `ValidationGroups.Update` | Validation for update scenarios | `interface` | — |
| `ValidationGroups.Draft` | Draft-saving validation (lenient mode) | `interface` | — |
| `ValidationGroups.Submit` | Submission/review validation (strict mode) | `interface` | — |
| `ValidationGroups.Import` | Validation for import scenarios | `interface` | — |
| `ValidationGroups.Export` | Validation for export scenarios | `interface` | — |

## Comprehensive Example (All 10 Annotations)

The following example demonstrates all 5 class-level and 5 field-level annotations working together (from `CrossValidationDemoDTO`):

```java
@Data
@AtLeastOne(fields = {"phone", "email"}, message = "At least one of phone or email must be provided")
@FieldsCompare(
    first = "minPrice",
    second = "maxPrice",
    operator = CompareOperator.LESS_THAN_OR_EQUAL,
    message = "Minimum price must be less than or equal to maximum price"
)
@FieldsCalculation(
    fields = {"unitPrice", "quantity"},
    resultField = "totalAmount",
    operator = CalculationOperator.MULTIPLY,
    tolerance = 0.01,
    message = "Total amount calculation is incorrect; expected unitPrice * quantity"
)
@UniqueCombination(fields = {"idType", "idNumber"}, message = "Duplicate ID type and ID number combination")
@CrossFieldExpression(
    expression = "#startDate == null || #endDate == null || #startDate.before(#endDate)",
    fields = {"startDate", "endDate"},
    message = "Start date must be earlier than end date"
)
public class CrossValidationDemoDTO {

    @ExcelLine
    private Long lineNum;

    @ExcelProperty("Name")
    @NotBlank(message = "Name cannot be blank")
    private String name;

    @ExcelProperty("Phone")
    private String phone;

    @ExcelProperty("Email")
    private String email;

    @ExcelProperty("ID Type")
    private String idType;

    @ExcelProperty("ID Number")
    @RequiredIf(field = "idType", message = "ID number is required when ID type is selected")
    @ConditionalPattern(
        dependField = "idType",
        patterns = {
            @ConditionalPattern.PatternRule(value = "ID Card", pattern = "^\\d{17}[\\dXx]$"),
            @ConditionalPattern.PatternRule(value = "Passport", pattern = "^[A-Z]\\d{8}$")
        },
        defaultPattern = "^.{1,30}$",
        message = "Invalid ID number format"
    )
    private String idNumber;

    @ExcelProperty("Landline Phone")
    @MutualExclusive(fields = {"mobilePhone"}, message = "Only one of landline phone or mobile phone can be provided")
    private String landlinePhone;

    @ExcelProperty("Mobile Phone")
    private String mobilePhone;

    @ExcelProperty("Password")
    private String password;

    @ExcelProperty("Confirm Password")
    @FieldsMatch(field = "password", message = "Passwords do not match")
    private String confirmPassword;

    @ExcelProperty("Payment Method")
    private String paymentMethod;

    @ExcelProperty("Bank Name")
    @AllowedValuesIf(
        dependField = "paymentMethod",
        dependValue = "Bank Transfer",
        allowedValues = {"ICBC", "CCB", "ABC", "BOC", "CMB"},
        message = "Only supported banks may be selected for Bank Transfer"
    )
    private String bankName;

    @ExcelProperty("Min Price")
    private BigDecimal minPrice;

    @ExcelProperty("Max Price")
    private BigDecimal maxPrice;

    @ExcelProperty("Unit Price")
    private BigDecimal unitPrice;

    @ExcelProperty("Quantity")
    private Integer quantity;

    @ExcelProperty("Total Amount")
    private BigDecimal totalAmount;

    @ExcelProperty("Start Date")
    private Date startDate;

    @ExcelProperty("End Date")
    private Date endDate;
}
```

::: tip Performance Optimization
Internally, the cross-field validator caches class metadata and field accessors via `CrossValidationMetadataCache` and `FieldAccessorCache`, keeping reflection overhead minimal even when importing tens of thousands of rows.
:::
