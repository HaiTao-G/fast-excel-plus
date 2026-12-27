# 安装配置

## 系统要求

| 依赖 | 版本要求 |
|------|---------|
| JDK | 11+（Spring Boot 4.x 需 JDK 17+） |
| Spring Boot | 2.7+、3.x 或 4.x |
| Maven | 3.6+ |

## 添加依赖

### Maven

```xml
<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.5.0</version>
</dependency>
```

### Gradle

```groovy
implementation 'io.gitee.haitao1997:fast-excel-plus:2.5.0'
```

## 全局配置项

`fast-excel-plus` 通过 `ExcelConfigProperties` 绑定以 `excel` 为前缀的配置项。

### application.yml

```yaml
excel:
  # 模板文件在 classpath 下的存放根目录（默认值：excel，即 src/main/resources/excel/）
  template-path: excel
```

### application.properties

```properties
# 模板文件在 classpath 下的存放根目录（默认值：excel）
excel.template-path=excel
```

::: tip 关于国际化配置
表头国际化不需要在 YAML 中配置开关，只需要：
1. 在 `@ExportExcel(i18nHeader = true)` 或编程式 `.i18nHeader(true)` 中开启；
2. 确保 Spring 容器中存在 `MessageSource` Bean（Spring Boot 默认自动装配）。
:::

## 多模块项目

如果在多模块项目中，仅在业务服务层使用编程式读写，只需引入本依赖即可；Web 模块同样引入即可自动启用 `@ExportExcel` 和 `@ImportExcel`：

```xml
<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.5.0</version>
</dependency>
```

## 注意事项

1. **Spring Boot 2.x / 3.x / 4.x 兼容**
   - 编程式核心引擎（`FastExcelPlus`、`ExcelExportEngine`、`ExcelImportEngine`）与 Web 适配层（`ServletBridge`、`FastExcelWeb`）均无 `javax.servlet` / `javax.validation` 直接依赖，单包即可在 Spring Boot 2.7 / 3.x / 4.x 及非 Spring 环境中运行。
   - **Spring Boot 4.x 注意事项**：
     - Web 应用请引入 `spring-boot-starter-webmvc`（替代 `spring-boot-starter-web`）。
     - 如需使用 `@ExportExcel` 的 SpEL 动态文件名功能（`DynamicNameAspect`），请引入 `spring-boot-starter-aspectj`（替代 `spring-boot-starter-aop`），并确保编译参数包含 `-parameters`（`spring-boot-starter-parent` 默认已开启）。
     - 导入校验依赖 `spring-boot-starter-validation` 保持不变，底层 Jakarta Bean Validation 3.1 由 `Validators` 自动探测。

2. **与其他 Excel 库共存**
   - 本库底层基于 `cn.idev.excel:fastexcel`，如项目中已引入旧版 `easyexcel`，建议移除以避免包冲突。

3. **Lombok 支持**
   - 实体类推荐使用 Lombok `@Data`，框架自动识别标准 getter/setter 与字段注解。
