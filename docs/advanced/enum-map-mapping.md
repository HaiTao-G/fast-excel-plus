---
title: 枚举与 Map 双向映射
outline: [2, 3]
---

# 枚举与 Map 统一双向映射

从 **v2.2.0** 起，`fast-excel-plus` 内置了零样板双向映射引擎，统一支持 **`@ExcelEnum`**、**`ExcelEnumValue` 接口**、**`@ExcelMap`（静态内联 / 运行时动态 Map / 自定义 Provider）** 以及 **`@ExcelDict`**。

- **免写 `converter`**：通过 `@ExportExcel`、`@ImportExcel` 或 `FastExcelPlus` 导出/导入时，引擎自动按 Sheet 级隔离注册 `AutoMappingConverter`，**无需**在 `@ExcelProperty` 上手写 `converter = ...`，且同一实体类中的普通字段与自定义全局 `Converter` 完全不受影响。
- **跨类型自适应**：支持 `Integer`、`Long`、`Short`、`Byte`、`Boolean`、`String` 与 `Enum` 类型之间的双向无损转换（例如枚举码值为 `Integer(1)`，导入 DTO 字段定义为 `String` 或 `Integer` 均可自动还原）。
- **多值与未匹配策略**：天然支持分隔符多值转换（如 `"1,2"` <-> `"待支付,已支付"`）及 4 种未匹配兜底策略（`UnmatchedStrategy`）。

---

## 一、枚举双向映射（`@ExcelEnum` & `ExcelEnumValue`）

### 1. 推荐方式：枚举实现 `ExcelEnumValue` 接口（零反射开销）

让业务枚举实现 `io.gitee.mapping.ExcelEnumValue<V>` 接口：
- 若实体字段类型是 `Integer` / `String` 等码值类型：仅需标注 `@ExcelEnum(OrderStatusEnum.class)`；
- 若实体字段类型**本身就是该枚举类**：**甚至无需标注 `@ExcelEnum`**，零注解自动双向转换！

```java
import io.gitee.mapping.ExcelEnumValue;

public enum OrderStatusEnum implements ExcelEnumValue<Integer> {
    PENDING(0, "待支付"),
    PAID(1, "已支付"),
    CANCELLED(2, "已取消");

    private final Integer code;
    private final String desc;

    OrderStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    @Override
    public Integer getExcelValue() {
        return code;
    }

    @Override
    public String getExcelLabel() {
        return desc;
    }
}
```

实体类定义：

```java
@Data
public class OrderExportDTO {

    // 用法 A：数据库码值字段（导出 1 -> "已支付"，导入 "已支付" -> 1）
    @ExcelProperty("订单状态")
    @ExcelEnum(OrderStatusEnum.class)
    private Integer status;

    // 用法 B：字段本身就是实现了 ExcelEnumValue 的枚举（零注解自动双向转换！）
    @ExcelProperty("状态枚举")
    private OrderStatusEnum statusEnum;
}
```

### 2. 适配第三方或历史枚举（无法修改枚举源码实现接口）

通过 `valueField` 和 `labelField` 指定枚举中的字段名或无参 getter 方法名（内部解析一次后永久缓存）：

```java
public enum LegacyPriorityEnum {
    LOW(10, "低优"),
    HIGH(20, "高优");

    private final int code;
    private final String desc;
    // 构造器与 getter ...
}

@Data
public class TaskDTO {
    @ExcelProperty("优先级")
    @ExcelEnum(value = LegacyPriorityEnum.class, valueField = "code", labelField = "desc")
    private Integer priority;
}
```

---

## 二、键值 Map 双向映射（`@ExcelMap` 三种模式）

### 模式 1：注解内联静态键值对

适合是/否、启停状态等固定常量映射，兼容 `Integer`、`String`、`Boolean` 等字段类型（支持通过 `kvSeparator` 自定义键值分隔符）：

```java
@Data
public class UserStatusDTO {

    // Integer 字段：1 <-> "启用"，0 <-> "禁用"
    @ExcelProperty("账号状态")
    @ExcelMap({"1=启用", "0=禁用"})
    private Integer status;

    // Boolean 字段：true <-> "是"，false <-> "否"（支持自定义 kvSeparator）
    @ExcelProperty("是否管理员")
    @ExcelMap(value = {"1:是", "0:否"}, kvSeparator = ":")
    private Boolean admin;
}
```

### 模式 2：运行时动态 Map（数据库实时查询关联表）

适合“部门 ID <-> 部门名称”、“仓库编码 <-> 仓库名”等需要导出/导入前从数据库批量查出映射表的场景：

```java
@Data
public class EmployeeDTO {
    @ExcelProperty("所属部门")
    @ExcelMap(key = "deptMap")
    private Long deptId;
}
```

- **在编程式 `FastExcelPlus` 中传入**（推荐，作用域自动压栈与释放）：

```java
Map<Long, String> deptMap = Map.of(101L, "研发部", 102L, "市场部");

// 编程式导出
FastExcelPlus.export(employees)
    .dataClass(EmployeeDTO.class)
    .mapping("deptMap", deptMap)
    .writeTo(outputStream);

// 编程式导入（自动将 "研发部" 还原为 101L）
List<EmployeeDTO> imported = FastExcelPlus.read(inputStream, EmployeeDTO.class)
    .mapping("deptMap", deptMap)
    .doRead();
```

- **在 Spring MVC `@ExportExcel` / `@ImportExcel` 中传入**（框架拦截器在请求结束时自动清理 `ThreadLocal`）：

```java
@GetMapping("/export")
@ExportExcel(name = "员工列表", sheets = @Sheet(sheetName = "员工"))
public List<EmployeeDTO> exportEmployees() {
    ExcelMappingContext.put("deptMap", deptService.loadIdToNameMap());
    return employeeService.listAll();
}
```

### 模式 3：自定义 `ExcelMappingProvider`（容器 Bean 自动复用 + 作用域缓存）

将映射加载逻辑封装为 `ExcelMappingProvider`（Spring 环境下优先从容器获取 Bean，可注入 Mapper / Redis；**同一次导入或导出作用域内每个 `(provider, key)` 仅调用一次**，避免逐行 N+1 查询）：

```java
@Component
public class RegionMappingProvider implements ExcelMappingProvider {
    @Override
    public Map<?, String> getMapping(String key) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("CN", "中国");
        map.put("US", "美国");
        return map;
    }
}

@Data
public class CustomerDTO {
    @ExcelProperty("国家/地区")
    @ExcelMap(key = "region", provider = RegionMappingProvider.class)
    private String regionCode;
}
```

---

## 三、未匹配策略（`UnmatchedStrategy`）与原生 FastExcel 兼容

`@ExcelEnum`、`@ExcelMap`、`@ExcelDict` 均支持通过 `onUnmatched` 控制遇到未知码值或未知标签时的行为：

| 策略枚举值 | 导出时（Java 值未命中） | 导入时（Excel 文本未命中） |
| :--- | :--- | :--- |
| `KEEP_ORIGINAL`（默认） | 写出原始值的字符串形式 | 尝试直接按目标字段类型转换原文本（无法转换则返回 `null`） |
| `NULL` | 写出空字符串 `""` | 字段置为 `null` |
| `DEFAULT_VALUE` | 写出注解指定的 `defaultValue` | 将 `defaultValue` 转换为目标字段类型 |
| `THROW_EXCEPTION` | 抛出异常并提示不合法的字段与值 | 抛出异常并列出所有合法的可选展示标签 |

::: tip 直调原生 FastExcel 时的用法
若脱离 `FastExcelPlus` / `@ExportExcel` / `@ImportExcel`，直接调用底层 `FastExcel.write(...)` 或 `FastExcel.read(...)`，只需在字段上显式补充 `converter = ExcelMappingConverter.class` 即可获得完全一致的转换能力：
```java
@ExcelProperty(value = "订单状态", converter = ExcelMappingConverter.class)
@ExcelEnum(OrderStatusEnum.class)
private Integer status;
```
:::

---

## 四、核心注解属性速查

### `@ExcelEnum` 属性

| 属性 | 说明 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `value` | 关联的枚举类（字段本身为枚举类型时可省略） | `Class<? extends Enum<?>>` | `NoneEnum.class` |
| `valueField` | 枚举码值字段名或无参方法名（已实现 `ExcelEnumValue` 时无需指定） | `String` | `""` |
| `labelField` | 枚举展示标签字段名或无参方法名（已实现 `ExcelEnumValue` 时无需指定） | `String` | `""` |
| `separator` | 多值分隔符（如 `"1,2"` <-> `"待支付,已支付"`） | `String` | `","` |
| `onUnmatched` | 未匹配处理策略 | `UnmatchedStrategy` | `KEEP_ORIGINAL` |
| `defaultValue` | `onUnmatched = DEFAULT_VALUE` 时的兜底默认值 | `String` | `""` |

### `@ExcelMap` 属性

| 属性 | 说明 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `value` | 静态内联键值对数组，如 `{"1=启用", "0=禁用"}` | `String[]` | `{}` |
| `kvSeparator` | 静态键值对的键值分隔符 | `String` | `"="` |
| `key` | 运行时动态映射的命名空间 Key（配合 `.mapping(key, map)`、`ExcelMappingContext` 或 `provider`） | `String` | `""` |
| `provider` | 动态映射提供者类（Spring 环境优先取容器 Bean，同次读写自动缓存） | `Class<? extends ExcelMappingProvider>` | `NoneMappingProvider.class` |
| `separator` | 多值分隔符 | `String` | `","` |
| `onUnmatched` | 未匹配处理策略 | `UnmatchedStrategy` | `KEEP_ORIGINAL` |
| `defaultValue` | `onUnmatched = DEFAULT_VALUE` 时的兜底默认值 | `String` | `""` |
