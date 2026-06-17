# 字典转换

支持字典值与标签的自动转换。

## 基本使用

```java
@Data
public class UserDTO {
    @ExcelProperty("状态")
    @ExcelDict(dictCode = "user_status")
    private Integer status;  // 数据库存储 1, 2, 3
}
```

导出时会自动将 `1` 转换为 `启用`，`2` 转换为 `禁用` 等标签文本。导入时会反向转换。

## 实现 DictService

需要实现 `DictService` 接口来提供字典数据：

```java
@Component
public class DictServiceImpl implements DictService {
    @Override
    public String getDictLabel(String dictCode, String dictValue) {
        // 根据字典编码和值获取标签
        return dictRepository.getLabel(dictCode, dictValue);
    }

    @Override
    public String getDictValue(String dictCode, String dictLabel) {
        // 根据字典编码和标签获取值
        return dictRepository.getValue(dictCode, dictLabel);
    }
}
```

