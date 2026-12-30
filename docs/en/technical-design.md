---
title: Technical Architecture & Design
outline: [2, 3]
---

# fast-excel-plus Technical Architecture & Design

This document is written for maintainers and contributors. It outlines the layered architecture, unified dual-engine execution pipelines, core subsystem design decisions, and extension points of `fast-excel-plus` (v2.7.0), giving you a complete mental model of the codebase in 10 minutes.

---

## 1. Positioning & Core Design Goals

`fast-excel-plus` is an enterprise Excel import/export enhancement framework built on [FastExcel](https://github.com/fast-excel/fastexcel) (the evolution of EasyExcel) and Apache POI. Its design centers on four engineering goals:

1. **Dual Entry Points, Unified Core Engines**: Spring MVC annotations (`@ExportExcel` / `@ImportExcel`) and programmatic fluent APIs (`FastExcelPlus` / `FastExcelWeb`) share the exact same `ExcelExportEngine` and `ExcelImportEngine`, eliminating feature drift between two separate implementations.
2. **Seamless Cross-Generation & Cross-Environment Compatibility**: A single JAR supports **Spring Boot 2.x (`javax.*`)**, **Spring Boot 3.x / 4.x (`jakarta.*`, including Jakarta EE 11 / Servlet 6.1)**, **non-web batch services**, and **plain Java apps without Spring**—without bytecode transformation plugins.
3. **Low-Memory Streaming Meets Rich POI Features**: Uses `SXSSF` streaming windows by default for large files; handles conditional styles, image row heights, and auto-merging inline during streaming; and automatically switches to `XSSF` (`inMemory`) only when full DOM features (charts, watermarks, comments) are enabled, with workbook-level resource deduplication.
4. **Zero-Boilerplate Mapping & Declarative Validation**: Built-in 4-in-1 bidirectional mapping (enums, static maps, dynamic context maps, dictionaries) plus 10 cross-field and cross-row validation rules eliminate repetitive hand-written `Converter` classes and imperative validation loops.

**Core Tech Stack:**

| Component | Version / Range | Responsibility |
| :--- | :--- | :--- |
| Java | `11+` (compatible up to JDK 21+) | Compilation target; reflection bridging compatible with JDK 17+ strong module encapsulation |
| FastExcel | `1.3.0` (includes POI 5.x) | Underlying SAX streaming reader and SXSSF/XSSF writer engine |
| Spring Boot | `2.7.x` ~ `4.x` (web deps `provided`) | Auto-configuration, SpEL evaluation, MVC argument/return-value interception (optional) |
| Bean Validation | `javax.validation` / `jakarta.validation` | Single-field constraint validation (detected dynamically at runtime; gracefully degrades if absent) |

---

## 2. Layered Architecture

```text
┌───────────────────────────────────────────────────────────────────────────────┐
│                            1. User Entry Layer                                │
│  ┌──────────────────────────────┐   ┌──────────────────────────────────────┐  │
│  │  Spring MVC Declarative API  │   │  Programmatic Fluent API             │  │
│  │  @ExportExcel / @Sheet       │   │  FastExcelPlus.export() / .fill()    │  │
│  │  @ImportExcel                │   │  FastExcelPlus.read() / .readSheets()│  │
│  │  @ExportProgress / @Import.. │   │  FastExcelWeb.writeTo(builder, resp) │  │
│  └──────────────┬───────────────┘   └──────────────────┬───────────────────┘  │
│                 ▼                                      │                      │
│  ┌──────────────────────────────┐                      │                      │
│  │  MVC Adapter (aop / handle)  │                      │                      │
│  │  DynamicNameAspect (SpEL)    │                      │                      │
│  │  ExportExcelReturnValueHandler                      │                      │
│  │  Many/SingleSheetWriteHandler│                      │                      │
│  │  ImportExcelArgumentResolver │                      │                      │
│  └──────────────┬───────────────┘                      │                      │
│                 │ Unified conversion to ExportConfig / ImportConfig           │
│                 └──────────────────┬───────────────────┘                      │
├────────────────────────────────────▼──────────────────────────────────────────┤
│                         2. Unified Dual-Engine Core                           │
│  ┌─────────────────────────────────┐  ┌────────────────────────────────────┐  │
│  │  ExcelExportEngine              │  │  ExcelImportEngine                 │  │
│  │  - Workbook build / inMemory    │  │  - Single / Multi-Sheet parsing    │  │
│  │  - 4 complex routes + standard  │  │  - Streaming batch (BatchListener) │  │
│  │  - Sheet converters & enhancers │  │  - Image pre-read & aggregation    │  │
│  └────────────────┬────────────────┘  └─────────────────┬──────────────────┘  │
├───────────────────┴──────────────────┬──────────────────┴─────────────────────┤
│                            3. Four Core Subsystems                            │
│  ┌─────────────────────────────────┐  ┌────────────────────────────────────┐  │
│  │ A. Bidirectional Mapping        │  │ B. POI Write Handlers (handle/head)│  │
│  │ - @ExcelEnum / ExcelEnumValue   │  │ - MergeCellWriteHandler            │  │
│  │ - @ExcelMap (static/ctx/prov.)  │  │ - ImageWriteHandler (multi-source) │  │
│  │ - @ExcelDict + DictService      │  │ - ConditionalStyle / Format        │  │
│  │ - AutoMappingConverter (chain)  │  │ - Chart / Watermark / Comment      │  │
│  │ - ExcelMappingContext (stack)   │  │ - Validation / SheetStyle / Line   │  │
│  └─────────────────────────────────┘  └────────────────────────────────────┘  │
│  ┌─────────────────────────────────┐  ┌────────────────────────────────────┐  │
│  │ C. Complex Structure Transforms │  │ D. Multi-Layer Validation          │  │
│  │ - NestedObjectConverter (path)  │  │ - Validators (javax/jakarta)       │  │
│  │ - FlattenFieldProcessor         │  │ - CrossFieldValidators (9 rules)   │  │
│  │ - ListEntityExpander (1-to-N)   │  │ - UniqueValidator (cross-row)      │  │
│  │ - FlattenListReadListener       │  │ - ErrorCollectingReadListener      │  │
│  │ - DynamicHeader / MultiSheet    │  │ - ImportResult / ErrorMessage      │  │
│  └─────────────────────────────────┘  └────────────────────────────────────┘  │
├───────────────────────────────────────────────────────────────────────────────┤
│                   4. Cross-Ecosystem Compatibility & Caches                   │
│  ServletBridge (javax/jakarta bridge)  │ ExcelColumnIndexResolver (alignment) │
│  FieldAccessorCache (MethodHandle)     │ MappingMetadataCache / ClassMetadata │
│  ExcelEncryptionUtil (AGILE/STANDARD)  │ ImageUtils (limits/SSRF/Base64)      │
└───────────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Package Overview

The root package is `io.gitee`, with auto-configuration at the top level and subpackages organized by single responsibility:

| Package | Responsibility | Representative Classes |
| :--- | :--- | :--- |
| `io.gitee` | Spring Boot auto-configuration entry points (Web vs. Non-Web separated) | `ExportExcelAutoConfiguration`, `ExcelHandlerConfiguration` |
| `io.gitee.programmatic` | **Core package**: Programmatic fluent API, config models, and dual engines | `FastExcelPlus`, `FastExcelWeb`, `ExcelExportEngine`, `ExcelImportEngine`, `ExportConfig`, `ImportConfig`, `ImportResult` |
| `io.gitee.annotation` | Core annotations for export, import, mapping, styles, images, charts, masking, etc. | `@ExportExcel`, `@ImportExcel`, `@Sheet`, `@ExcelEnum`, `@ExcelMap`, `@ExcelDict`, `@ExcelImage`, `@ExcelMerge` |
| `io.gitee.annotation.cross` | 10 cross-field and cross-row unique combination validation annotations and operator enums | `@FieldsCompare`, `@FieldsCalculation`, `@RequiredIf`, `@UniqueCombination` |
| `io.gitee.aop` | Spring MVC aspect, return-value handler, and method argument resolver | `DynamicNameAspect`, `ExportExcelReturnValueHandler`, `ImportExcelArgumentResolver` |
| `io.gitee.mapping` | **v2.2 Core**: Unified enum/map/dict mapping metadata, scope stack, and registrar | `FieldMappingMeta`, `BiMapping`, `ExcelMappingContext`, `MappingConverterRegistrar`, `MappingTypeConverter` |
| `io.gitee.convert` | FastExcel `Converter` implementations (auto-mapping proxy, dates, nested, masking, images) | `AutoMappingConverter`, `ExcelMappingConverter`, `DictConverter`, `NestedObjectConverter`, `DesensitizeConverter` |
| `io.gitee.handle` | Declarative `SheetWriteHandler`, 10+ POI `WriteHandler`s, and core read listeners | `AbstractSheetWriteHandler`, `MergeCellWriteHandler`, `ImageWriteHandler`, `ConditionalFormatWriteHandler`, `HybridImageReadListener`, `CrossFieldValidationListener` |
| `io.gitee.listener` | Progress listeners, one-to-many aggregation listener, and fault-tolerant read listener | `ProgressReadListener`, `FlattenListReadListener`, `ErrorCollectingReadListener` |
| `io.gitee.validation` | Cross-field validation engine, metadata cache, `MethodHandle` accessor cache, and rule implementations | `CrossFieldValidators`, `CrossValidationMetadataCache`, `FieldAccessorCache`, `validation.rule.*` |
| `io.gitee.head` | Custom header generation SPI and i18n header write handler | `HeadGenerator`, `HeadMeta`, `I18nHeaderCellWriteHandler` |
| `io.gitee.enhance` | Build-time extension SPI for `ExcelWriterBuilder` / `ExcelWriterSheetBuilder` | `WriterBuilderEnhancer`, `DefaultWriterBuilderEnhancer` |
| `io.gitee.kit` | Unified exception, Servlet reflection bridge, and dual Bean Validation bridge | `ExcelException`, `ServletBridge`, `Validators` |
| `io.gitee.util` | Column index resolution, complex structure expansion, image utilities, and workbook encryption | `ExcelColumnIndexResolver`, `ListEntityExpander`, `FlattenFieldProcessor`, `DynamicHeaderProcessor`, `MultiSheetRelationProcessor`, `ImageUtils`, `ExcelEncryptionUtil` |
| `io.gitee.processor` | SpEL expression processor for `@ExportExcel` dynamic filenames | `NameProcessor`, `NameSpelExpressionProcessor` |
| `io.gitee.config` | `application.yml` property binding and dictionary service configuration | `ExcelConfigProperties`, `DictServiceConfiguration` |
| `io.gitee.service` | External dictionary data source SPI | `DictService` |
| `io.gitee.template` | Import template generator with sample data | `ExcelTemplateGenerator` |
| `io.gitee.enums` | Data masking strategy and unmatched mapping strategy enums | `DesensitizeType`, `UnmatchedStrategy` |
| `io.gitee.model` / `vo` | Error collection details and row-level validation error models | `ExcelReadError`, `ErrorMessage`, `FieldError` |

---

## 4. Core Execution Pipelines

### 4.1 Export Pipeline (Declarative & Programmatic Convergence)

```text
[Declarative] Controller returns List<?> or List<List<?>>
   ├─ 1. DynamicNameAspect (@Before) ──► NameSpelExpressionProcessor resolves SpEL filename into RequestAttributes
   ├─ 2. ExportExcelReturnValueHandler ──► Matches ManySheetWriteHandler(@Order 1) or SingleSheetWriteHandler(@Order 2)
   └─ 3. AbstractSheetWriteHandler ──► ServletBridge sets download headers ──► ExportConfig.fromAnnotation() builds config
                                                                                                │
[Programmatic] FastExcelPlus.export(...) / FastExcelWeb.writeTo(...) ──► Builds ExportConfig     │
                                                                                                │
                                      ┌─────────────────────────────────────────────────────────┘
                                      ▼
                       ExcelExportEngine.export(config, outputStream)
   ├─ ExcelMappingContext.pushScope(config.getMappings())  // Push dynamic mapping scope for this export
   ├─ buildWriter(config, outputStream, resolvedConverters)
   │    ├─ Detect chart/watermark/comment ──► Automatically forces needInMemory = true (switches to XSSFWorkbook)
   │    ├─ Register global Converters, custom WriteHandlers, i18nHeader, ExcelWatermarkWriteHandler
   │    ├─ Deduplicated workbook-level registration: ExcelCommentWriteHandler, ConditionalFormatWriteHandler
   │    ├─ Register ExcelChartWriteHandler based on effective data row count
   │    └─ Load classpath template stream (if any) and invoke WriterBuilderEnhancer
   │
   ├─ Iterate each SheetConfig through 5-way routing:
   │    ├─ Route 1: Non-empty & @DynamicHeaders   ──► writeDynamicHeaders()  (DynamicHeaderProcessor expands dynamic columns)
   │    ├─ Route 2: Non-empty & @FlattenList      ──► writeFlattenList()     (ListEntityExpander + FlattenMergeCellHandler)
   │    ├─ Route 3: Non-empty & @FlattenProperty  ──► writeFlattenProperty() (FlattenFieldProcessor flattens nested fields)
   │    ├─ Route 4: Non-empty & @RelatedSheet     ──► writeRelatedSheet()    (MultiSheetRelationProcessor master-detail + hyperlinks)
   │    └─ Route 5: Standard entity route ──► buildSheet()
   │         ├─ MappingConverterRegistrar.registerForWriteSheet() (Sheet-scoped auto-mapping + user Converter chain fallback)
   │         ├─ Handle HeadGenerator or include / exclude / onlyExcelProperty column pruning
   │         ├─ Auto-attach handlers per annotations: MergeCell / Validation / ConditionalStyle / Image / ExcelLine / SheetStyle / Progress
   │         └─ config.isFill() ? writer.fill(data, sheet) : writer.write(data, sheet)
   │
   └─ finally: writer.finish() (triggers WorkbookWriteHandler.afterWorkbookDispose) ──► ExcelMappingContext.popScope()
```

### 4.2 Import Pipeline

```text
[Declarative] Controller parameter @ImportExcel List<T>
   └─ ImportExcelArgumentResolver ──► Extracts MultipartFile or ServletBridge.getInputStream ──► Builds ImportConfig
                                                                                                      │
[Programmatic] FastExcelPlus.read(...) / .doReadBatch(...) / .readSheets(...) ──► Builds ImportConfig / SheetReadTask
                                                                                                      │
                                      ┌───────────────────────────────────────────────────────────────┘
                                      ▼
                       ExcelImportEngine.importExcel(inputStream, config)
   ├─ Route 1: Entity has @FlattenList ──► FlattenListReadListener (reads headerless Maps row-by-row, groups master fields back into List)
   ├─ Route 2: Standard entity read
   │    ├─ Has @ExcelImage & non-BASE64 mode ──► Pre-reads byte[] for HybridImageReadListener to extract POI Drawing floating images
   │    ├─ No images ──► Instantiates ReadListener (DefaultAnalysisEventListener, or CrossFieldValidationListener if cross-field rules exist)
   │    ├─ If progress callback configured ──► Wraps with ProgressReadListenerWrapper
   │    ├─ ExcelMappingContext.pushScope(config.getMappings())
   │    ├─ Builds ExcelReaderBuilder (registers date/image/nested/user custom Converters)
   │    ├─ Builds ExcelReaderSheetBuilder ──► MappingConverterRegistrar.registerForReadSheet() (Sheet-scoped auto-mapping)
   │    └─ sheetBuilder.doRead() ──► Returns ImportResult<T>(validDataList, errorMessageList)
   │
   └─ [MVC Post-Processing] ImportExcelArgumentResolver populates Spring BindingResult & request["excelErrors"];
                            WebRequestInterceptor.afterCompletion guarantees cleanup of ExcelMappingContext
```

> **Specialized Paths for Large Files & Multi-Sheet Workbooks:**
> - **Streaming Batch Import (`importBatch`)**: Uses an internal `BatchReadListener<T>` that invokes `Consumer<List<T>>` and clears its buffer every `batchSize` rows, keeping heap memory constant at $O(\text{batchSize})$.
> - **Single-Pass Multi-Sheet Import (`importMultiSheet`)**: Opens the workbook package once with a single `ExcelReader`, then sequentially reads each `ReadSheet` built from `SheetReadTask` with isolated `Head`, `Converter`, and `MappingScope`.

---

## 5. Deep Dive into the Six Core Subsystems

### 5.1 Auto-Configuration & Cross-Generation Compatibility (Spring Boot 2/3/4 & Non-Web)

1. **Decoupled Web & Non-Web Auto-Configuration (`ExportExcelAutoConfiguration`)**:
   - The outer `@AutoConfiguration` has no `@ConditionalOnWebApplication` restriction and directly `@Import`s `{ExcelHandlerConfiguration.class, DictServiceConfiguration.class}`. This guarantees that background batch jobs, Dubbo services, and CLI apps still get `ExcelExportEngine`, `ExcelImportEngine`, and `DictService` auto-wired into `FastExcelPlus`.
   - All components depending on `spring-webmvc` (`ManySheetWriteHandler`, `SingleSheetWriteHandler`, `ExportExcelReturnValueHandler`, `ImportExcelArgumentResolver`, `DynamicNameAspect`, `WebRequestInterceptor`) are isolated inside a static inner class `WebMvcConfiguration` guarded by `@ConditionalOnWebApplication(type = SERVLET)` and `@ConditionalOnClass(RequestMappingHandlerAdapter.class)`.
   - **Avoiding Spring Boot 3/4 Circular Dependencies & Package Moves**: `WebMvcConfiguration` implements both `WebMvcConfigurer` (registering the cleanup interceptor) and `SmartInitializingSingleton` (prepending custom ReturnValueHandler / ArgumentResolver to `RequestMappingHandlerAdapter`), using `ObjectProvider<...>` for lazy injection. This prevents circular initialization between `WebMvcConfigurer` and `RequestMappingHandlerAdapter` and avoids referencing `WebMvcAutoConfiguration` whose package moved across Boot 3/4.
2. **Zero-Dependency Servlet Bridge (`ServletBridge`)**:
   - Core code never imports `javax.servlet` or `jakarta.servlet` directly. At runtime, it invokes `setContentType`, `setHeader`, `getOutputStream`, and `getInputStream` via reflection on the passed `Object response / request`, caching `Method` handles per `Class<?>`.
   - **JDK 17+ Module Encapsulation Safety**: `findPublicMethod` searches `Class.getInterfaces()` first to locate methods declared on `public` interfaces (such as `jakarta.servlet.http.HttpServletResponse`) rather than package-private container implementations, preventing illegal reflective access errors.
3. **Dual Bean Validation Adapter (`Validators`)**:
   - Uses `Class.forName(..., false, cl)` at class load time to probe both `jakarta.validation` and `javax.validation` and caches a reflective adapter. If neither is on the classpath, validation gracefully degrades to returning an empty set without throwing `NoClassDefFoundError`.

### 5.2 Unified Bidirectional Mapping Subsystem (`io.gitee.mapping`)

Introduced in v2.2 to eliminate three classic pain points—writing a separate `Converter` for every enum/status field, N+1 database lookups per row inside converters, and global converters polluting unrelated fields:

- **Unified Metadata Abstraction (`FieldMappingMeta` + `MappingMetadataCache`)**:
  Unifies 4 declaration styles into `FieldMappingMeta`, cached permanently per `Field`:
  1. `@ExcelEnum` (zero-reflection for enums implementing `ExcelEnumValue`, or reflective `valueField`/`labelField` for legacy third-party enums);
  2. Enum fields implementing `ExcelEnumValue` (**zero annotations** required);
  3. `@ExcelMap` (supports inline static `{"1=Enabled", "0=Disabled"}`, runtime dynamic `key = "deptMap"`, and Spring/reflective `provider = XxxProvider.class`);
  4. `@ExcelDict` (integrates with `DictService` while keeping legacy explicit `DictConverter` 100% compatible).
- **Cross-Type Bidirectional Indexing (`BiMapping` + `MappingTypeConverter`)**:
  `BiMapping` maintains both raw object indices and `String.trim()` normalized indices, allowing lossless round-trips even when enum codes are `Integer(1)` and DTO fields are `String` (or `Boolean` paired with `"1=Yes"`). `MappingTypeConverter` uses `BigDecimal.intValueExact() / longValueExact()` to prevent silent numeric overflow truncation.
- **Stack-Based Thread Scope & Provider Caching (`ExcelMappingContext`)**:
  - `SCOPE_STACK` (`Deque`): Automatically pushed on every `ExcelExportEngine.export` / `ExcelImportEngine.importExcel` call and popped in `finally`, **caching `(providerClass, key)` lookup results for the entire operation** (10,000 rows trigger `ExcelMappingProvider.getMapping` only once).
  - `MANUAL_MAPPINGS`: Supports calling `ExcelMappingContext.put("deptMap", map)` in Spring MVC controllers, with guaranteed `clear()` cleanup via `ExportExcelReturnValueHandler` and `WebRequestInterceptor.afterCompletion` to prevent thread-pool leaks.
- **Sheet-Scoped Isolation & User Converter Chaining (`MappingConverterRegistrar` + `AutoMappingConverter`)**:
  - FastExcel's `WriteWorkbookHolder` / `ReadWorkbookHolder` directly references `DefaultConverterLoader`'s global static `Map`, so registering generic converters at the workbook level pollutes global state. `MappingConverterRegistrar` strictly registers `AutoMappingConverter<T>` at the **`Sheet` level (on a copied `converterMap`)** only for field types that actually carry mapping metadata.
  - When a DTO contains both `@ExcelMap private String status` and a plain `private String name`, and the user also registered a custom `Converter<String>`, `AutoMappingConverter` applies bidirectional mapping to annotated fields and **delegates plain fields to the user's custom `Converter` first**, falling back to FastExcel's built-in converter snapshot otherwise.

### 5.3 POI Write Handlers & SXSSF Streaming Coordination

All annotation-driven `WriteHandler`s resolve column positions via `ExcelColumnIndexResolver.resolveFieldColumnIndexes(writeSheetHolder, clazz)`:
- **Aligned with Dynamic Column Pruning**: Reads `writeSheetHolder.getExcelWriteHeadProperty().getHeadMap()` after FastExcel has applied `include` / `exclude` / `onlyExcelProperty` filtering, ensuring merges, images, validations, comments, and conditional formats land on the exact rendered column even when leading columns are excluded. Falls back to static resolution (superclass fields first, explicit `index` reserved first) when no runtime header context exists.

Based on POI's memory model, `WriteHandler`s fall into two coordination categories:

| Handler | Annotation / Config | Hook Timing | SXSSF Streaming Strategy |
| :--- | :--- | :--- | :--- |
| `ConditionalStyleWriteHandler` | `@ConditionalStyle` | `afterCellDispose` | **SXSSF-safe**: Evaluates conditions as each cell is written and caches cloned/merged `CellStyle` per workbook (ordered at `FILL_STYLE + 100` to avoid being overwritten) |
| `ImageWriteHandler` | `@ExcelImage` | `afterCellDispose` + `afterWorkbookDispose` | **SXSSF-safe**: Expands `Row` height immediately in `afterCellDispose` (before row flush makes `getRow` return `null`) and clears cell text; sets column widths and inserts anchored pictures at workbook dispose |
| `MergeCellWriteHandler` | `@ExcelMerge` + `autoMerge` | `afterRowDispose` + `afterWorkbookDispose` | **SXSSF-safe**: Buffers text values of merge columns and `dependOn` columns row-by-row; applies merged regions in bulk via `addMergedRegionUnsafe` at finish |
| `ExcelLineWriteHandler` | `@ExcelLine` | `afterRowDispose` | **SXSSF-safe**: Writes per-sheet 1-based incrementing row numbers inline |
| `ExcelValidationWriteHandler` | `@ExcelValidation` | `afterSheetCreate` | **SXSSF-safe**: Attaches dropdown/range/formula constraints on sheet creation (XSSF dates use serial values to avoid subtraction-formula ambiguity) |
| `ExcelSheetStyleWriteHandler` | `@ExcelSheetStyle` | `afterSheetCreate` | **SXSSF-safe**: Configures freeze panes, auto-filter over exact column range, zoom, and gridlines on sheet creation |
| `ConditionalFormatWriteHandler` | `@ConditionalFormat(s)` | `afterSheetCreate` + `afterWorkbookDispose` | **SXSSF-safe** (attaches native DataBar/ColorScale/IconSet/DXF formula rules via `SXSSFWorkbook.getXSSFWorkbook()`, registered once per workbook) |
| `ProgressWriteHandler` | `@ExportProgress` / Builder | `afterRowDispose` + `afterWorkbookDispose` | **SXSSF-safe**: Guarantees `onStart` and `onComplete` fire strictly once |
| `ExcelWatermarkWriteHandler` | `@ExcelWatermark` / `WatermarkConfig` | `afterWorkbookDispose` | Engine auto-switches to `inMemory=true`; **renders and embeds only 1 PNG per workbook**, shared across all sheets via the same `pictureIdx` |
| `ExcelChartWriteHandler` | `@ExcelChart` / `ChartConfig` | `afterSheetCreate` + `afterWorkbookDispose` | Engine auto-switches to `inMemory=true`; renders line/column/bar/area/pie/scatter charts via XDDF |
| `ExcelCommentWriteHandler` | `@ExcelComment` | `afterSheetCreate` + `afterWorkbookDispose` | Engine auto-switches to `inMemory=true`; registered once per workbook, writes header comments and dynamic `{value}/{row}/{col}` data comments per sheet |

### 5.4 Complex Data Structure Transformation Pipelines

For non-flat DTOs (nested objects, one-to-many child lists, dynamic key-value columns, master-detail relations), the framework provides 5 transformation pipelines alongside standard entity mapping:

1. **Single-Column Path Extraction & Reconstruction (`@NestedProperty` + `NestedObjectConverter`)**: Supports `dept.leader.name`, `items[0]`, `tags[*]`, and `ext[city]` path expressions—extracting deep values on export and instantiating nested object chains on import.
2. **Multi-Column Object Flattening (`@FlattenProperty` + `FlattenFieldProcessor`)**: Recursively flattens all `@ExcelProperty` fields of nested objects into top-level columns (automatically applying `prefix` / `suffix`).
3. **One-to-Many List Expansion & Aggregation (`@FlattenList`)**:
   - **Export (`ListEntityExpander`)**: Expands parent objects into multiple rows by child `List`s, supporting `MAX_LENGTH`, `MIN_LENGTH`, and precomputed-stride `CARTESIAN` product strategies while calculating vertical merge ranges for master fields.
   - **Import (`FlattenListReadListener`)**: Reads rows as `Map<Integer, String>`, grouping consecutive rows with identical master fields back into the parent object's `List` (while also populating nested `@FlattenProperty` fields).
4. **Dynamic Header Export (`@DynamicHeaders` + `DynamicHeaderProcessor`)**: Scans the union of keys across `Map` or `List` dynamic properties in the dataset to generate header columns and align row cells at runtime.
5. **Master-Detail Multi-Sheet Hyperlinks (`@RelatedSheet` + `MultiSheetRelationProcessor`)**: Automatically excludes related collection fields from the master sheet, writes aggregated child records to dedicated detail sheets, tracks the exact starting row of each master record's children, and generates internal `'DetailSheet'!A{row}` hyperlinks.

### 5.5 Multi-Layer Validation & Fault-Tolerant Reading

Import validation is organized into three composable layers:

- **Layer 1: Single-Field Constraints (enabled by default)**: `DefaultAnalysisEventListener` invokes `Validators.validateToFieldErrors(row)` for standard constraints (`@NotBlank`, `@Email`, `@Min`, etc.), extracting `@ExcelProperty` column names into structured `FieldError` and row-level `ErrorMessage` (with 1-based row numbers).
- **Layer 2: Cross-Field & Cross-Row Uniqueness (`CrossFieldValidationListener`)**:
  - `CrossValidationMetadataCache` pre-compiles class- and field-level cross-field annotations into stateless `CrossValidationRule` lists on first inspection (including pre-compiled regexes and read-only sandboxed `SimpleEvaluationContext` SpEL expressions).
  - Field reads go through `FieldAccessorCache`, backed by `MethodHandles.Lookup.unreflectGetter` (keyed by `Class<?>` for multi-ClassLoader isolation, using a `MISSING` sentinel to avoid repeated reflection on absent fields).
  - Cross-row uniqueness is checked by a per-import `UniqueValidator` using `List<Object>` + `NULL_SENTINEL` as `HashSet` composite keys—eliminating string-delimiter collisions and accurately supporting `ignoreNull = false`.
- **Layer 3: Low-Level Type Conversion Tolerance (`ErrorCollectingReadListener`)**:
  When invoking `FastExcel.read(..., listener)` directly and wanting to **continue parsing without aborting** on cell conversion errors (such as letters in a numeric column throwing `ExcelDataConvertException`), this listener captures sheet name, 1-based row number, header name, and raw cell text into `ExcelReadError`, supporting error-count circuit breaking and batch persistence callbacks (e.g., every 500 rows).

### 5.6 Security, Image & Template Utilities

- **Image Loading & Security Boundaries (`ImageUtils`)**: Unified loader for local files, Base64 strings, and HTTP(S) URLs (with cross-protocol redirect following, a `20MB` per-image memory cap, and optional per-connection SSL verification bypass). Private network addresses (e.g., internal MinIO/OSS) are allowed by default; for untrusted public inputs, set `-Dfastexcel.image.allowPrivateNetwork=false` to block private IPs against SSRF.
- **Workbook Encryption & Decryption (`ExcelEncryptionUtil`)**: Complements export-time `.password(...)` with post-hoc file/stream encryption and decryption built on POI's `POIFSFileSystem`, supporting both `STANDARD` and `AGILE` (AES) algorithms plus `isEncrypted` detection.
- **Data Masking (`@Desensitize` + `DesensitizeConverter`)**: Built-in one-way export masking for 9 sensitive data types including phone numbers, ID cards, bank cards, emails, names, and addresses.

---

## 6. Extension Points (SPI)

The framework exposes 5 core extension interfaces—register them as Spring beans or pass them via annotations/builders:

| Extension Interface | Lifecycle Phase | Typical Use Case |
| :--- | :--- | :--- |
| `ExcelMappingProvider` | Import & Export field conversion | Load key-value mappings dynamically from DB/cache by `key` (automatically queried only once per import/export scope) |
| `DictService` | Import & Export dictionary conversion | Connect to an enterprise dictionary center for bidirectional translation of all `@ExcelDict(dictType = "...")` fields |
| `HeadGenerator` | Export sheet header building | Dynamically build multi-level headers and excluded field sets based on tenant config, permissions, or DB metadata |
| `WriterBuilderEnhancer` | Export writer/sheet construction | Globally attach corporate style strategies, fonts, or third-party `WriteHandler`s |
| `ExportProgressListener` / `ImportProgressListener` | Full import & export lifecycle | Push real-time progress percentages and error notifications to frontends via Redis or `SseEmitter` |

---

## 7. Contributor Reading Guide

If you are onboarding to `fast-excel-plus`, the following 15-minute walkthrough covers the core codebase:

### 7.1 Four-Step Codebase Walkthrough

1. **Auto-Configuration (2 min)**: Start with `ExportExcelAutoConfiguration` and `ExcelHandlerConfiguration` to see how non-web core beans and Servlet MVC beans are registered separately.
2. **Dual Core Engines (5 min)**: Read `ExcelExportEngine#export` and `ExcelImportEngine#importExcel`—90% of the framework's features are orchestrated in these two methods.
3. **Bidirectional Mapping (4 min)**: Trace `MappingConverterRegistrar` → `AutoMappingConverter` → `FieldMappingMeta` → `ExcelMappingContext` to understand zero-converter auto-mapping and scope-level caching.
4. **MVC Bridging (4 min)**: Read `AbstractSheetWriteHandler`, `ImportExcelArgumentResolver`, and `ServletBridge` to see how annotations translate into `ExportConfig` / `ImportConfig` and integrate with HTTP responses and `BindingResult`.

### 7.2 Quick Recipes for Common Extensions

- **Adding a new cell/sheet-level export enhancement annotation** (e.g., custom freeze or comment behavior):
  1. Define the annotation in `io.gitee.annotation`.
  2. Implement FastExcel's `CellWriteHandler` / `RowWriteHandler` / `SheetWriteHandler` / `WorkbookWriteHandler` in `io.gitee.handle`, always resolving column indices via `ExcelColumnIndexResolver.resolveFieldColumnIndexes(writeSheetHolder, clazz)` (mind `SXSSF` row flushing).
  3. Wire it in `ExcelExportEngine#buildWriter` (once per workbook) or `ExcelExportEngine#buildSheet` (per sheet) based on annotation presence, and expose matching options on `ExportConfig` / `SheetConfig` and `FastExcelPlusBuilder` if needed programmatically.
- **Adding a new cross-field validation rule**:
  1. Add the validation annotation in `io.gitee.annotation.cross`.
  2. Implement `CrossValidationRule` in `io.gitee.validation.rule` (read fields via `FieldAccessorCache.getFieldValue` and build errors with `ValidationHelper`).
  3. Register annotation scanning in `CrossValidationMetadataCache#parseMetadata`—`CrossFieldValidationListener` will pick it up automatically.
