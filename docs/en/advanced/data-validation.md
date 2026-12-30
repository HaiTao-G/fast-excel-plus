---
title: Data Validation
outline: [2, 3]
---

# Data Validation

`@ExcelValidation` adds native Excel data validation rules to specified columns in exported workbooks (especially import templates). It supports dropdown lists, numeric ranges, integers, decimals, dates, times, text length limits, custom formulas, and input-only prompts to enforce data entry standards.

It also includes built-in **internationalization (i18n) and dynamic dropdown options**: supporting `{key}` placeholder translation, dynamic retrieval via `ValidationOptionsProvider`, programmatic `.validationOptions(...)` overrides, automatic reuse of `@ExcelDict` / `@ExcelMap` / `@ExcelEnum` labels on the same field, and automatic fallback to a hidden sheet when options exceed 255 characters or contain commas (compatible with SXSSF streaming mode).

## Entity Configuration Example

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataValidationDTO {

    // 1. Text length validation
    @ExcelProperty(value = "Name", index = 0)
    @ExcelValidation(
        type = ValidationType.TEXT_LENGTH,
        minLength = 2,
        maxLength = 10,
        errorMessage = "Name must be between 2 and 10 characters",
        promptMessage = "Please enter a name between 2 and 10 characters",
        showPromptBox = true
    )
    private String name;

    // 2. Dropdown list validation
    @ExcelProperty(value = "Gender", index = 1)
    @ExcelValidation(
        type = ValidationType.LIST,
        options = { "Male", "Female" },
        errorMessage = "Gender must be Male or Female",
        promptMessage = "Please select a gender",
        showPromptBox = true
    )
    private String gender;

    // 3. Integer range validation
    @ExcelProperty(value = "Age", index = 2)
    @ExcelValidation(
        type = ValidationType.INTEGER,
        min = 18,
        max = 65,
        errorMessage = "Age must be between 18 and 65",
        promptMessage = "Please enter an integer between 18 and 65",
        showPromptBox = true
    )
    private Integer age;

    // 4. Decimal range validation
    @ExcelProperty(value = "Salary", index = 3)
    @ExcelValidation(
        type = ValidationType.DECIMAL,
        min = 3000.0,
        max = 50000.0,
        errorMessage = "Salary must be between 3000 and 50000",
        promptMessage = "Please enter a number between 3000 and 50000",
        showPromptBox = true
    )
    private Double salary;

    // 5. Date format validation (with dateFormat)
    @ExcelProperty(value = "Hire Date", index = 4)
    @ExcelValidation(
        type = ValidationType.DATE,
        dateFormat = "yyyy-MM-dd",
        errorMessage = "Please enter a valid date",
        promptMessage = "Please enter a date in yyyy-MM-dd format",
        showPromptBox = true
    )
    private LocalDate hireDate;

    // 6. Any value (shows an input prompt when the cell is selected without blocking input)
    @ExcelProperty(value = "Email", index = 5)
    @ExcelValidation(
        type = ValidationType.ANY,
        promptTitle = "Email Format Tip",
        promptMessage = "Please enter a valid email address, e.g., example@company.com",
        showPromptBox = true,
        showErrorBox = false
    )
    private String email;
}
```

## Export Usage

Once entity fields are annotated with `@ExcelValidation`, `ExcelExportEngine` **automatically detects and registers `ExcelValidationWriteHandler`**. By default, validation applies from row `1` to row `65535`, and you can customize the row range as needed.

### 1. Declarative Annotation (Default Range and Custom Range)

```java
// Default validation range (row 1 to row 65535)
@GetMapping("/validation")
@ExportExcel(
    name = "Employee-Info-Data-Validation",
    sheets = @Sheet(sheetName = "Employee Info")
)
public List<DataValidationDTO> validationExport() {
    return testDataService.generateDataValidationData(10);
}

// Custom validation row range via validationStartRow / validationEndRow on @Sheet
@GetMapping("/validation-custom")
@ExportExcel(
    name = "Employee-Info-Custom-Validation",
    sheets = @Sheet(
        sheetName = "Employee Info",
        validationStartRow = 1,
        validationEndRow = 1000
    )
)
public List<DataValidationDTO> validationCustomExport() {
    return testDataService.generateDataValidationData(10);
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

```java
FastExcelPlus.export(employees)
    .dataClass(DataValidationDTO.class)
    .sheetName("Employee Info")
    .validationStartRow(1)
    .validationEndRow(1000)
    .writeTo(outputStream);
```

## I18n and Dynamic Dropdown Options

For multilingual export templates or options sourced from a database/dictionary service, `@ExcelValidation` provides 4-tier dropdown option resolution and unified `{key}` placeholder translation:

### 1. `{key}` Placeholder I18n (Options, Error Boxes, and Prompt Boxes)

Consistent with `I18nHeaderCellWriteHandler`, simply use `{message.key}` placeholders in `options`, `errorTitle`, `errorMessage`, `promptTitle`, and `promptMessage`:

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

- **Spring environment**: Automatically resolves keys using the container's `MessageSource` for the active `Locale` (preferring `.locale(...)`, falling back to `LocaleContextHolder.getLocale()`); unresolved keys retain their original text.
- **Non-Spring plain Java environment**: Supply a custom resolver via `.i18nResolver(key -> resourceBundle.getString(key))`.

### 2. Dynamic Multilingual Options via `ValidationOptionsProvider`

Ideal when options come from a database, multilingual dictionary table, or remote API. In a Spring environment, the provider is resolved from the Spring container first; in non-Spring environments, it falls back to no-arg instantiation:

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

// Entity configuration
@ExcelProperty("Country")
@ExcelValidation(
    type = ValidationType.LIST,
    optionsProvider = CountryOptionsProvider.class,
    optionsKey = "country"
)
private String country;
```

### 3. Programmatic `.validationOptions(...)` and Automatic Reuse of Mapping Annotations

- **Programmatic override** (highest priority; key matches `optionsKey` or the field name):

```java
FastExcelPlus.export(rows)
    .dataClass(I18nDataValidationDTO.class)
    .locale(Locale.US)
    .validationOptions("country", Arrays.asList("Germany", "France", "United Kingdom"))
    .mapping("dept", deptI18nMap)
    .writeTo(outputStream);
```

- **Automatic reuse of same-field mapping annotations**: When `type = ValidationType.LIST` and none of `validationOptions` / `optionsProvider` / `options` is configured, display labels are automatically extracted from `@ExcelDict` (requires implementing `DictService#getLabels(dictType)`), `@ExcelMap`, or `@ExcelEnum` on the same field, ensuring cell values and dropdown lists stay strictly consistent in language.

### 4. Resolution Priority and 255-Character Hidden-Sheet Fallback

- **Dropdown option resolution priority**: Programmatic `validationOptions` > `optionsProvider` > static `options` > same-field `@ExcelDict` / `@ExcelMap` / `@ExcelEnum` labels. Final results automatically filter blank items, resolve `{key}` translations, and deduplicate while preserving order.
- **Length and comma protection**: When the combined length of dropdown options exceeds Excel's 255-character limit, or when any option contains a comma `,`, the framework automatically creates a hidden dictionary sheet (`_fep_validation_dict`) in the workbook and switches to a formula reference (e.g., `'_fep_validation_dict'!$A$1:$A$150`). This is compatible with `SXSSF` streaming mode and does not require switching to `inMemory(true)`.
- **Multi-level header default start row**: When `validationStartRow` is not explicitly specified, validation automatically starts at the first data row immediately following the sheet's header rows.

## `@ExcelValidation` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `type` | Validation type: `LIST`, `NUMBER_RANGE`, `INTEGER`, `DECIMAL`, `DATE`, `TIME`, `TEXT_LENGTH`, `FORMULA`, `ANY` | `ValidationType` | Required |
| `options` | Dropdown list options array (supports `{key}` i18n placeholders); used when `type = ValidationType.LIST` | `String[]` | `{}` |
| `optionsProvider` | Dynamic dropdown options provider class (Spring Bean preferred, returns options by `Locale`); used when `type = ValidationType.LIST` | `Class<? extends ValidationOptionsProvider>` | `NoneOptionsProvider.class` |
| `optionsKey` | Dynamic dropdown options key (used with `.validationOptions(key, list)` or `optionsProvider`; defaults to the field name if blank) | `String` | `""` |
| `min` | Minimum allowed value; used when `type` is `NUMBER_RANGE`, `INTEGER`, or `DECIMAL` | `double` | `Double.MIN_VALUE` |
| `max` | Maximum allowed value; used when `type` is `NUMBER_RANGE`, `INTEGER`, or `DECIMAL` | `double` | `Double.MAX_VALUE` |
| `minLength` | Minimum allowed text length; used when `type = ValidationType.TEXT_LENGTH` | `int` | `0` |
| `maxLength` | Maximum allowed text length; used when `type = ValidationType.TEXT_LENGTH` | `int` | `Integer.MAX_VALUE` |
| `dateFormat` | Date or time format; used when `type` is `DATE` or `TIME` | `String` | `"yyyy-MM-dd"` |
| `formula` | Custom validation formula (e.g., `"{current_cell}>=18"`); used when `type = ValidationType.FORMULA` | `String` | `""` |
| `errorMessage` | Error message shown in the popup dialog when invalid data is entered | `String` | `"输入的数据无效"` |
| `errorTitle` | Title of the error alert dialog | `String` | `"数据验证错误"` |
| `promptMessage` | Input prompt message shown when the cell is selected | `String` | `""` |
| `promptTitle` | Title of the input prompt box | `String` | `"输入提示"` |
| `showErrorBox` | Whether to show the error alert dialog (`true` blocks invalid input; `false` does not block) | `boolean` | `true` |
| `showPromptBox` | Whether to show the input prompt box when the cell is selected | `boolean` | `false` |
| `enabled` | Whether validation is enabled for this field; set to `false` to temporarily disable | `boolean` | `true` |

## Validation Range Configuration (`@Sheet` / Programmatic)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `@Sheet(validationStartRow)` | Validation starting row index (0-based; `-1` uses the default `1`, i.e., the first data row) | `int` | `-1` |
| `@Sheet(validationEndRow)` | Validation ending row index (0-based; `-1` uses the default `65535`) | `int` | `-1` |
| `FastExcelPlusBuilder.validationStartRow(int)` | Programmatically set the validation starting row for the current sheet | `int` | `-1` |
| `FastExcelPlusBuilder.validationEndRow(int)` | Programmatically set the validation ending row for the current sheet | `int` | `-1` |
| `FastExcelPlusBuilder.validationOptions(String, Collection/String...)` | Programmatically pass dynamic dropdown options (higher priority than `optionsProvider` and static `options`) | `(String, Collection<String>)` | Empty Map |
| `FastExcelPlusBuilder.locale(Locale)` | Explicitly specify the export locale (for async tasks or non-Spring i18n text and dynamic option resolution) | `Locale` | `null` (defaults to `LocaleContextHolder` / system default) |
| `FastExcelPlusBuilder.i18nResolver(UnaryOperator<String>)` | Custom `{key}` placeholder resolver (for non-Spring environments or overriding the default `MessageSource`) | `UnaryOperator<String>` | `null` |

## `ValidationType` Enum Reference

| Enum Value | Description |
| :--- | :--- |
| `LIST` | Dropdown list selection (paired with `options`) |
| `NUMBER_RANGE` | General numeric range restriction (paired with `min` / `max`) |
| `INTEGER` | Integer range restriction (paired with `min` / `max`) |
| `DECIMAL` | Decimal range restriction (paired with `min` / `max`) |
| `DATE` | Date format validation (paired with `dateFormat`) |
| `TIME` | Time format validation (paired with `dateFormat`) |
| `TEXT_LENGTH` | Text character length restriction (paired with `minLength` / `maxLength`) |
| `FORMULA` | Custom Excel formula validation (paired with `formula`) |
| `ANY` | Allows any value; commonly paired with `showPromptBox = true` to display input guidance only |
