---
title: Enum & Map Bidirectional Mapping
outline: [2, 3]
---

# Unified Enum & Map Bidirectional Mapping

Starting from **v2.2.0**, `fast-excel-plus` includes a built-in zero-boilerplate bidirectional mapping engine that uniformly supports **`@ExcelEnum`**, the **`ExcelEnumValue` interface**, **`@ExcelMap`** (static inline / runtime dynamic Map / custom Provider), and **`@ExcelDict`**.

- **No manual `converter` required**: When exporting or importing via `@ExportExcel`, `@ImportExcel`, or `FastExcelPlus`, the engine automatically registers `AutoMappingConverter` with Sheet-level isolation. You **do not** need to write `converter = ...` on `@ExcelProperty`, and regular fields or custom global `Converter`s in the same entity class remain completely unaffected.
- **Cross-type adaptation**: Supports lossless bidirectional conversion among `Integer`, `Long`, `Short`, `Byte`, `Boolean`, `String`, and `Enum` types (for example, if an enum code value is `Integer(1)`, an import DTO field typed as either `String` or `Integer` will be restored automatically).
- **Multi-value & unmatched strategies**: Built-in support for delimiter-separated multi-value conversion (e.g., `"1,2"` <-> `"Pending,Paid"`) and 4 fallback strategies for unmatched values (`UnmatchedStrategy`).

---

## 1. Enum Bidirectional Mapping (`@ExcelEnum` & `ExcelEnumValue`)

### 1. Recommended: Implement `ExcelEnumValue` (Zero Reflection Overhead)

Have your business enum implement `io.gitee.mapping.ExcelEnumValue<V>`:
- If the entity field is a code type such as `Integer` or `String`, simply annotate it with `@ExcelEnum(OrderStatusEnum.class)`.
- If the entity field **is the enum type itself**, **you don't even need `@ExcelEnum`**—bidirectional conversion works automatically with zero annotations!

```java
import io.gitee.mapping.ExcelEnumValue;

public enum OrderStatusEnum implements ExcelEnumValue<Integer> {
    PENDING(0, "Pending"),
    PAID(1, "Paid"),
    CANCELLED(2, "Cancelled");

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

Entity class definition:

```java
@Data
public class OrderExportDTO {

    // Usage A: Database code field (export 1 -> "Paid", import "Paid" -> 1)
    @ExcelProperty("Order Status")
    @ExcelEnum(OrderStatusEnum.class)
    private Integer status;

    // Usage B: Field is an enum implementing ExcelEnumValue (automatic bidirectional conversion with zero annotations!)
    @ExcelProperty("Status Enum")
    private OrderStatusEnum statusEnum;
}
```

### 2. Adapting Third-Party or Legacy Enums (Cannot Modify Source to Implement Interface)

Specify the field name or no-arg getter method name in the enum via `valueField` and `labelField` (resolved once internally and cached permanently):

```java
public enum LegacyPriorityEnum {
    LOW(10, "Low"),
    HIGH(20, "High");

    private final int code;
    private final String desc;
    // Constructor and getters ...
}

@Data
public class TaskDTO {
    @ExcelProperty("Priority")
    @ExcelEnum(value = LegacyPriorityEnum.class, valueField = "code", labelField = "desc")
    private Integer priority;
}
```

---

## 2. Key-Value Map Bidirectional Mapping (`@ExcelMap` — Three Modes)

### Mode 1: Inline Static Key-Value Pairs

Ideal for fixed constant mappings such as yes/no or enabled/disabled states. Compatible with `Integer`, `String`, `Boolean`, and other field types (supports customizing the key-value separator via `kvSeparator`):

```java
@Data
public class UserStatusDTO {

    // Integer field: 1 <-> "Enabled", 0 <-> "Disabled"
    @ExcelProperty("Account Status")
    @ExcelMap({"1=Enabled", "0=Disabled"})
    private Integer status;

    // Boolean field: true <-> "Yes", false <-> "No" (supports custom kvSeparator)
    @ExcelProperty("Is Admin")
    @ExcelMap(value = {"1:Yes", "0:No"}, kvSeparator = ":")
    private Boolean admin;
}
```

### Mode 2: Runtime Dynamic Map (Real-Time Database Lookup Tables)

Ideal for scenarios such as "Department ID <-> Department Name" or "Warehouse Code <-> Warehouse Name" where the mapping table is queried in bulk from the database before export/import:

```java
@Data
public class EmployeeDTO {
    @ExcelProperty("Department")
    @ExcelMap(key = "deptMap")
    private Long deptId;
}
```

- **Passing via programmatic `FastExcelPlus`** (recommended; scope is automatically pushed and released):

```java
Map<Long, String> deptMap = Map.of(101L, "Engineering", 102L, "Marketing");

// Programmatic export
FastExcelPlus.export(employees)
    .dataClass(EmployeeDTO.class)
    .mapping("deptMap", deptMap)
    .writeTo(outputStream);

// Programmatic import (automatically restores "Engineering" to 101L)
List<EmployeeDTO> imported = FastExcelPlus.read(inputStream, EmployeeDTO.class)
    .mapping("deptMap", deptMap)
    .doRead();
```

- **Passing in Spring MVC `@ExportExcel` / `@ImportExcel`** (the framework interceptor automatically clears `ThreadLocal` at the end of the request):

```java
@GetMapping("/export")
@ExportExcel(name = "Employee List", sheets = @Sheet(sheetName = "Employees"))
public List<EmployeeDTO> exportEmployees() {
    ExcelMappingContext.put("deptMap", deptService.loadIdToNameMap());
    return employeeService.listAll();
}
```

### Mode 3: Custom `ExcelMappingProvider` (Spring Bean Reuse + Scoped Caching)

Encapsulate mapping loading logic in an `ExcelMappingProvider` (in a Spring environment, the Bean is fetched from the container first, allowing you to inject Mappers or Redis; **each `(provider, key)` is invoked only once per import/export scope**, avoiding row-by-row N+1 queries):

```java
@Component
public class RegionMappingProvider implements ExcelMappingProvider {
    @Override
    public Map<?, String> getMapping(String key) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("CN", "China");
        map.put("US", "United States");
        return map;
    }
}

@Data
public class CustomerDTO {
    @ExcelProperty("Country/Region")
    @ExcelMap(key = "region", provider = RegionMappingProvider.class)
    private String regionCode;
}
```

---

## 3. Unmatched Strategy (`UnmatchedStrategy`) & Native FastExcel Compatibility

`@ExcelEnum`, `@ExcelMap`, and `@ExcelDict` all support `onUnmatched` to control behavior when encountering an unknown code value or display label:

| Strategy Enum Value | On Export (Java Value Not Matched) | On Import (Excel Text Not Matched) |
| :--- | :--- | :--- |
| `KEEP_ORIGINAL` (default) | Writes the string representation of the original value | Attempts to convert the raw text directly to the target field type (returns `null` if conversion fails) |
| `NULL` | Writes an empty string `""` | Sets the field to `null` |
| `DEFAULT_VALUE` | Writes the `defaultValue` specified in the annotation | Converts `defaultValue` to the target field type |
| `THROW_EXCEPTION` | Throws an exception reporting the invalid field and value | Throws an exception listing all valid display labels |

::: tip Usage When Calling Native FastExcel Directly
If you bypass `FastExcelPlus` / `@ExportExcel` / `@ImportExcel` and call the underlying `FastExcel.write(...)` or `FastExcel.read(...)` directly, simply add `converter = ExcelMappingConverter.class` explicitly on the field to get identical conversion behavior:
```java
@ExcelProperty(value = "Order Status", converter = ExcelMappingConverter.class)
@ExcelEnum(OrderStatusEnum.class)
private Integer status;
```
:::

---

## 4. Core Annotation Attribute Reference

### `@ExcelEnum` Attributes

| Attribute | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `value` | Associated enum class (can be omitted when the field itself is an enum type) | `Class<? extends Enum<?>>` | `NoneEnum.class` |
| `valueField` | Enum code field name or no-arg method name (not needed if implementing `ExcelEnumValue`) | `String` | `""` |
| `labelField` | Enum display label field name or no-arg method name (not needed if implementing `ExcelEnumValue`) | `String` | `""` |
| `separator` | Multi-value separator (e.g., `"1,2"` <-> `"Pending,Paid"`) | `String` | `","` |
| `onUnmatched` | Strategy for unmatched values | `UnmatchedStrategy` | `KEEP_ORIGINAL` |
| `defaultValue` | Fallback default value when `onUnmatched = DEFAULT_VALUE` | `String` | `""` |

### `@ExcelMap` Attributes

| Attribute | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `value` | Static inline key-value pairs array, e.g. `{"1=Enabled", "0=Disabled"}` | `String[]` | `{}` |
| `kvSeparator` | Separator between key and value for static pairs | `String` | `"="` |
| `key` | Namespace key for runtime dynamic mapping (used with `.mapping(key, map)`, `ExcelMappingContext`, or `provider`) | `String` | `""` |
| `provider` | Dynamic mapping provider class (prefers Spring Bean in Spring environments; cached per read/write scope) | `Class<? extends ExcelMappingProvider>` | `NoneMappingProvider.class` |
| `separator` | Multi-value separator | `String` | `","` |
| `onUnmatched` | Strategy for unmatched values | `UnmatchedStrategy` | `KEEP_ORIGINAL` |
| `defaultValue` | Fallback default value when `onUnmatched = DEFAULT_VALUE` | `String` | `""` |
