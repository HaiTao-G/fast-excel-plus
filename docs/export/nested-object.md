# 嵌套对象导出

在实际业务中，DTO 往往包含嵌套对象、集合或 `Map`。`fast-excel-plus` 提供两种互补的注解方案来应对嵌套结构导出：

| 注解 | 适用场景 | 特点 |
| :--- | :--- | :--- |
| `@NestedProperty` | 从嵌套对象、集合、数组中**按路径精准提取**单个字段值 | 支持 `a.b.c`、集合索引 `[0]`、集合拼接 `[*]`、`Map` 键访问 |
| `@FlattenProperty` | 将嵌套对象的所有字段**自动展开**为多列 | 无需逐一编写字段，支持统一前缀/后缀 |

---

## 一、`@NestedProperty` 精准路径提取

支持点号路径、集合索引、通配符拼接及 `Map` 键值提取：

```java
@Data
public class EmployeeDTO {

    @ExcelProperty("员工姓名")
    private String name;

    // 1. 单层嵌套
    @ExcelProperty("部门名称")
    @NestedProperty("name")
    private Department department;

    // 2. 多层嵌套
    @ExcelProperty("部门负责人")
    @NestedProperty("leader.name")
    private Department deptForLeader;

    // 3. 集合索引访问
    @ExcelProperty("主要角色")
    @NestedProperty("[0].roleName")
    private List<Role> primaryRole;

    // 4. 集合全部元素拼接
    @ExcelProperty("所有角色")
    @NestedProperty(value = "[*].roleName", separator = "、", maxJoinSize = 5)
    private List<Role> roles;

    // 5. Map 键访问
    @ExcelProperty("所在城市")
    @NestedProperty(value = "[city]", nullValue = "未知")
    private Map<String, Object> extraInfo;
}
```

### `@NestedProperty` 属性说明

| 属性 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `value` | `String` | 必填 | 嵌套路径表达式（对象字段、集合 `[0]` / `[*]`、`Map` `[key]`） |
| `nullValue` | `String` | `""` | 嵌套对象或目标字段为 `null` 时的默认显示值 |
| `separator` | `String` | `","` | 使用 `[*]` 拼接集合元素时的分隔符 |
| `maxJoinSize` | `int` | `0` | 集合拼接最大元素数量，`0` 表示不限制 |
| `ignoreException` | `boolean` | `true` | 路径访问异常时是否忽略并返回 `nullValue` |

---

## 二、`@FlattenProperty` 对象自动展开

当希望将嵌套对象中所有标注了 `@ExcelProperty` 的字段直接展开为多列时，使用 `@FlattenProperty`：

```java
@Data
public class EmployeeFlattenDTO {

    @ExcelProperty("员工ID")
    private Long id;

    @ExcelProperty("员工姓名")
    private String name;

    @FlattenProperty(prefix = "部门-")
    private Department department;
}

@Data
public class Department {
    @ExcelProperty("名称")
    private String name;

    @ExcelProperty("编码")
    private String code;
}
```

**导出表头效果**：`员工ID` | `员工姓名` | `部门-名称` | `部门-编码`

::: tip 编程式同样支持
`@NestedProperty` 和 `@FlattenProperty` 在 `FastExcelPlus.export(list)` 编程式导出中会自动生效，无需额外配置。
:::
