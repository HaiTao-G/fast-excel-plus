# 数据验证

为 Excel 列添加数据验证规则，限制用户输入，确保数据质量。

## 支持的验证类型

- 下拉列表（LIST）
- 数值范围（NUMBER_RANGE、INTEGER、DECIMAL）
- 日期验证（DATE、TIME）
- 文本长度（TEXT_LENGTH）
- 自定义公式（FORMULA）

## 基本使用

```java
@Data
public class EmployeeDTO {
    @ExcelProperty("姓名")
    @ExcelValidation(
        type = ValidationType.TEXT_LENGTH,
        minLength = 2,
        maxLength = 10,
        errorMessage = "姓名长度必须在2-10个字符之间",
        promptMessage = "请输入2-10个字符的姓名",
        showPromptBox = true
    )
    private String name;

    @ExcelProperty("性别")
    @ExcelValidation(
        type = ValidationType.LIST,
        options = {"男", "女"},
        errorMessage = "性别只能选择：男、女"
    )
    private String gender;

    @ExcelProperty("年龄")
    @ExcelValidation(
        type = ValidationType.INTEGER,
        min = 18, max = 65,
        errorMessage = "年龄必须在18-65之间"
    )
    private Integer age;
}
```

## 如何使用验证规则

在实体类字段上配置了 `@ExcelValidation` 后，无论使用注解模式还是编程式模式，框架都会**自动识别并应用**验证规则。

### 1. 注解模式（推荐）

只需在 Controller 方法上标注 `@ExportExcel` 即可，框架会自动完成 `ExcelValidationWriteHandler` 的注册与应用：

```java
@GetMapping("/export")
@ExportExcel(name = "员工列表", sheets = @Sheet(sheetName = "员工信息"))
public List<EmployeeDTO> exportEmployees() {
    return employeeService.findAll();
}
```

### 2. 编程式模式

使用 `FastExcelPlus` 导出时，也会自动注册并应用实体类上的数据校验注解：

```java
FastExcelPlus.export(employees)
    .dataClass(EmployeeDTO.class)
    .sheetName("员工信息")
    .writeTo(response.getOutputStream());
```

## 注解属性说明

| 属性 | 类型 | 说明 | 默认值 |
|------|------|------|--------|
| type | ValidationType | 验证类型 | - |
| options | String[] | 下拉列表选项 | [] |
| min | double | 最小值 | Double.MIN_VALUE |
| max | double | 最大值 | Double.MAX_VALUE |
| minLength | int | 最小长度 | 0 |
| maxLength | int | 最大长度 | Integer.MAX_VALUE |
| errorMessage | String | 错误提示消息 | "输入的数据无效" |
| showPromptBox | boolean | 是否显示输入提示 | false |

