# 数据脱敏

支持手机号、身份证等敏感数据脱敏。

## 基本使用

```java
@Data
public class UserDTO {
    @ExcelProperty("姓名")
    private String name;

    @ExcelProperty("手机号")
    @Desensitize(type = DesensitizeType.MOBILE)
    private String mobile;

    @ExcelProperty("身份证号")
    @Desensitize(type = DesensitizeType.ID_CARD)
    private String idCard;

    @ExcelProperty("邮箱")
    @Desensitize(type = DesensitizeType.EMAIL)
    private String email;
}
```

::: tip 说明
使用 `@Desensitize` 注解标记需要脱敏的字段，通过 `type` 属性指定脱敏类型。
:::

