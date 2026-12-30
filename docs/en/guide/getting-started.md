# Getting Started

This guide walks you through setting up fast-excel-plus—from adding the dependency to running your first Excel export and import.

## Add Maven Dependency

Add the following dependency to your `pom.xml`:

```xml
<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.7.0</version>
</dependency>
```

## Create an Entity Class

Use `@ExcelProperty` to define the mapping between Excel columns and Java fields:

```java
@Data
public class UserDTO {
    @ExcelProperty(value = "User ID", index = 0)
    private Long id;

    @ExcelProperty(value = "Username", index = 1)
    private String username;

    @ExcelProperty(value = "Email", index = 2)
    private String email;

    @ExcelProperty(value = "Created At", index = 3)
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
```

## Export Excel

Annotate your controller method with `@ExportExcel` and return a list of data to export automatically:

```java
@RestController
@RequestMapping("/user")
public class UserController {

    @GetMapping("/export")
    @ExportExcel(
        name = "User List",
        sheets = @Sheet(sheetName = "User Info")
    )
    public List<UserDTO> exportUsers() {
        return userService.findAll();
    }
}
```

Requesting `/user/export` will download the generated Excel file.

## Import Excel

Annotate a controller method parameter with `@ImportExcel` to automatically parse an uploaded Excel file into a list of objects:

```java
@PostMapping("/import")
public ResponseEntity<?> importUsers(@ImportExcel List<UserDTO> users) {
    userService.batchSave(users);
    return ResponseEntity.ok("Import successful");
}
```

The uploaded Excel file is automatically parsed into `List<UserDTO>` with no manual reading or conversion required.
