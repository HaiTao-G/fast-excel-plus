# 嵌套对象导出

支持从嵌套对象、集合、Map 中提取字段值进行导出，以及自动展开嵌套对象的所有字段。

## @FlattenProperty 注解

将嵌套对象的属性展平到 Excel 列中：

```java
@Data
public class EmployeeDTO {
    @ExcelProperty("员工ID")
    private Long id;

    @ExcelProperty("员工姓名")
    private String name;

    @FlattenProperty(prefix = "部门-")
    private Department department;
}

@Data
public class Department {
    private String name;
    private String code;
}
```

导出效果：员工ID | 员工姓名 | 部门-名称 | 部门-编码

