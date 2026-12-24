---
title: 嵌套对象导出
outline: [2, 3]
---

# 嵌套对象导出

在实际业务中，DTO 往往包含嵌套对象、集合或 `Map`。`fast-excel-plus` 提供两种互补的注解方案来应对嵌套结构导出：

| 注解 | 适用场景 | 特点 |
| :--- | :--- | :--- |
| `@NestedProperty` | 从嵌套对象、集合、数组中**按路径精准提取**单个字段值 | 支持 `a.b.c`、集合索引 `[0]`、集合拼接 `[*]`、`Map` 键访问 |
| `@FlattenProperty` | 将嵌套对象的所有字段**自动展开**为多列 | 无需逐一编写字段，支持统一前缀/后缀与递归展开 |

---

## 一、`@NestedProperty` 精准路径提取

支持点号路径、集合索引、通配符拼接及 `Map` 键值提取，配合 `NestedObjectConverter` 使用（框架会在导出时自动注册该转换器，也可显式指定）：

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NestedPropertyExampleDTO {

    @ExcelProperty("员工ID")
    private Long id;

    @ExcelProperty("员工姓名")
    private String name;

    // 1. 单层嵌套对象
    @ExcelProperty(value = "部门名称", converter = NestedObjectConverter.class)
    @NestedProperty("name")
    private Department department;

    @ExcelProperty(value = "部门编码", converter = NestedObjectConverter.class)
    @NestedProperty(value = "code", nullValue = "未分配")
    private Department department2;

    // 2. 多层嵌套对象
    @ExcelProperty(value = "直属领导", converter = NestedObjectConverter.class)
    @NestedProperty(value = "leader.name", nullValue = "暂无")
    private Department department3;

    @ExcelProperty(value = "领导电话", converter = NestedObjectConverter.class)
    @NestedProperty(value = "leader.phone", nullValue = "-")
    private Department department4;

    // 3. 集合索引与通配符拼接
    @ExcelProperty(value = "主要技能", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[0]", nullValue = "无")
    private List<String> mainSkill;

    @ExcelProperty(value = "所有技能", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[*]", separator = ",", maxJoinSize = 5)
    private List<String> allSkills;

    // 4. Map 键访问
    @ExcelProperty(value = "工作城市", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[city]", nullValue = "-")
    private Map<String, Object> city;

    @ExcelProperty(value = "入职年份", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[joinYear]", nullValue = "-")
    private Map<String, Object> joinYear;
}
```

### `@NestedProperty` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `value` | 嵌套字段路径表达式，支持对象字段（`dept.name`）、集合索引（`depts[0].name`）、集合全部拼接（`depts[*].name`）、Map 键（`properties[key]` 或 `properties.key`）、数组索引（`tags[0]`） | `String` | 必填 |
| `nullValue` | 当嵌套对象为 `null` 或目标字段值为 `null` 时的默认显示值 | `String` | `""` |
| `separator` | 当使用 `[*]` 拼接集合所有元素时的分隔符 | `String` | `","` |
| `ignoreException` | 是否忽略嵌套路径访问异常（`true` 返回 `nullValue`，`false` 抛出异常） | `boolean` | `true` |
| `maxJoinSize` | 使用 `[*]` 拼接集合元素时的最大拼接数量，`0` 表示不限制 | `int` | `0` |

---

## 二、`@FlattenProperty` 对象自动展开

当希望将嵌套对象中所有标注了 `@ExcelProperty` 的字段直接展开为多列时，使用 `@FlattenProperty`。支持通过 `prefix` / `suffix` 避免多字段同名冲突，也支持 `recursive = true` 进行多层递归展开：

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FlattenPropertyExampleDTO {

    @ExcelProperty("员工ID")
    private Long id;

    @ExcelProperty("员工姓名")
    private String name;

    @ExcelProperty("年龄")
    private Integer age;

    // 自动展开部门的所有 @ExcelProperty 字段
    @FlattenProperty(prefix = "部门-")
    @ExcelIgnore
    private Department department;

    // 自动展开上级部门的所有字段，使用不同前缀避免表头冲突
    @FlattenProperty(prefix = "上级部门-")
    @ExcelIgnore
    private Department parentDept;

    // 递归展开（会自动展开 department 内部的 leader 对象）
    @FlattenProperty(prefix = "主管-", recursive = true, maxDepth = 2)
    @ExcelIgnore
    private Department managerDept;
}
```

假设 `Department` 中标注了 `@ExcelProperty("编码")` 与 `@ExcelProperty("名称")`，导出表头将自动展开为：

`员工ID` | `员工姓名` | `年龄` | `部门-编码` | `部门-名称` | `上级部门-编码` | `上级部门-名称` | ...

### `@FlattenProperty` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `prefix` | 展开后的字段表头前缀，用于避免多嵌套对象字段名冲突（如 `"部门-"`） | `String` | `""` |
| `suffix` | 展开后的字段表头后缀 | `String` | `""` |
| `recursive` | 是否递归展开嵌套对象内部同样标注了 `@FlattenProperty` 的字段 | `boolean` | `false` |
| `maxDepth` | 当 `recursive = true` 时的最大递归深度限制 | `int` | `3` |
| `orderOffset` | 字段顺序偏移量（正数向后移动，负数向前移动，`0` 保持原位置） | `int` | `0` |
| `nullStrategy` | 嵌套对象为 `null` 时的处理策略：`EMPTY_STRING`（填空字符串）、`SKIP`（跳过不填充）、`CUSTOM`（使用 `nullValue` 自定义值） | `FlattenProperty.NullStrategy` | `NullStrategy.EMPTY_STRING` |
| `nullValue` | 自定义 `null` 值，当 `nullStrategy = NullStrategy.CUSTOM` 时生效 | `String` | `""` |

---

## 三、导出调用方式

`@NestedProperty` 和 `@FlattenProperty` 均由 `ExcelExportEngine` 自动识别处理，声明式与编程式写法均开箱即用。

### 1. 声明式注解（`@ExportExcel`）

```java
@GetMapping("/nested-property")
@ExportExcel(
    name = "嵌套对象示例",
    sheets = @Sheet(sheetName = "员工信息")
)
public List<NestedPropertyExampleDTO> nestedPropertyExport() {
    return testDataService.generateNestedPropertyExamples(10);
}

@GetMapping("/flatten-property")
@ExportExcel(
    name = "对象展开示例",
    sheets = @Sheet(sheetName = "员工信息")
)
public List<FlattenPropertyExampleDTO> flattenPropertyExport() {
    return testDataService.generateFlattenPropertyExamples(10);
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

```java
// @NestedProperty 编程式导出
FastExcelPlus.export(nestedList)
    .dataClass(NestedPropertyExampleDTO.class)
    .sheetName("员工信息")
    .writeTo(outputStream);

// @FlattenProperty 编程式导出
FastExcelPlus.export(flattenList)
    .dataClass(FlattenPropertyExampleDTO.class)
    .sheetName("员工信息")
    .writeTo(outputStream);
```
