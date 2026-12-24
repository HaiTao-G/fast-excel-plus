---
title: 嵌套对象导入
outline: [2, 3]
---

# 嵌套对象导入

使用 `@NestedProperty` 注解配合 `NestedObjectConverter`，可以在导入 Excel 时自动根据路径表达式实例化嵌套对象并填充属性，支持单层嵌套、多层嵌套、集合以及 `Map`。

## 实体定义示例

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NestedPropertyExampleDTO {

    @ExcelProperty("员工ID")
    private Long id;

    @ExcelProperty("员工姓名")
    private String name;

    // 导入时自动创建 Department 实例并填充 name 字段
    @ExcelProperty(value = "部门名称", converter = NestedObjectConverter.class)
    @NestedProperty("name")
    private Department department;

    @ExcelProperty(value = "部门编码", converter = NestedObjectConverter.class)
    @NestedProperty(value = "code", nullValue = "未分配")
    private Department department2;

    // 支持多层嵌套路径，自动逐级创建 Department -> Leader 实例
    @ExcelProperty(value = "直属领导", converter = NestedObjectConverter.class)
    @NestedProperty(value = "leader.name", nullValue = "暂无")
    private Department department3;

    // 支持集合与 Map 还原
    @ExcelProperty(value = "所有技能", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[*]", separator = ",")
    private List<String> allSkills;

    @ExcelProperty(value = "工作城市", converter = NestedObjectConverter.class)
    @NestedProperty(value = "[city]", nullValue = "-")
    private Map<String, Object> city;
}
```

## 导入调用方式

当目标实体类包含 `@NestedProperty` 注解字段时，`ExcelImportEngine` 与 `@ImportExcel` 参数解析器都会**自动检测并注册 `NestedObjectConverter`**，无需手动注册。

### 1. 声明式注解（`@ImportExcel`）

在 Controller 方法参数上标注 `@ImportExcel`：

```java
@PostMapping("/nested-property")
public Map<String, Object> nestedPropertyImport(@ImportExcel List<NestedPropertyExampleDTO> data) {
    Map<String, Object> result = new HashMap<>();
    result.put("success", true);
    result.put("count", data.size());
    result.put("data", data);
    return result;
}
```

### 2. 编程式导入（`FastExcelPlus.read()`）

在非 Web 环境、定时任务或 Service 层中，使用 `FastExcelPlus.read(...)` 同样会自动检测 `@NestedProperty` 并完成嵌套对象组装：

```java
// 直接读取返回数据列表
List<NestedPropertyExampleDTO> list = FastExcelPlus.read(inputStream, NestedPropertyExampleDTO.class)
    .doRead();

// 如需同时获取 JSR-303 校验错误信息
ImportResult<NestedPropertyExampleDTO> result = FastExcelPlus.read(inputStream, NestedPropertyExampleDTO.class)
    .doReadWithResult();
List<NestedPropertyExampleDTO> data = result.getData();
```

## `@NestedProperty` 导入相关属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `value` | 目标嵌套字段路径表达式（如 `"name"`、`"leader.name"`、`"[0]"`、`"[*]"`、`"[city]"`），导入时按路径逐级创建对象并赋值 | `String` | 必填 |
| `nullValue` | 空值占位符；导入时单元格为空或匹配该占位逻辑时配合空值处理 | `String` | `""` |
| `separator` | 集合拆分分隔符；当路径包含 `[*]` 时按此分隔符将单元格字符串拆分为集合元素 | `String` | `","` |
| `ignoreException` | 路径解析或赋值异常时是否忽略（`true` 忽略并继续，`false` 抛出异常） | `boolean` | `true` |
| `maxJoinSize` | 主要用于导出时限制拼接数量（`0` 表示不限制） | `int` | `0` |

::: tip 说明
- 嵌套对象类（如 `Department`、`Leader`）必须提供**无参构造方法**，以便框架反射实例化。
- 转换器会自动进行常见基础类型转换（`String`、`Integer`、`Long`、`Double`、`Boolean`、`BigDecimal` 等）。
:::
