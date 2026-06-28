# 自定义样式

可以自定义表头和内容的样式。

## 基本用法

```java
@GetMapping("/export-styled")
@ExportExcel(
    name = "用户列表",
    sheets = @Sheet(sheetName = "用户信息"),
    writeHandler = {CustomStyleHandler.class}  // 自定义样式处理器
)
public List<UserDTO> exportStyled() {
    return userService.findAll();
}
```

通过实现 FastExcel 的 `WriteHandler` 接口来自定义样式处理器，可以设置字体、背景色、边框等样式属性。

