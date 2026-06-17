# Excel加密

支持密码保护 Excel 文件（AES-256 加密）。

## 基本使用

```java
@Data
public class SecureDTO {
    @ExcelProperty("敏感数据")
    private String data;
}

@GetMapping("/export-encrypted")
@ExportExcel(
    name = "加密报表",
    sheets = @Sheet(sheetName = "数据"),
    encryption = @ExcelEncryption(password = "mySecretPassword")
)
public List<SecureDTO> exportEncrypted() {
    return secureService.findAll();
}
```

::: warning 注意
密码保护使用 AES-256 加密，请妥善保管密码。密码丢失后无法恢复文件内容。
:::

