---
title: Feature Map
outline: [2, 3]
---

# 🗺️ Feature Map

`fast-excel-plus` provides 30+ enterprise-grade Excel read/write capabilities, with **annotation-driven and programmatic APIs powered by the exact same core engines**.  
Filter by category or enter keywords (such as `merge`, `image`, `masking`, `multi-sheet`, `large file`, `@ExcelDict`) to jump straight to the right documentation.

<FeatureFinder />

---

## Quick Selection by Use Case

| Use Case | Recommended Entry | Core Annotations / APIs | Documentation |
| :--- | :--- | :--- | :--- |
| Export & download directly from a Controller | Declarative Annotations | `@ExportExcel` + `@Sheet` | [Basic Export](/en/export/basic-export) |
| Export to OSS or local disk from Service / Cron / MQ | Programmatic Export | `FastExcelPlus.export()` | [Single / Multi-Sheet & Streaming Export](/en/programmatic/export) |
| Dynamic conditional export to `HttpServletResponse` | Programmatic Web | `FastExcelWeb.writeTo()` | [Web Response Export](/en/programmatic/web-export) |
| Upload & validate Excel files in a Controller | Declarative Annotations | `@ImportExcel` + `BindingResult` | [Basic Import](/en/import/basic-import) |
| Import million-row files without OOM | Programmatic Streaming | `FastExcelPlus.read().doReadBatch()` | [Batch & Multi-Sheet Import](/en/programmatic/batch-and-multi-sheet) |
| One workbook with multiple sheets of different schemas | Programmatic / Annotations | `FastExcelPlus.readSheets()` / `.sheet()` | [Multi-Sheet Export](/en/export/multi-sheet) / [Multi-Sheet Import](/en/programmatic/batch-and-multi-sheet) |
| Order + line items (one-to-many master-detail) | Entity Annotations | `@FlattenList` | [List Expansion](/en/export/list-expand) / [List Aggregation Import](/en/import/list-aggregation) |
| Complex reports preserving fixed headers and formulas | Template Fill | `FastExcelPlus.fill()` / `template` | [Template Export & Fill](/en/export/template-export) |
| Validate "endDate > startDate" or conditional required fields | Cross-Field Validation | `@FieldsCompare` / `@RequiredIf` (10 rules) | [Cross-Field Validation](/en/import/cross-field-validation) |
| Bidirectional enum / static map / dynamic lookup conversion | Entity Annotations + Context | `@ExcelEnum` / `@ExcelMap` / `ExcelEnumValue` | [Enum & Map Bidirectional Mapping](/en/advanced/enum-map-mapping) |
| Mask phone/ID numbers or integrate a global dictionary service | Entity Annotations | `@Desensitize` / `@ExcelDict` | [Data Masking](/en/advanced/data-masking) / [Dictionary Conversion](/en/advanced/dict-conversion) |
| Generate import templates with sample data | Utility | `ExcelTemplateGenerator` | [Import Template Generator](/en/import/template-generator) |
| Auto row numbering on export / error row tracking on import | Entity Annotations | `@ExcelLine` | [Auto Row Number](/en/advanced/row-number) |
| Watermarks, charts, dropdowns, comments, or password protection | Entity/Global Annotations & Utils | `@ExcelWatermark` / `@ExcelChart` / `@ExcelValidation` / `@ExcelComment` / `ExcelEncryptionUtil` | [Advanced Features](/en/advanced/data-validation) |
| Upload-preview-confirm workflow / async SSE progress | Production Recipes | `Preview` / `@Async` + `SseEmitter` | [Import Preview](/en/practice/preview-import) / [Async & SSE Progress](/en/practice/async-sse-progress) |
