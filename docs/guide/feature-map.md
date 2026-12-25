---
title: 功能导航地图
outline: [2, 3]
---

# 🗺️ 功能导航地图

`fast-excel-plus` 提供 30+ 项企业级 Excel 读写增强能力，**注解声明式与编程式引擎完全同源**。  
你可以按分类筛选或直接输入关键词（如 `合并`、`图片`、`脱敏`、`多Sheet`、`大文件`、`@ExcelDict`），快速定位对应文档。

<FeatureFinder />

---

## 按使用场景快速选型

| 你的业务场景 | 推荐入口 | 核心注解 / API | 文档直达 |
| :--- | :--- | :--- | :--- |
| Controller 直接导出下载文件 | 注解声明式 | `@ExportExcel` + `@Sheet` | [基本导出](/export/basic-export) |
| Service / 定时任务 / MQ 导出到 OSS 或本地 | 编程式导出 | `FastExcelPlus.export()` | [单 / 多 Sheet 与流式导出](/programmatic/export) |
| Controller 动态条件导出到 `HttpServletResponse` | 编程式 Web | `FastExcelWeb.writeTo()` | [Web 响应导出](/programmatic/web-export) |
| Controller 接收上传文件并校验 | 注解声明式 | `@ImportExcel` + `BindingResult` | [基本导入](/import/basic-import) |
| 百万行大文件导入（防 OOM） | 编程式流式 | `FastExcelPlus.read().doReadBatch()` | [大文件分批与多 Sheet 导入](/programmatic/batch-and-multi-sheet) |
| 一个 Excel 含多张不同结构的 Sheet | 编程式 / 注解 | `FastExcelPlus.readSheets()` / `.sheet()` | [多 Sheet 导出](/export/multi-sheet) / [多 Sheet 导入](/programmatic/batch-and-multi-sheet) |
| 订单 + 商品明细（一对多主子表） | 实体注解 | `@FlattenList` | [List 展开](/export/list-expand) / [聚合导入](/import/list-aggregation) |
| 复杂报表保留固定表头和公式 | 模板填充 | `FastExcelPlus.fill()` / `template` | [模板导出与填充](/export/template-export) |
| 需要校验「结束日期 > 开始日期」或条件必填 | 跨字段校验 | `@FieldsCompare` / `@RequiredIf` 等 10 种规则 | [跨字段校验](/import/cross-field-validation) |
| 枚举码值 / 静态键值 / 动态关联表双向转换 | 实体注解 + 上下文 | `@ExcelEnum` / `@ExcelMap` / `ExcelEnumValue` | [枚举与 Map 双向映射](/advanced/enum-map-mapping) |
| 导出前隐藏手机号 / 身份证 / 对接全局字典中心 | 实体注解 | `@Desensitize` / `@ExcelDict` | [数据脱敏](/advanced/data-masking) / [字典转换](/advanced/dict-conversion) |
| 一键生成带示例数据的导入模板 | 工具类 | `ExcelTemplateGenerator` | [导入模板生成](/import/template-generator) |
| 导出自动编号 / 导入定位错误行号 | 实体注解 | `@ExcelLine` | [自动行号](/advanced/row-number) |
| 需要水印、图表、下拉框、批注或密码保护 | 实体/全局注解与工具 | `@ExcelWatermark` / `@ExcelChart` / `@ExcelValidation` / `@ExcelComment` / `ExcelEncryptionUtil` | [高级特性](/advanced/data-validation) |
| 上传预览确认入库 / 大文件异步 SSE 进度 | 企业实战 | `Preview` / `@Async` + `SseEmitter` | [导入预览](/practice/preview-import) / [异步与 SSE](/practice/async-sse-progress) |
