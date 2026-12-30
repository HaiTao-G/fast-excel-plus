# Introduction

fast-excel-plus is an Excel import/export enhancement library built on top of [FastExcel](https://github.com/apache/fesod). It enables annotation-driven Excel reading and writing without boilerplate file-handling code—just add annotations to your entity classes and controller methods to get started quickly.

## Features

- **Simple to Use** — Annotation-driven Excel import and export out of the box
- **Feature-Rich** — Supports single/multi-sheet, template export, data validation, and more
- **Flexible Customization** — Supports custom converters and style handlers
- **Unified Bidirectional Mapping** — Automatic bidirectional conversion via `@ExcelEnum`, `ExcelEnumValue`, `@ExcelMap` (static/dynamic/provider), and `@ExcelDict` without writing custom `converter` classes
- **Dictionary Conversion** — Automatic conversion between dictionary codes and labels via a global `DictService`
- **Data Masking** — Built-in desensitization for sensitive data such as phone numbers and ID card numbers
- **Internationalization (i18n)** — Internationalized Excel headers
- **Data Validation** — Automatic bean and cross-field validation during import
- **Empty Data Export** — Export empty Excel files containing headers only
- **Cell Merging** — Automatic merging of identical values, with dependency-based merge support
- **Progress Callbacks** — Real-time progress monitoring for exports and imports
- **Nested Object Export** — Extract field values from nested objects, collections, and Maps
- **Automatic Object Flattening** — Automatically flatten all fields of nested objects
- **List Expansion** — Expand `List` collections into multiple rows
- **Conditional Styling** — Automatically apply different cell styles based on cell values
- **Dynamic Headers** — Dynamically generate header columns from data
- **Nested Object Import** — Automatically instantiate and populate nested objects during import
- **List Aggregation Import** — Aggregate multiple rows back into objects containing `List` fields
- **Excel Data Validation** — Add dropdowns and validation rules to Excel columns
- **Multi-Sheet Relations** — Automatically export master records and related detail collections to separate sheets
- **Freeze Panes** — Freeze specified rows and columns
- **Conditional Formatting** — Supports data bars, color scales, icon sets, and formula rules
- **Comments** — Add cell comments to headers and data cells
- **Image Export** — Embed images directly into Excel cells
- **Excel Encryption** — Password-protect Excel workbooks
- **Watermarks** — Add watermark protection to Excel sheets
- **Chart Export** — Automatically generate charts in Excel workbooks

## Requirements

- JDK 11+ (JDK 17+ for Spring Boot 4.x)
- Spring Boot 2.7+, 3.x, or 4.x

## Acknowledgements

- [FastExcel](https://github.com/apache/fesod) — Open-source Excel processing library originally developed by Alibaba
- [Spring Boot](https://spring.io/projects/spring-boot) — Spring Boot framework

## License

This project is licensed under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0).
