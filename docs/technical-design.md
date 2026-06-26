# fast-excel-plus 技术方案

## 一、项目概述

fast-excel-plus 是基于 [fastexcel](https://github.com/fast-excel/fastexcel)（EasyExcel 二次维护版本）的增强型 Excel 导入导出框架，以 Spring Boot Starter 形式提供开箱即用的 Excel 处理能力。

**核心定位：** 通过注解驱动 + 编程式 API 两种模式，将 Excel 导入导出从"手写工具类"提升为"声明式配置"，同时保持对非 Spring 环境的兼容。

**技术栈：**

| 组件 | 版本 | 说明 |
|------|------|------|
| Java | 11+ | 最低兼容版本 |
| Spring Boot | 2.7.x | 提供 AutoConfiguration |
| fastexcel | 1.3.0 | Excel 读写底层引擎（基于 Apache POI） |
| commons-compress | 1.28.0 | 压缩支持 |
| Lombok | 1.18.x | 减少样板代码 |
| javax.validation | — | JSR-380 数据校验 |

---

## 二、整体架构

```
┌─────────────────────────────────────────────────────────────────────┐
│                          用户入口层                                  │
│  ┌──────────────────────┐    ┌──────────────────────────────────┐   │
│  │  注解模式             │    │  编程式模式                       │   │
│  │  @ExportExcel         │    │  FastExcelPlus.export(data)      │   │
│  │  @ImportExcel         │    │      .sheetName("xxx")           │   │
│  │  @Sheet               │    │      .writeTo(outputStream)      │   │
│  └──────────┬───────────┘    └──────────────┬───────────────────┘   │
│             │                               │                       │
│  ┌──────────▼───────────┐    ┌──────────────▼───────────────────┐  │
│  │ ExportExcelReturn    │    │ ExcelExportEngine                │  │
│  │ ValueHandler         │    │ (核心引擎)                        │  │
│  │ ImportExcelArgument  │    │                                  │  │
│  │ Resolver             │    │                                  │  │
│  └──────────┬───────────┘    └──────────────┬───────────────────┘  │
│             └───────────────┬───────────────┘                       │
├─────────────────────────────┼───────────────────────────────────────┤
│                     处理器层 │                                       │
│  ┌──────────────────────────▼──────────────────────────────────┐   │
│  │              SheetWriteHandler 责任链                        │   │
│  │  DynamicHeaderWriteHandler  (动态表头)                       │   │
│  │  FlattenListWriteHandler    (列表扁平化)                     │   │
│  │  FlattenPropertyWriteHandler(属性扁平化)                     │   │
│  │  RelatedSheetWriteHandler   (关联Sheet)                      │   │
│  │  ManySheetWriteHandler      (多Sheet)                        │   │
│  │  SingleSheetWriteHandler    (单Sheet，兜底)                  │   │
│  └──────────────────────────────────────────────────────────────┘   │
│                                                                     │
│  ┌──────────────────────────────────────────────────────────────┐   │
│  │              WriteHandler 注解驱动注册                        │   │
│  │  ExcelValidationWriteHandler   (@ExcelValidation)            │   │
│  │  ConditionalStyleWriteHandler  (@ConditionalStyle)           │   │
│  │  ConditionalFormatWriteHandler (@ConditionalFormat)          │   │
│  │  ImageWriteHandler             (@ExcelImage)                 │   │
│  │  ExcelLineWriteHandler         (@ExcelLine)                  │   │
│  │  MergeCellWriteHandler         (@ExcelMerge)                 │   │
│  │  ExcelChartWriteHandler        (@ExcelChart)                 │   │
│  │  ExcelWatermarkWriteHandler    (@ExcelWatermark)             │   │
│  │  ExcelSheetStyleWriteHandler   (@ExcelSheetStyle)            │   │
│  │  ExcelCommentWriteHandler      (@ExcelComment)               │   │
│  │  ProgressWriteHandler          (@ExportProgress)             │   │
│  │  DynamicHeaderWriteHandler     (@DynamicHeaders)             │   │
│  └──────────────────────────────────────────────────────────────┘   │
│                                                                     │
├─────────────────────────────────────────────────────────────────────┤
│                       跨字段校验层                                   │
│  ┌──────────────────────────────────────────────────────────────┐   │
│  │ CrossFieldValidators                                        │   │
│  │  ├── @RequiredIf          (条件必填)                         │   │
│  │  ├── @MutualExclusive     (互斥)                             │   │
│  │  ├── @AtLeastOne          (至少填一个)                       │   │
│  │  ├── @FieldsMatch         (字段匹配)                         │   │
│  │  ├── @FieldsCompare       (字段比较)                         │   │
│  │  ├── @FieldsCalculation   (字段计算)                         │   │
│  │  ├── @AllowedValuesIf     (条件值域)                         │   │
│  │  ├── @ConditionalPattern  (条件正则)                         │   │
│  │  ├── @UniqueCombination   (唯一组合)                         │   │
│  │  └── @CrossFieldExpression(表达式)                           │   │
│  └──────────────────────────────────────────────────────────────┘   │
├─────────────────────────────────────────────────────────────────────┤
│                       基础设施层                                     │
│  WriterBuilderEnhancer   (Writer 构建增强扩展点)                     │
│  HeadGenerator           (自定义表头生成)                            │
│  DictService             (字典翻译)                                  │
│  Converter 体系          (类型转换)                                  │
│  NameProcessor           (SpEL 文件名解析)                           │
│  ExcelConfigProperties   (配置属性)                                  │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 三、模块划分

### 3.1 包结构

```
io.gitee
├── annotation          # 注解定义（导出/导入/校验/样式）
│   └── cross           # 跨字段校验注解
├── aop                 # Spring MVC 集成层
├── config              # 配置属性
├── constant            # 常量
├── convert             # 类型转换器
├── enhance             # Writer 构建增强扩展点
├── enums               # 枚举
├── exception           # 异常
├── handle              # 核心处理器（WriteHandler / ReadListener）
├── head                # 表头生成器
├── kit                 # 工具类
├── listener            # 进度监听器
├── model               # 数据模型
├── processor           # SpEL 处理器
├── programmatic        # 编程式导出 API（v2.1 新增）
├── service             # 字典服务
├── template            # 模板生成器
├── util                # 通用工具
├── validation          # 跨字段校验引擎
│   ├── cache           # 校验元数据缓存
│   └── rule            # 校验规则实现
└── vo                  # 值对象
```

### 3.2 模块职责

| 模块 | 职责 | 核心类 |
|------|------|--------|
| annotation | 定义所有注解，声明式配置导出/导入行为 | `@ExportExcel`, `@ImportExcel`, `@Sheet` |
| aop | Spring MVC 集成，拦截 Controller 方法 | `ExportExcelReturnValueHandler`, `ImportExcelArgumentResolver` |
| handle | 核心处理器，负责实际的读写操作 | `AbstractSheetWriteHandler`, `SingleSheetWriteHandler` |
| programmatic | 编程式 API，脱离注解/Controller 使用 | `FastExcelPlus`, `ExcelExportEngine` |
| validation | 跨字段校验引擎 | `CrossFieldValidators`, `CrossValidationRule` |
| convert | 类型转换器体系 | `NestedObjectConverter`, `DictConverter` |
| enhance | Writer 构建增强扩展点 | `WriterBuilderEnhancer` |

---

## 四、注解模式详细设计

### 4.1 导出流程

```
Controller 方法（标注 @ExportExcel）
    │
    ▼
ExportExcelReturnValueHandler.handleReturnValue()
    │  1. 读取 @ExportExcel 注解配置
    │  2. 读取 @ExportProgress 注解（可选）
    │  3. 读取 @ExcelChart 注解（可选）
    │  4. 遍历 SheetWriteHandler 责任链，找到第一个 support() 的处理器
    │
    ▼
SheetWriteHandler.export()
    │  1. 设置 HTTP 响应头（Content-Type, Content-Disposition）
    │  2. 调用 write()
    │
    ▼
AbstractSheetWriteHandler.getExcelWriter()
    │  1. 创建 ExcelWriterBuilder
    │  2. 注册内置转换器（LocalDate, LocalDateTime, NestedObject）
    │  3. 设置密码、内存模式、include/exclude
    │  4. 注册自定义 WriteHandler 和 Converter
    │  5. 处理水印、i18n、模板
    │  6. 调用 WriterBuilderEnhancer 增强
    │
    ▼
AbstractSheetWriteHandler.sheet()
    │  1. 创建 ExcelWriterSheetBuilder
    │  2. 设置表头（HeadGenerator 或 dataClass 自动推断）
    │  3. 注册注解驱动的 WriteHandler：
    │     - @ExcelMerge → MergeCellWriteHandler
    │     - @ExcelValidation → ExcelValidationWriteHandler
    │     - @ConditionalStyle → ConditionalStyleWriteHandler
    │     - @ExcelImage → ImageWriteHandler
    │     - @ExcelLine → ExcelLineWriteHandler
    │     - @ExcelChart → ExcelChartWriteHandler
    │     - @ExcelSheetStyle → ExcelSheetStyleWriteHandler
    │  4. 处理进度回调
    │  5. 调用 WriterBuilderEnhancer.enhanceSheet()
    │
    ▼
excelWriter.write(data, sheet) / excelWriter.fill(data, sheet)
    │
    ▼
excelWriter.finish()
```

### 4.2 导入流程

```
Controller 方法参数（标注 @ImportExcel）
    │
    ▼
ImportExcelArgumentResolver.resolveArgument()
    │  1. 从 MultipartRequest 获取文件流
    │  2. 检测图片支持（@ExcelImage）→ 选择图片读取模式
    │  3. 检测进度支持（@ImportProgress）→ 包装 Listener
    │  4. 检测 FlattenList 支持 → 使用 FlattenListReadListener
    │  5. 注册转换器（LocalDate, Image, NestedObject）
    │
    ▼
FastExcel.read(inputStream, dataClass, readListener).sheet().doRead()
    │
    ▼
ListAnalysisEventListener.invoke()  逐行回调
    │  1. JSR-380 单字段校验
    │  2. 跨字段校验（行内 + 跨行唯一性）
    │  3. 错误收集到 ErrorMessage 列表
    │
    ▼
返回 List<T> + BindingResult 错误绑定
```

### 4.3 责任链机制

`SheetWriteHandler` 责任链按 `@Order` 优先级排序，由 `ExportExcelReturnValueHandler` 遍历找到第一个 `support()` 匹配的处理器：

| 优先级 | 处理器 | 匹配条件 |
|--------|--------|----------|
| 1 | `DynamicHeaderWriteHandler` | 实体类有 `@DynamicHeaders` 注解 |
| 2 | `FlattenListWriteHandler` | 实体类有 `@FlattenList` 注解 |
| 3 | `FlattenPropertyWriteHandler` | 实体类有 `@FlattenProperty` 注解 |
| 4 | `RelatedSheetWriteHandler` | 实体类有 `@RelatedSheet` 注解 |
| 5 | `ManySheetWriteHandler` | 返回值为 `List<List<?>>`（嵌套列表） |
| 6 | `SingleSheetWriteHandler` | 返回值为 `List<?>`（兜底） |

---

## 五、编程式导出 API（v2.1 新增）

### 5.1 设计目标

将 `AbstractSheetWriteHandler` 中的核心构建逻辑抽取为独立引擎，支持脱离 Spring MVC 和注解使用 Excel 导出能力。适用于：

- 非 Web 环境（批处理、定时任务）
- 需要动态决定导出配置的场景
- 将 Excel 生成为 `InputStream`/`byte[]` 供下游消费（邮件附件、OSS 上传）

### 5.2 架构设计

```
┌──────────────────────────────────────────────────────┐
│  FastExcelPlus (Fluent Builder 入口)                  │
│  .export(data).sheetName("xxx").writeTo(os)           │
└───────────────────────┬──────────────────────────────┘
                        │ 组装
                        ▼
┌──────────────────────────────────────────────────────┐
│  ExportConfig / SheetConfig / WatermarkConfig / ...   │
│  (配置 POJO，对标注解属性)                              │
└───────────────────────┬──────────────────────────────┘
                        │ 传入
                        ▼
┌──────────────────────────────────────────────────────┐
│  ExcelExportEngine (核心引擎)                          │
│  ├── buildWriter(config, outputStream)                │
│  │     对标 AbstractSheetWriteHandler.getExcelWriter() │
│  ├── buildSheet(sheetConfig, config)                  │
│  │     对标 AbstractSheetWriteHandler.sheet()          │
│  ├── export(config, outputStream)                     │
│  ├── export(config, HttpServletResponse)              │
│  ├── exportAsInputStream(config)                      │
│  └── exportToFile(config, path)                       │
└───────────────────────┬──────────────────────────────┘
                        │ 委托
                        ▼
┌──────────────────────────────────────────────────────┐
│  fastexcel 底层 API                                    │
│  FastExcel.write() / ExcelWriter.write() / .finish()  │
└──────────────────────────────────────────────────────┘
```

### 5.3 配置 POJO 映射

| 编程式配置类 | 对标注解 | 说明 |
|-------------|---------|------|
| `ExportConfig` | `@ExportExcel` | 导出全局配置（文件名、密码、模板等） |
| `SheetConfig` | `@Sheet` | 单个 Sheet 配置（名称、数据类型、字段过滤等） |
| `WatermarkConfig` | `@ExcelWatermark` | 水印配置 |
| `ChartConfig` | `@ExcelChart` | 图表配置 |

### 5.4 注解代理机制

`ExcelWatermarkWriteHandler` 和 `ExcelChartWriteHandler` 的构造函数接收注解实例。编程模式下通过 `java.lang.reflect.Proxy` 动态代理生成注解实例，避免修改现有 Handler：

```java
private Object createAnnotationProxy(Class<? extends Annotation> annotationType, 
                                      Map<String, Object> values) {
    return Proxy.newProxyInstance(
        annotationType.getClassLoader(),
        new Class[]{annotationType},
        (proxy, method, args) -> {
            String name = method.getName();
            switch (name) {
                case "toString":        return annotationType.getSimpleName();
                case "hashCode":        return System.identityHashCode(proxy);
                case "equals":          return proxy == args[0];
                case "annotationType":  return annotationType;
                default: return values.containsKey(name) ? values.get(name) 
                                                         : method.getDefaultValue();
            }
        }
    );
}
```

### 5.5 使用示例

```java
// 单 Sheet 导出到 OutputStream
FastExcelPlus.export(userList)
    .fileName("用户列表")
    .sheetName("用户")
    .dataClass(User.class)
    .autoMerge(true)
    .writeTo(response.getOutputStream());

// 多 Sheet 导出
FastExcelPlus.export()
    .fileName("综合报表")
    .sheet("用户", User.class, userList)
    .sheet("订单", Order.class, orderList)
    .writeTo(outputStream);

// 写到文件
FastExcelPlus.export(dataList)
    .sheetName("Sheet1")
    .writeToFile("/tmp/report.xlsx");

// 获取 InputStream（可用于邮件附件、OSS 上传）
InputStream is = FastExcelPlus.export(dataList)
    .sheetName("Sheet1")
    .asInputStream();

// 模板填充
FastExcelPlus.fill(templateData)
    .template("template.xlsx")
    .writeTo(outputStream);

// 非 Spring 环境直接使用
ExcelExportEngine engine = new ExcelExportEngine();
ExportConfig config = new ExportConfig();
config.setFileName("report");
// ... 配置
engine.export(config, outputStream);
```

### 5.6 Spring 集成

Spring 环境下 `ExcelExportEngine` 由 `ExcelHandlerConfiguration` 自动注册为 Bean，并通过 `FastExcelPlus.setDefaultEngine()` 设为默认引擎。此时引擎具备完整能力（i18n、自定义 Converter、自定义 WriterBuilderEnhancer）。

非 Spring 环境 `new ExcelExportEngine()` 即可使用，核心导出能力全部可用。

---

## 六、核心注解一览

### 6.1 导出注解

| 注解 | 作用域 | 说明 |
|------|--------|------|
| `@ExportExcel` | 方法 | 标记导出方法，配置文件名、类型、密码、模板等 |
| `@Sheet` | 方法 | 配置 Sheet 名称、数据类型、字段过滤 |
| `@ExcelMerge` | 字段 | 标记需要合并的单元格字段 |
| `@ExcelLine` | 字段 | 自动填充行号 |
| `@ExcelImage` | 字段 | 图片导出支持 |
| `@ExcelComment` | 字段 | 单元格批注 |
| `@ExcelValidation` | 字段 | 数据验证（下拉列表、日期范围等） |
| `@ConditionalStyle` | 字段 | 条件样式（满足条件时高亮） |
| `@ConditionalFormat` | 字段 | 条件格式（更精细的格式控制） |
| `@ExcelSheetStyle` | 类 | Sheet 级别样式配置 |
| `@ExcelChart` | 方法/字段 | 图表生成（折线、柱状、饼图等） |
| `@ExcelWatermark` | 方法 | 水印配置 |
| `@DynamicHeaders` | 类 | 动态表头（列名可变） |
| `@FlattenList` | 字段 | 列表属性扁平化导出 |
| `@FlattenProperty` | 字段 | 嵌套属性扁平化导出 |
| `@RelatedSheet` | 字段 | 关联 Sheet 导出 |
| `@ExportProgress` | 方法 | 导出进度回调 |
| `@ExcelDict` | 字段 | 字典翻译 |
| `@Desensitize` | 字段 | 数据脱敏 |

### 6.2 导入注解

| 注解 | 作用域 | 说明 |
|------|--------|------|
| `@ImportExcel` | 参数 | 标记导入参数，配置文件字段名、读取监听器 |
| `@ImportProgress` | 方法 | 导入进度回调 |
| `@NestedProperty` | 字段 | 嵌套对象映射 |

### 6.3 跨字段校验注解

| 注解 | 说明 |
|------|------|
| `@RequiredIf` | 条件必填（当某字段满足条件时，当前字段必填） |
| `@MutualExclusive` | 互斥（多个字段只能填一个） |
| `@AtLeastOne` | 至少填一个（多个字段至少填一个） |
| `@FieldsMatch` | 字段匹配（多个字段值必须一致） |
| `@FieldsCompare` | 字段比较（数值大小比较） |
| `@FieldsCalculation` | 字段计算（字段间算术关系） |
| `@AllowedValuesIf` | 条件值域（满足条件时，字段值必须在指定范围内） |
| `@ConditionalPattern` | 条件正则（满足条件时，字段值必须匹配正则） |
| `@UniqueCombination` | 唯一组合（多个字段的组合值在导入数据中唯一） |
| `@CrossFieldExpression` | 表达式校验（SpEL 表达式） |

---

## 七、扩展点设计

### 7.1 WriterBuilderEnhancer

```java
public interface WriterBuilderEnhancer {
    // 注解模式增强
    ExcelWriterBuilder enhanceExcel(ExcelWriterBuilder builder, 
            HttpServletResponse response, ExportExcel annotation, String templatePath);
    
    ExcelWriterSheetBuilder enhanceSheet(ExcelWriterSheetBuilder builder,
            Integer sheetNo, String sheetName, Class<?> dataClass, 
            String template, Class<? extends HeadGenerator> headEnhancerClass);
    
    // 编程式模式增强（v2.1 新增）
    default ExcelWriterBuilder enhanceExcel(ExcelWriterBuilder builder, 
            ExportConfig config, String templatePath) {
        return builder;
    }
}
```

用户实现此接口并注册为 Spring Bean，即可在 Writer 构建阶段插入自定义逻辑（如注册自定义 WriteHandler、设置全局样式等）。

### 7.2 HeadGenerator

```java
public interface HeadGenerator {
    HeadMeta head(Class<?> dataClass);
}
```

用于动态生成表头，适用于表头不固定、需要从数据库或配置文件读取的场景。

### 7.3 DictService

```java
public interface DictService {
    String dictConvert(String dictCode, String dictValue);
}
```

配合 `@ExcelDict` 注解，实现导出时自动翻译字典值（如 `1` → `男`，`2` → `女`）。

### 7.4 ExportProgressListener / ImportProgressListener

进度回调接口，配合 `@ExportProgress` / `@ImportProgress` 注解使用，支持从 Spring 容器获取实例（可注入依赖）。

### 7.5 自定义 Converter

实现 fastexcel 的 `Converter<T>` 接口，注册为 Spring Bean 即可全局生效，或通过 `@ExportExcel(converter = ...)` / `.converter(...)` 指定。

---

## 八、关键设计决策

### 8.1 为什么用注解代理而非直接改造 Handler

`ExcelWatermarkWriteHandler` 和 `ExcelChartWriteHandler` 的构造函数直接接收注解类型。如果修改为接受 POJO，会破坏现有用户的自定义 Handler 子类。通过 `java.lang.reflect.Proxy` 在引擎层生成注解代理，实现了零侵入兼容。

### 8.2 为什么编程式 API 不依赖 Spring

`ExcelExportEngine` 的构造函数接受可空参数，非 Spring 环境下传入 `null` 使用默认值。`ApplicationContext` 仅在需要获取 Spring Bean（如 HeadGenerator、I18n）时使用，其余逻辑走直接实例化。

### 8.3 跨字段校验为什么独立成层

跨字段校验需要同时访问同一行的多个字段（行内校验）和跨行数据（唯一性校验），这与 fastexcel 的逐行回调模型天然契合。独立成层后，校验规则通过注解声明、通过 `CrossValidationRule` SPI 加载，新增规则只需添加注解 + 实现 Rule 接口。

### 8.4 配置属性

```yaml
excel:
  template-path: excel    # 模板文件 classpath 路径
```

通过 `ExcelConfigProperties` 绑定，可通过 `application.yml` 覆盖默认值。

---

## 九、技术方案总结

fast-excel-plus 通过三层架构实现了 Excel 处理的声明式配置：

1. **注解层**：声明"要什么"（数据、样式、校验规则）
2. **处理器层**：实现"怎么做"（WriteHandler、ReadListener、校验规则引擎）
3. **引擎层**：协调"谁来做"（责任链分发、配置解析、Writer 构建）

v2.1 新增的编程式 API 将引擎层从注解层解耦，使得同一套核心逻辑可以同时服务于注解驱动和编程式两种使用模式，且保持零破坏性改动。
---

## 十、编程式导出实施步骤记录

### 10.1 改造目标

将 `AbstractSheetWriteHandler` 中耦合在注解和 `HttpServletResponse` 上的核心构建逻辑抽取为独立引擎，使导出能力可脱离 Spring MVC 使用。

### 10.2 实施步骤

#### Step 1：新建配置 POJO（对标注解属性）

在 `io.gitee.programmatic` 包下创建 4 个配置类，逐字段映射注解属性：

| 文件 | 对标 | 说明 |
|------|------|------|
| `ExportConfig.java` | `@ExportExcel` | 导出全局配置：fileName、suffix、password、inMemory、template、include/exclude、writeHandler、converter、headGenerator、i18n、autoMerge、fill、watermark、charts |
| `SheetConfig.java` | `@Sheet` | 单 Sheet 配置：sheetNo、sheetName、dataClass、data、includes/excludes、onlyExcelProperty、autoMerge、validationStartRow/EndRow、headGenerateClass |
| `WatermarkConfig.java` | `@ExcelWatermark` | 水印配置：text、fontName、fontSize、color、rotation、opacity 等 |
| `ChartConfig.java` | `@ExcelChart` | 图表配置：title、type、xAxisField、yAxisFields、位置、图例等 |

**要点：** 使用 Lombok `@Data`，保持与项目风格一致。`SheetConfig` 额外持有 `dataClass` 和 `data` 字段，因为编程模式下没有 Controller 返回值可以推断类型。

#### Step 2：修改 WriterBuilderEnhancer 接口（兼容性扩展）

在 `WriterBuilderEnhancer` 接口新增一个 default 方法：

```java
default ExcelWriterBuilder enhanceExcel(ExcelWriterBuilder writerBuilder, 
                                         ExportConfig config, String templatePath) {
    return writerBuilder;
}
```

**为什么这样做：** 原有的 `enhanceExcel` 方法签名绑定 `HttpServletResponse` + `@ExportExcel` 注解，编程模式下这两个参数不存在。新增 default 方法保证：
- 现有自定义 `WriterBuilderEnhancer` 实现类无需修改（default 方法透传）
- 新实现类可以 override 此方法来增强编程式导出

#### Step 3：新建 ExcelExportEngine（核心引擎）

这是最大的一个文件，从 `AbstractSheetWriteHandler` 的两个核心方法中提取逻辑：

**从 `getExcelWriter()` 提取 → `buildWriter(config, outputStream)`：**
- 入参从 `(HttpServletResponse, ExportExcel)` 改为 `(ExportConfig, OutputStream)`
- 输出目标从 `response.getOutputStream()` 改为通用 `OutputStream`
- 所有配置从注解读取改为从 `ExportConfig` POJO 读取
- 水印/图表的注解类型通过 `java.lang.reflect.Proxy` 动态代理生成

**从 `sheet()` 提取 → `buildSheet(sheetConfig, config)`：**
- 入参从 `(@Sheet 注解, Class, ...)` 改为 `(SheetConfig, ExportConfig)`
- 实体类注解自动检测逻辑原样保留（`@ExcelValidation`、`@ConditionalStyle`、`@ExcelImage`、`@ExcelLine`、`@ExcelSheetStyle`），因为这些注解在实体类字段上，与 Controller 无关
- `RequestContextHolder` 相关逻辑（进度回调、图表配置）改为从配置 POJO 直接读取

**引擎对外暴露 4 个终端方法：**

```java
public void export(ExportConfig config, OutputStream outputStream)
public void export(ExportConfig config, HttpServletResponse response) // 自动设 HTTP 头
public InputStream exportAsInputStream(ExportConfig config)
public void exportToFile(ExportConfig config, String filePath)
```

**关键设计决策：** 引擎实现 `ApplicationContextAware`，Spring 环境自动注入。非 Spring 环境下 `applicationContext` 为 null，走直接实例化路径（`BeanUtils.instantiateClass`）。

#### Step 4：新建 FastExcelPlus（Fluent Builder 入口）

提供链式 API，内部组装 `ExportConfig` + `SheetConfig`，最终调用引擎：

```
FastExcelPlus.export(data)        → 单 Sheet 模式（预设数据）
FastExcelPlus.export()            → 多 Sheet 模式（通过 .sheet() 追加）
FastExcelPlus.fill(data)          → 模板填充模式
```

**Builder 内部关键逻辑：**
- `currentSheet`：单 Sheet 模式下持有的默认 SheetConfig，`buildConfig()` 时自动加入 sheets 列表
- `autoDetectDataClass()`：如果用户未指定 `dataClass`，从数据列表第一个元素自动推断
- `resolveEngine()`：优先使用用户通过 `.engine()` 指定的引擎 → 其次使用 Spring 注入的默认引擎 → 最后 fallback 到 `new ExcelExportEngine()`

**静态默认引擎机制：**

```java
private static volatile ExcelExportEngine defaultEngine;

public static void setDefaultEngine(ExcelExportEngine engine) {
    defaultEngine = engine;
}
```

Spring 自动配置创建引擎 Bean 后调用此方法，后续所有 `FastExcelPlus` 调用自动使用具备完整能力的引擎。

#### Step 5：修改 ExcelHandlerConfiguration（Spring 注册）

新增一个 Bean 定义：

```java
@Bean
@ConditionalOnMissingBean
public ExcelExportEngine excelExportEngine(ObjectProvider<I18nHeaderCellWriteHandler> i18nProvider) {
    ExcelExportEngine engine = new ExcelExportEngine(
            configProperties,
            converterProvider.getIfAvailable(Collections::emptyList),
            writerBuilderEnhancer());
    i18nProvider.ifAvailable(engine::setI18nHeaderCellWriteHandler);
    FastExcelPlus.setDefaultEngine(engine);
    return engine;
}
```

**要点：**
- `@ConditionalOnMissingBean`：用户可以自定义引擎实现
- 注入 `I18nHeaderCellWriteHandler`（可选），支持国际化表头
- 调用 `FastExcelPlus.setDefaultEngine()` 设置静态默认引擎

#### Step 6：Maven 编译验证

```bash
mvn compile -q
```

确认无编译错误，现有注解模式不受影响。

#### Step 7：特殊写入路径（动态表头 / Flatten / 关联 Sheet）

上述 Step 3 的 `buildSheet()` 只处理标准写入路径（`dataClass` → 自动推断表头 → `excelWriter.write()`）。但 `DynamicHeaderWriteHandler`、`FlattenListWriteHandler`、`FlattenPropertyWriteHandler`、`RelatedSheetWriteHandler` 这四个处理器在注解模式下走的是完全不同的写入流程——它们自行展开数据、生成自定义表头、甚至创建多个 Sheet。

**核心发现：** 这四个处理器的共同模式是：
1. 检测实体类上的特定注解
2. 调用对应的 Processor 工具类做数据变换
3. 用变换后的数据 + 自定义表头直接写入

**实现方案：** 在 `ExcelExportEngine.export()` 的写入循环中增加路由逻辑，复用现有 Processor 工具类：

```java
for (SheetConfig sheetConfig : config.getSheets()) {
    Class<?> dataClass = sheetConfig.getDataClass();

    if (hasAnnotationOnFields(dataClass, DynamicHeaders.class)) {
        writeDynamicHeaders(writer, sheetConfig, config);    // 复用 DynamicHeaderProcessor
    } else if (hasAnnotationOnFields(dataClass, FlattenList.class)) {
        writeFlattenList(writer, sheetConfig, config);       // 复用 ListEntityExpander
    } else if (hasAnnotationOnFields(dataClass, FlattenProperty.class)) {
        writeFlattenProperty(writer, sheetConfig, config);   // 复用 FlattenFieldProcessor
    } else if (hasAnnotationOnFields(dataClass, RelatedSheet.class)) {
        writeRelatedSheet(writer, sheetConfig, config);      // 复用 MultiSheetRelationProcessor
    } else {
        WriteSheet sheet = buildSheet(sheetConfig, config);  // 标准路径
        writer.write(data, sheet);
    }
}
```

**关键设计点：**
- 路由逻辑基于实体类注解自动检测，用户在 `FastExcelPlus` Builder 中无需额外配置
- 每个专用方法完全复用对应的 Processor 工具类，零重复代码
- `FlattenList` 需要额外的合并单元格处理，通过内部类 `FlattenMergeCellHandler` 实现
- `RelatedSheet` 需要访问 `ExcelWriter.writeContext().writeWorkbookHolder().getWorkbook()` 来应用超链接

### 10.3 变更文件清单

| 操作 | 文件路径 | 行数（约） |
|------|----------|-----------|
| 新增 | `io/gitee/programmatic/ExportConfig.java` | 40 |
| 新增 | `io/gitee/programmatic/SheetConfig.java` | 25 |
| 新增 | `io/gitee/programmatic/WatermarkConfig.java` | 25 |
| 新增 | `io/gitee/programmatic/ChartConfig.java` | 30 |
| 新增 | `io/gitee/programmatic/ExcelExportEngine.java` | 380 |
| 新增 | `io/gitee/programmatic/FastExcelPlus.java` | 220 |
| 修改 | `io/gitee/enhance/WriterBuilderEnhancer.java` | +15 |
| 修改 | `io/gitee/ExcelHandlerConfiguration.java` | +15 |

**总计：** 6 个新文件 + 2 个小改动，现有代码零破坏。Step 7 的特殊写入路径在引擎内部完成，无新增文件。

### 10.4 已验证的能力

| 能力 | 注解模式 | 编程式模式 |
|------|---------|-----------|
| 单 Sheet 导出 | ✅ | ✅ |
| 多 Sheet 导出 | ✅ | ✅ |
| 密码保护 | ✅ | ✅ |
| 模板填充 | ✅ | ✅ |
| 导出到 OutputStream | ✅（HttpServletResponse） | ✅（任意 OutputStream） |
| 导出到文件 | ❌ | ✅ `writeToFile()` |
| 获取 InputStream | ❌ | ✅ `asInputStream()` |
| 自定义 HeadGenerator | ✅ | ✅ |
| 自定义 WriteHandler | ✅ | ✅ |
| 自定义 Converter | ✅ | ✅ |
| WriterBuilderEnhancer | ✅ | ✅ |
| i18n 表头 | ✅ | ✅（Spring 环境） |
| 水印 | ✅ | ✅ |
| 图表 | ✅ | ✅ |
| 数据验证 | ✅ | ✅（实体类注解自动检测） |
| 条件样式 | ✅ | ✅（实体类注解自动检测） |
| 图片导出 | ✅ | ✅（实体类注解自动检测） |
| 行号自动填充 | ✅ | ✅（实体类注解自动检测） |
| 自动合并 | ✅ | ✅ |
| 动态表头 | ✅ | ✅（自动检测 `@DynamicHeaders`，复用 `DynamicHeaderProcessor`） |
| FlattenList 列表扁平化 | ✅ | ✅（自动检测 `@FlattenList`，复用 `ListEntityExpander`） |
| FlattenProperty 属性扁平化 | ✅ | ✅（自动检测 `@FlattenProperty`，复用 `FlattenFieldProcessor`） |
| 关联 Sheet | ✅ | ✅（自动检测 `@RelatedSheet`，复用 `MultiSheetRelationProcessor`） |
| 进度回调 | ✅ | ❌（待接入） |

### 10.5 后续可扩展方向

1. **编程式导入 API**：从 `ImportExcelArgumentResolver` 抽取核心读取逻辑
2. **进度回调接入**：在 `ExportConfig` 中增加 `ProgressConfig`，引擎中注册 `ProgressWriteHandler`
