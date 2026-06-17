# 快速开始

本节将带你快速上手 fast-excel-plus，从添加依赖到完成第一次导入导出。

## 添加 Maven 依赖

在项目的 `pom.xml` 中添加以下依赖：

```xml
<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.0.0</version>
</dependency>
```

## 创建实体类

使用 `@ExcelProperty` 注解定义 Excel 列与字段的映射关系：

```java
@Data
public class UserDTO {
    @ExcelProperty(value = "用户ID", index = 0)
    private Long id;

    @ExcelProperty(value = "用户名", index = 1)
    private String username;

    @ExcelProperty(value = "邮箱", index = 2)
    private String email;

    @ExcelProperty(value = "创建时间", index = 3)
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
```

## 导出 Excel

在 Controller 方法上添加 `@ExportExcel` 注解，返回数据列表即可自动导出：

```java
@RestController
@RequestMapping("/user")
public class UserController {

    @GetMapping("/export")
    @ExportExcel(
        name = "用户列表",
        sheets = @Sheet(sheetName = "用户信息")
    )
    public List<UserDTO> exportUsers() {
        return userService.findAll();
    }
}
```

访问 `/user/export` 即可下载生成的 Excel 文件。

## 导入 Excel

在方法参数上添加 `@ImportExcel` 注解，即可将上传的 Excel 文件自动解析为对象列表：

```java
@PostMapping("/import")
public ResponseEntity<?> importUsers(@ImportExcel List<UserDTO> users) {
    userService.batchSave(users);
    return ResponseEntity.ok("导入成功");
}
```

上传的 Excel 文件会被自动解析为 `List<UserDTO>`，无需手动读取和转换。
