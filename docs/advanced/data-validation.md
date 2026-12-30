---
title: 数据验证
outline: [2, 3]
---

# 数据验证

`@ExcelValidation` 用于在导出的 Excel（尤其是导入模板）中为指定列添加原生数据验证规则，支持下拉列表、数值范围、整数、小数、日期、时间、文本长度、自定义公式及纯输入提示，有效约束用户填写规范。

同时内置**国际化与动态下拉选项**能力：支持 `{key}` 占位符翻译、`ValidationOptionsProvider` 动态拉取、编程式 `.validationOptions(...)` 传参、自动复用同字段 `@ExcelDict` / `@ExcelMap` / `@ExcelEnum` 标签，以及超 255 字符 / 含逗号选项自动降级隐藏 Sheet（兼容 SXSSF 流式模式）。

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

## 国际化与动态下拉选项

针对多语言导出模板或选项来自数据库/字典中心的场景，`@ExcelValidation` 提供 4 级下拉选项解析与统一 `{key}` 占位符文案翻译：

### 1. `{key}` 占位符国际化（覆盖选项、错误框与提示框）

与表头国际化 `I18nHeaderCellWriteHandler` 保持一致，在 `options`、`errorTitle`、`errorMessage`、`promptTitle`、`promptMessage` 中使用 `{message.key}` 占位符即可：

```java
@ExcelProperty("{col.gender}")
@ExcelValidation(
    type = ValidationType.LIST,
    options = {"{gender.male}", "{gender.female}"},
    errorTitle = "{validation.error.title}",
    errorMessage = "{validation.gender.error}",
    promptTitle = "{validation.prompt.title}",
    promptMessage = "{validation.gender.prompt}",
    showPromptBox = true
)
private String gender;
```

- **Spring 环境**：自动使用容器中的 `MessageSource` 按当前 `Locale`（优先取 `.locale(...)`，否则取 `LocaleContextHolder.getLocale()`）解析，未命中 key 时保留原文。
- **非 Spring 纯 Java 环境**：通过 `.i18nResolver(key -> resourceBundle.getString(key))` 传入自定义解析函数即可。

### 2. `ValidationOptionsProvider` 动态提供多语言选项

适合选项来自数据库、多语言字典表或远程接口的场景。Spring 环境下优先从容器获取 Bean，非 Spring 环境自动降级为无参实例化：

```java
@Component
public class CountryOptionsProvider implements ValidationOptionsProvider {
    @Override
    public List<String> getOptions(String key, Field field, Locale locale) {
        return Locale.US.equals(locale)
            ? Arrays.asList("China", "United States", "Japan")
            : Arrays.asList("中国", "美国", "日本");
    }
}

// 实体类配置
@ExcelProperty("国家")
@ExcelValidation(
    type = ValidationType.LIST,
    optionsProvider = CountryOptionsProvider.class,
    optionsKey = "country"
)
private String country;
```

### 3. 编程式 `.validationOptions(...)` 与自动复用映射注解

- **编程式直接传入**（优先级最高，key 匹配 `optionsKey` 或字段名）：

```java
FastExcelPlus.export(rows)
    .dataClass(I18nDataValidationDTO.class)
    .locale(Locale.US)
    .validationOptions("country", Arrays.asList("Germany", "France", "United Kingdom"))
    .mapping("dept", deptI18nMap)
    .writeTo(outputStream);
```

- **自动复用同字段映射注解**：当 `type = ValidationType.LIST` 且未配置 `validationOptions` / `optionsProvider` / `options` 时，自动从同字段的 `@ExcelDict`（需实现 `DictService#getLabels(dictType)`）、`@ExcelMap` 或 `@ExcelEnum` 提取全部展示标签作为下拉项，保证单元格值与下拉列表语言严格一致。

### 4. 解析优先级与 255 字符自动隐藏 Sheet 降级

- **下拉选项解析优先级**：编程式 `validationOptions` > `optionsProvider` > 静态 `options` > 同字段 `@ExcelDict` / `@ExcelMap` / `@ExcelEnum` 标签；最终结果统一过滤空项、执行 `{key}` 翻译并去重保序。
- **超长与含逗号保护**：当下拉选项总长度超过 Excel 255 字符上限，或任意选项本身包含逗号 `,` 时，框架会自动在工作簿中创建隐藏字典 Sheet（`_fep_validation_dict`）并改用公式引用（如 `'_fep_validation_dict'!$A$1:$A$150`），兼容 `SXSSF` 流式模式，无需切换 `inMemory(true)`。
- **多级表头默认起始行**：未显式指定 `validationStartRow` 时，自动从当前 Sheet 表头行数之后的首行数据开始生效。

## `@ExcelValidation` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `type` | 验证类型：`LIST`、`NUMBER_RANGE`、`INTEGER`、`DECIMAL`、`DATE`、`TIME`、`TEXT_LENGTH`、`FORMULA`、`ANY` | `ValidationType` | 必填 |
| `options` | 下拉列表可选项数组（支持 `{key}` 占位符国际化），当 `type = ValidationType.LIST` 时使用 | `String[]` | `{}` |
| `optionsProvider` | 动态下拉选项提供者类（Spring Bean 优先，按 `Locale` 返回选项），当 `type = ValidationType.LIST` 时使用 | `Class<? extends ValidationOptionsProvider>` | `NoneOptionsProvider.class` |
| `optionsKey` | 动态下拉选项键名（配合 `.validationOptions(key, list)` 或 `optionsProvider` 使用；留空默认取字段名） | `String` | `""` |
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
| `FastExcelPlusBuilder.validationOptions(String, Collection/String...)` | 编程式传入动态下拉验证选项（优先级高于 `optionsProvider` 与静态 `options`） | `(String, Collection<String>)` | 空 Map |
| `FastExcelPlusBuilder.locale(Locale)` | 显式指定导出语种（用于异步任务或非 Spring 环境的国际化文案与动态选项解析） | `Locale` | `null`（自动取 `LocaleContextHolder` / 系统默认） |
| `FastExcelPlusBuilder.i18nResolver(UnaryOperator<String>)` | 自定义 `{key}` 占位符解析器（非 Spring 环境或覆盖默认 `MessageSource`） | `UnaryOperator<String>` | `null` |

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
