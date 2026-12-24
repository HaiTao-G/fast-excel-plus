---
title: 数据验证
outline: [2, 3]
---

# 数据验证

`@ExcelValidation` 用于在导出的 Excel（尤其是导入模板）中为指定列添加原生数据验证规则，支持下拉列表、数值范围、整数、小数、日期、时间、文本长度、自定义公式及纯输入提示，有效约束用户填写规范。

## 实体类配置示例

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataValidationDTO {

    // 1. 文本长度验证
    @ExcelProperty(value = "姓名", index = 0)
    @ExcelValidation(
        type = ValidationType.TEXT_LENGTH,
        minLength = 2,
        maxLength = 10,
        errorMessage = "姓名长度必须在2-10个字符之间",
        promptMessage = "请输入2-10个字符的姓名",
        showPromptBox = true
    )
    private String name;

    // 2. 下拉列表验证
    @ExcelProperty(value = "性别", index = 1)
    @ExcelValidation(
        type = ValidationType.LIST,
        options = { "男", "女" },
        errorMessage = "性别只能选择：男、女",
        promptMessage = "请选择性别",
        showPromptBox = true
    )
    private String gender;

    // 3. 整数范围验证
    @ExcelProperty(value = "年龄", index = 2)
    @ExcelValidation(
        type = ValidationType.INTEGER,
        min = 18,
        max = 65,
        errorMessage = "年龄必须在18-65之间",
        promptMessage = "请输入18-65之间的整数",
        showPromptBox = true
    )
    private Integer age;

    // 4. 小数范围验证
    @ExcelProperty(value = "工资", index = 3)
    @ExcelValidation(
        type = ValidationType.DECIMAL,
        min = 3000.0,
        max = 50000.0,
        errorMessage = "工资必须在3000-50000之间",
        promptMessage = "请输入3000-50000之间的数值",
        showPromptBox = true
    )
    private Double salary;

    // 5. 日期格式验证（配合 dateFormat）
    @ExcelProperty(value = "入职日期", index = 4)
    @ExcelValidation(
        type = ValidationType.DATE,
        dateFormat = "yyyy-MM-dd",
        errorMessage = "请输入有效的日期格式",
        promptMessage = "请输入日期，格式：yyyy-MM-dd",
        showPromptBox = true
    )
    private LocalDate hireDate;

    // 6. 任意值（仅用于单元格选中时展示填写提示，不阻止输入）
    @ExcelProperty(value = "邮箱", index = 5)
    @ExcelValidation(
        type = ValidationType.ANY,
        promptTitle = "邮箱格式提示",
        promptMessage = "请输入有效的邮箱地址，例如：example@company.com",
        showPromptBox = true,
        showErrorBox = false
    )
    private String email;
}
```

## 导出调用方式

实体字段标注 `@ExcelValidation` 后，`ExcelExportEngine` 会**自动检测并注册 `ExcelValidationWriteHandler`**；默认验证范围为第 `1` 行至第 `65535` 行，也可按需自定义起止行。

### 1. 声明式注解（默认范围与自定义范围）

```java
// 默认验证范围（第 1 行 ~ 第 65535 行）
@GetMapping("/validation")
@ExportExcel(
    name = "员工信息-数据验证",
    sheets = @Sheet(sheetName = "员工信息")
)
public List<DataValidationDTO> validationExport() {
    return testDataService.generateDataValidationData(10);
}

// 通过 @Sheet 的 validationStartRow / validationEndRow 自定义验证行范围
@GetMapping("/validation-custom")
@ExportExcel(
    name = "员工信息-自定义验证",
    sheets = @Sheet(
        sheetName = "员工信息",
        validationStartRow = 1,
        validationEndRow = 1000
    )
)
public List<DataValidationDTO> validationCustomExport() {
    return testDataService.generateDataValidationData(10);
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

```java
FastExcelPlus.export(employees)
    .dataClass(DataValidationDTO.class)
    .sheetName("员工信息")
    .validationStartRow(1)
    .validationEndRow(1000)
    .writeTo(outputStream);
```

## `@ExcelValidation` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `type` | 验证类型：`LIST`、`NUMBER_RANGE`、`INTEGER`、`DECIMAL`、`DATE`、`TIME`、`TEXT_LENGTH`、`FORMULA`、`ANY` | `ValidationType` | 必填 |
| `options` | 下拉列表可选项数组，当 `type = ValidationType.LIST` 时使用 | `String[]` | `{}` |
| `min` | 允许的最小值，当 `type` 为 `NUMBER_RANGE`、`INTEGER`、`DECIMAL` 时使用 | `double` | `Double.MIN_VALUE` |
| `max` | 允许的最大值，当 `type` 为 `NUMBER_RANGE`、`INTEGER`、`DECIMAL` 时使用 | `double` | `Double.MAX_VALUE` |
| `minLength` | 允许的最小文本长度，当 `type = ValidationType.TEXT_LENGTH` 时使用 | `int` | `0` |
| `maxLength` | 允许的最大文本长度，当 `type = ValidationType.TEXT_LENGTH` 时使用 | `int` | `Integer.MAX_VALUE` |
| `dateFormat` | 日期或时间格式，当 `type` 为 `DATE`、`TIME` 时使用 | `String` | `"yyyy-MM-dd"` |
| `formula` | 自定义验证公式（如 `"{current_cell}>=18"`），当 `type = ValidationType.FORMULA` 时使用 | `String` | `""` |
| `errorMessage` | 输入无效数据时弹窗显示的错误提示内容 | `String` | `"输入的数据无效"` |
| `errorTitle` | 错误提示弹窗的标题 | `String` | `"数据验证错误"` |
| `promptMessage` | 选中单元格时显示的输入提示内容 | `String` | `""` |
| `promptTitle` | 输入提示框的标题 | `String` | `"输入提示"` |
| `showErrorBox` | 是否显示错误警告弹窗（`true` 阻止无效输入，`false` 不弹窗阻止） | `boolean` | `true` |
| `showPromptBox` | 选中单元格时是否显示输入提示框 | `boolean` | `false` |
| `enabled` | 是否启用当前字段的数据验证规则，设为 `false` 可临时禁用 | `boolean` | `true` |

## 验证范围配置（`@Sheet` / 编程式）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `@Sheet(validationStartRow)` | 数据验证起始行索引（从 `0` 开始，`-1` 表示使用默认值 `1`，即首行数据） | `int` | `-1` |
| `@Sheet(validationEndRow)` | 数据验证结束行索引（从 `0` 开始，`-1` 表示使用默认值 `65535`） | `int` | `-1` |
| `FastExcelPlusBuilder.validationStartRow(int)` | 编程式设置当前 Sheet 的数据验证起始行 | `int` | `-1` |
| `FastExcelPlusBuilder.validationEndRow(int)` | 编程式设置当前 Sheet 的数据验证结束行 | `int` | `-1` |

## `ValidationType` 枚举说明

| 枚举值 | 作用 |
| :--- | :--- |
| `LIST` | 下拉列表选择（配合 `options`） |
| `NUMBER_RANGE` | 通用数值范围限制（配合 `min` / `max`） |
| `INTEGER` | 整数范围限制（配合 `min` / `max`） |
| `DECIMAL` | 小数范围限制（配合 `min` / `max`） |
| `DATE` | 日期格式校验（配合 `dateFormat`） |
| `TIME` | 时间格式校验（配合 `dateFormat`） |
| `TEXT_LENGTH` | 文本字符长度限制（配合 `minLength` / `maxLength`） |
| `FORMULA` | 自定义 Excel 公式校验（配合 `formula`） |
| `ANY` | 允许任意值，常用于搭配 `showPromptBox = true` 仅提供输入引导提示 |
