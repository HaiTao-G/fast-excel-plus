# 安装配置

## Maven 依赖

在项目的 `pom.xml` 中添加 fast-excel-plus 依赖：

```xml
<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.0.0</version>
</dependency>
```

## Spring Boot 兼容性

fast-excel-plus 同时支持 Spring Boot 2.x 和 3.x，无需额外配置。引入依赖后即可直接使用注解驱动的导入导出功能。

## 模板文件位置

如果使用模板导出功能，需要将 Excel 模板文件放置在以下目录：

```
src/main/resources/excel/
```

在注解中通过文件名引用模板：

```java
@ExportExcel(
    name = "报表",
    template = "user-template.xlsx",  // 对应 src/main/resources/excel/user-template.xlsx
    sheets = @Sheet(sheetName = "用户信息")
)
```
