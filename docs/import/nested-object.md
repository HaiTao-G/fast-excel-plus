# 嵌套对象导入

使用 `NestedObjectReadConverter` 可以在导入时自动填充嵌套对象字段。

## 示例

```java
@Data
public class EmployeeImportDTO {
    @ExcelProperty("员工ID")
    private Long id;

    @ExcelProperty("员工姓名")
    private String name;

    // 导入时自动创建 Department 对象并设置 name 字段
    @ExcelProperty(value = "部门名称", converter = NestedObjectReadConverter.class)
    @NestedProperty("name")
    private Department department;

    // 支持多层嵌套
    @ExcelProperty(value = "直属领导", converter = NestedObjectReadConverter.class)
    @NestedProperty("leader.name")
    private Department department2;
}
```

## 如何进行嵌套对象导入

配置了 `@NestedProperty` 后，框架在导入时会自动反序列化并组装嵌套的对象。

### 1. 注解模式（推荐）

只需在 Controller 方法上使用 `@ImportExcel`：

```java
@PostMapping("/import")
public ResponseEntity<?> importEmployees(@ImportExcel List<EmployeeImportDTO> employees) {
    employeeService.save(employees);
    return ResponseEntity.ok("导入成功");
}
```

### 2. 编程式模式

在非 Web 环境下，可以使用 `FastExcel` 进行同步读取：

```java
List<EmployeeImportDTO> data = FastExcel.read(file.getInputStream(), EmployeeImportDTO.class, null)
    .registerConverter(new NestedObjectConverter()) // 注册嵌套对象转换器
    .sheet()
    .doReadSync();
```

::: tip 说明
- `NestedObjectReadConverter` 会自动创建嵌套对象实例
- 支持多层嵌套路径（如 `leader.name`）
- 自动进行类型转换（String、Integer、Long、Double、Boolean等）
:::

