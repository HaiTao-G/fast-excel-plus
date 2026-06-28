# 字典转换

支持字典值与标签的自动转换。

## 基本使用

```java
@Data
public class UserDTO {
    @ExcelProperty("状态")
    @ExcelDict(dictType = "user_status")
    private Integer status;  // 数据库存储 1, 2, 3
}
```

导出时会自动将 `1` 转换为 `启用`，`2` 转换为 `禁用` 等标签文本。导入时会反向转换。

## 实现 DictService

需要实现 `DictService` 接口来提供字典数据并注册为 Spring Bean：

```java
@Component
public class DictServiceImpl implements DictService {
    @Override
    public String getLabel(String dictType, String dictValue) {
        // 根据字典类型和值获取标签
        return dictRepository.getLabel(dictType, dictValue);
    }

    @Override
    public String getValue(String dictType, String dictLabel) {
        // 根据字典类型和标签获取值
        return dictRepository.getValue(dictType, dictLabel);
    }
}
```

