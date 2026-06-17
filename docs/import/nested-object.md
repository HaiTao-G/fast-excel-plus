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

## 导入代码

```java
List<EmployeeImportDTO> data = EasyExcel.read(file.getInputStream(),
    EmployeeImportDTO.class, null)
    .sheet()
    .doReadSync();
```

::: tip 说明
- `NestedObjectReadConverter` 会自动创建嵌套对象实例
- 支持多层嵌套路径（如 `leader.name`）
- 自动进行类型转换（String、Integer、Long、Double、Boolean等）
:::

