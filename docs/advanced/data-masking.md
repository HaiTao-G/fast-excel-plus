# 数据脱敏

在导出包含手机号、身份证号、银行卡号、邮箱等敏感信息的 Excel 时，可以通过 `@Desensitize` 配合 `DesensitizeConverter` 自动完成脱敏处理。

::: warning 重要提示
数据脱敏**仅在导出时生效**（导入时保留原值），且字段上的 `@ExcelProperty` **必须指定** `converter = DesensitizeConverter.class`！
:::

## 基本使用

```java
@Data
public class UserDTO {

    @ExcelProperty(value = "姓名", converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.NAME)
    private String name;

    @ExcelProperty(value = "手机号", converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.MOBILE_PHONE)
    private String mobile;

    @ExcelProperty(value = "身份证号", converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.ID_CARD)
    private String idCard;

    @ExcelProperty(value = "邮箱", converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.EMAIL)
    private String email;

    // 自定义脱敏：保留前 2 位、后 3 位，使用 # 作为掩码
    @ExcelProperty(value = "工号", converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.CUSTOM, prefixKeep = 2, suffixKeep = 3, maskChar = "#")
    private String empNo;
}
```

## 内置脱敏类型（`DesensitizeType`）

| 枚举值 | 说明 | 默认规则 | 脱敏示例 |
| :--- | :--- | :--- | :--- |
| `MOBILE_PHONE` | 手机号 | 保留前 3 位、后 4 位 | `138****1234` |
| `ID_CARD` | 身份证号 | 保留前 6 位、后 4 位 | `110101********1234` |
| `EMAIL` | 邮箱 | 保留前缀第 1 位及 `@` 后域名 | `a***@example.com` |
| `BANK_CARD` | 银行卡号 | 保留前 6 位、后 4 位 | `622202******1234` |
| `NAME` | 姓名 | 保留姓氏，名字用 `*` 替换 | `张*`、`欧阳**` |
| `ADDRESS` | 地址 | 保留前 6 位，详细地址掩码 | `北京市海淀区****` |
| `FIXED_PHONE` | 固定电话 | 保留前 3 位、后 2 位 | `010****12` |
| `CAR_LICENSE` | 车牌号 | 保留前 2 位、后 1 位 | `京A****1` |
| `CUSTOM` | 自定义 | 按 `prefixKeep` / `suffixKeep` / `maskChar` 规则处理 | 自定义 |

## `@Desensitize` 注解属性

| 属性 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `type` | `DesensitizeType` | 必填 | 脱敏类型枚举 |
| `prefixKeep` | `int` | `0` | 保留前几位（`CUSTOM` 模式生效） |
| `suffixKeep` | `int` | `0` | 保留后几位（`CUSTOM` 模式生效） |
| `maskChar` | `String` | `"*"` | 掩码替换字符 |
| `enabled` | `boolean` | `true` | 是否启用脱敏 |
