# Installation & Configuration

## System Requirements

| Dependency | Version Requirement |
|------|---------|
| JDK | 11+ (JDK 17+ for Spring Boot 4.x) |
| Spring Boot | 2.7+, 3.x, or 4.x |
| Maven | 3.6+ |

## Add Dependency

### Maven

```xml
<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.7.0</version>
</dependency>
```

### Gradle

```groovy
implementation 'io.gitee.haitao1997:fast-excel-plus:2.7.0'
```

## Global Configuration Properties

`fast-excel-plus` binds configuration properties under the `excel` prefix via `ExcelConfigProperties`.

### application.yml

```yaml
excel:
  # Root directory under classpath for Excel template files (default: excel, i.e. src/main/resources/excel/)
  template-path: excel
```

### application.properties

```properties
# Root directory under classpath for Excel template files (default: excel)
excel.template-path=excel
```

::: tip About Header Internationalization (i18n)
Header internationalization does not require a YAML toggle. You only need to:
1. Enable it via `@ExportExcel(i18nHeader = true)` or programmatically with `.i18nHeader(true)`;
2. Ensure a `MessageSource` bean is available in the Spring context (auto-configured by default in Spring Boot).
:::

## Multi-Module Projects

In a multi-module project, if your service layer only needs programmatic reading and writing, simply add this dependency there. Adding it to your web module automatically enables `@ExportExcel` and `@ImportExcel` as well:

```xml
<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.7.0</version>
</dependency>
```

## Important Notes

1. **Spring Boot 2.x / 3.x / 4.x Compatibility**
   - Both the programmatic core engines (`FastExcelPlus`, `ExcelExportEngine`, `ExcelImportEngine`) and the web adapter layer (`ServletBridge`, `FastExcelWeb`) have no direct dependency on `javax.servlet` or `javax.validation`. A single artifact runs seamlessly across Spring Boot 2.7 / 3.x / 4.x as well as non-Spring environments.
   - **Spring Boot 4.x Notes**:
     - For web applications, use `spring-boot-starter-webmvc` (replacing `spring-boot-starter-web`).
     - If you use SpEL dynamic file names with `@ExportExcel` (`DynamicNameAspect`), include `spring-boot-starter-aspectj` (replacing `spring-boot-starter-aop`) and make sure the compiler flag `-parameters` is enabled (enabled by default by `spring-boot-starter-parent`).
     - Import validation continues to use `spring-boot-starter-validation`; Jakarta Bean Validation 3.1 is automatically detected by `Validators`.

2. **Coexisting with Other Excel Libraries**
   - This library is built on `cn.idev.excel:fastexcel`. If your project already includes the legacy `easyexcel` dependency, removing it is recommended to avoid package conflicts.

3. **Lombok Support**
   - Using Lombok `@Data` on entity classes is recommended; the framework automatically recognizes standard getters/setters and field annotations.
