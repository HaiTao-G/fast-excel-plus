# 安装配置

## 系统要求

| 依赖 | 版本要求 |
|------|---------|
| JDK | 8+ |
| Spring Boot | 2.x 或 3.x |
| Maven | 3.6+ |

## 添加依赖

### Maven

```xml
<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.0.0</version>
</dependency>
```

### Gradle

```groovy
implementation 'io.gitee.haitao1997:fast-excel-plus:2.0.0'
```

## 配置项

在 `application.yml` 或 `application.properties` 中添加配置。当前支持的配置项：

### application.yml

```yaml
excel:
  # 模板文件在 classpath 下的存放路径（默认值为 excel，对应类路径下的 excel 目录）
  template-path: excel
```

### application.properties

```properties
# 模板文件在 classpath 下的存放路径（默认值为 excel，对应类路径下的 excel 目录）
excel.template-path=excel
```

## 多模块项目

如果使用多模块项目，需要在使用模块的 `pom.xml` 中添加依赖：

```xml
<!-- 父模块 pom.xml -->
<modules>
    <module>common</module>
    <module>service</module>
    <module>web</module>
</modules>

<!-- web 模块 pom.xml -->
<dependencies>
    <dependency>
        <groupId>io.gitee.haitao1997</groupId>
        <artifactId>fast-excel-plus</artifactId>
        <version>2.0.0</version>
    </dependency>
</dependencies>
```

## 注意事项

1. **Spring Boot 版本兼容**
   - Spring Boot 2.x 使用 `javax.servlet` 包
   - Spring Boot 3.x 使用 `jakarta.servlet` 包
   - fast-excel-plus 已自动适配两个版本

2. **与其他 Excel 库共存**
   - 如果项目中已引入 `easyexcel`，可能会产生冲突
   - 建议移除 `easyexcel` 依赖，使用 fast-excel-plus 即可

3. **Lombok 支持**
   - 实体类可以使用 Lombok 的 `@Data` 注解
   - fast-excel-plus 会自动识别 getter/setter
