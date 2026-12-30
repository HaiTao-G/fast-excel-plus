<script setup lang="ts">
import { ref, computed } from 'vue'
import { useData, withBase } from 'vitepress'

const { lang } = useData()
const isEn = computed(() => (lang.value || '').toLowerCase().startsWith('en'))

interface FeatureItem {
  title: string
  titleEn: string
  category: string
  badge: string
  icon: string
  desc: string
  descEn: string
  link: string
  keywords: string[]
}

const categories = computed(() =>
  isEn.value
    ? [
        { id: 'all', label: 'All Features' },
        { id: 'export', label: 'Export' },
        { id: 'import', label: 'Import & Validation' },
        { id: 'complex', label: 'Complex Modeling' },
        { id: 'visual', label: 'Styles & Visuals' },
        { id: 'security', label: 'Security & Mapping' },
        { id: 'programmatic', label: 'Programmatic API' },
        { id: 'practice', label: 'Enterprise Practice' },
      ]
    : [
        { id: 'all', label: '全部功能' },
        { id: 'export', label: '数据导出' },
        { id: 'import', label: '数据导入与校验' },
        { id: 'complex', label: '复杂结构建模' },
        { id: 'visual', label: '样式与视觉增强' },
        { id: 'security', label: '安全与转换' },
        { id: 'programmatic', label: '编程式 API' },
        { id: 'practice', label: '企业级实战' },
      ],
)

const features: FeatureItem[] = [
  // 编程式 API
  {
    title: '编程式导出（单 / 多 Sheet / 模板）',
    titleEn: 'Programmatic Export (Single / Multi-Sheet / Template)',
    category: 'programmatic',
    badge: 'FastExcelPlus.export()',
    icon: '⚡',
    desc: '在 Service、定时任务、MQ 中零 Servlet 依赖导出至 OutputStream、本地文件或 InputStream',
    descEn: 'Zero-Servlet export to OutputStream, files, or InputStream in Services, scheduled jobs, or MQ consumers',
    link: '/programmatic/export',
    keywords: ['编程式', 'export', 'writeTo', 'asInputStream', 'oss', '非web', '定时任务', 'streaming'],
  },
  {
    title: 'Web 响应导出（隔离 Servlet）',
    titleEn: 'Web Response Export (Servlet-Isolated)',
    category: 'programmatic',
    badge: 'FastExcelWeb.writeTo()',
    icon: '🌐',
    desc: '动态组装条件后写出 HttpServletResponse，自动编码文件名并隔离 javax.servlet 依赖',
    descEn: 'Write directly to HttpServletResponse with automatic filename encoding and javax/jakarta Servlet bridge',
    link: '/programmatic/web-export',
    keywords: ['FastExcelWeb', 'response', '下载', 'servlet', 'springboot3', 'download'],
  },
  {
    title: '编程式导出进阶（水印 / 图表 / 实例）',
    titleEn: 'Advanced Programmatic Export (Watermark / Charts / Instances)',
    category: 'programmatic',
    badge: 'WatermarkConfig / ChartConfig',
    icon: '🎨',
    desc: '编程式配置水印、多图表、进度回调，并支持直接传入带参数的 WriteHandler 与 Converter 实例',
    descEn: 'Configure watermarks, charts, progress listeners, and stateful WriteHandler/Converter instances programmatically',
    link: '/programmatic/export-advanced',
    keywords: ['编程式水印', '编程式图表', 'writeHandler', 'converter', 'engine', 'watermark', 'chart'],
  },
  {
    title: '编程式基础导入与结果校验',
    titleEn: 'Programmatic Import & Validation Result',
    category: 'programmatic',
    badge: 'FastExcelPlus.read()',
    icon: '📥',
    desc: '支持流/文件/字节数组与加密密码读取，通过 ImportResult 同时拿到合法数据与行级错误',
    descEn: 'Read streams, files, byte arrays, or encrypted workbooks with ImportResult containing valid rows and row-level errors',
    link: '/programmatic/import',
    keywords: ['编程式导入', 'read', 'password', 'ImportResult', '校验', 'import'],
  },
  {
    title: '大文件分批流式与多 Sheet 导入',
    titleEn: 'Batched Streaming & Multi-Sheet Import',
    category: 'programmatic',
    badge: 'doReadBatch() / readSheets()',
    icon: '🌊',
    desc: '大文件按批次消费（防 OOM），或单次打开工作簿并行按索引/名称解析多个 Sheet',
    descEn: 'Consume large files in batches to prevent OOM, or parse multiple sheets in a single pass by index or name',
    link: '/programmatic/batch-and-multi-sheet',
    keywords: ['多sheet导入', 'readSheets', 'doReadBatch', '大文件', '流式', '分批', 'batch', 'multi-sheet'],
  },
  // 数据导出
  {
    title: '注解一键导出',
    titleEn: 'One-Annotation Export',
    category: 'export',
    badge: '@ExportExcel',
    icon: '📤',
    desc: 'Controller 方法返回 List 即可自动生成下载响应，支持 include/exclude 与 onlyExcelProperty',
    descEn: 'Return a List from a Controller method to stream a download response with include/exclude filtering',
    link: '/export/basic-export',
    keywords: ['导出', 'basic', 'ExportExcel', '下载', 'controller'],
  },
  {
    title: '多 Sheet 导出',
    titleEn: 'Multi-Sheet Export',
    category: 'export',
    badge: '@Sheet / .sheet()',
    icon: '📑',
    desc: '同时导出多个不同数据结构的 Sheet 页，独立配置名称、过滤字段与合并策略',
    descEn: 'Export multiple heterogeneous sheets with independent names, column filters, and merge policies',
    link: '/export/multi-sheet',
    keywords: ['多sheet', 'multi', 'sheet', '多个工作表'],
  },
  {
    title: '模板导出与数据填充',
    titleEn: 'Template Export & Data Fill',
    category: 'export',
    badge: 'template / fill',
    icon: '📋',
    desc: '基于预置 Excel 模板精准保留复杂排版与公式，支持单条与列表循环填充',
    descEn: 'Preserve complex layouts and formulas from Excel templates with single-object and list-loop fill',
    link: '/export/template-export',
    keywords: ['模板', 'fill', 'template', '报表'],
  },
  {
    title: 'SpEL 动态文件名',
    titleEn: 'Dynamic Filename with SpEL',
    category: 'export',
    badge: 'SpEL #param',
    icon: '🏷️',
    desc: '使用 SpEL 表达式从方法参数或当前日期动态拼接下载文件名，自动处理中文编码',
    descEn: 'Build download filenames dynamically via SpEL expressions using method parameters or dates',
    link: '/export/dynamic-filename',
    keywords: ['文件名', 'spel', '动态', '中文乱码', 'filename'],
  },
  {
    title: '同值自动合并单元格',
    titleEn: 'Auto Merge Identical Cells',
    category: 'export',
    badge: '@ExcelMerge',
    icon: '🔗',
    desc: '支持分组级联（父列不同时不合并子列）的纵向相同值自动合并单元格',
    descEn: 'Automatically merge vertical identical cells with cascading parent-column dependency support',
    link: '/export/merge-cells',
    keywords: ['合并', 'merge', '单元格', '级联'],
  },
  {
    title: '导出进度实时回调',
    titleEn: 'Real-Time Export Progress Callback',
    category: 'export',
    badge: '@ExportProgress',
    icon: '📈',
    desc: '按可配置行间隔触发开始、进度百分比、完成与异常回调，方便接入 SSE/WebSocket',
    descEn: 'Trigger start, percentage progress, completion, and error callbacks at configurable row intervals',
    link: '/export/progress-callback',
    keywords: ['进度', 'progress', 'websocket', 'sse', '大数据'],
  },
  // 复杂结构
  {
    title: '嵌套对象提取与展开导出',
    titleEn: 'Nested Object Extraction & Flattening Export',
    category: 'complex',
    badge: '@NestedProperty / @FlattenProperty',
    icon: '🧬',
    desc: '支持点号路径提取深层属性（如 dept.manager.name）或自动将嵌套对象展开为多列',
    descEn: 'Extract deep dot-path properties (e.g. dept.manager.name) or flatten nested objects into columns',
    link: '/export/nested-object',
    keywords: ['嵌套', 'nested', 'flatten', '对象', '级联属性'],
  },
  {
    title: 'List 一对多展开导出',
    titleEn: 'One-to-Many List Expansion Export',
    category: 'complex',
    badge: '@FlattenList',
    icon: '📦',
    desc: '主子表（如订单 + 商品明细列表）自动拆分为多行，并智能合并主表字段单元格',
    descEn: 'Expand master-detail lists into multiple rows while intelligently merging parent cells',
    link: '/export/list-expand',
    keywords: ['list', '一对多', '明细', '主子表', '展开', 'FlattenList'],
  },
  {
    title: 'Map 动态表头导出',
    titleEn: 'Map Dynamic Header Export',
    category: 'complex',
    badge: '@DynamicHeaders',
    icon: '🔀',
    desc: '根据数据中的 Map/动态键自动扩展列头，适合自定义表单与动态指标报表',
    descEn: 'Dynamically expand columns from Map keys in data rows — ideal for custom forms and KPI reports',
    link: '/export/dynamic-header',
    keywords: ['动态表头', 'map', '列', 'DynamicHeaders', 'dynamic'],
  },
  {
    title: '多 Sheet 关联超链接导出',
    titleEn: 'Multi-Sheet Linked Hyperlink Export',
    category: 'complex',
    badge: '@RelatedSheet',
    icon: '🧭',
    desc: '主表与子表拆分到不同 Sheet，自动生成可点击跳转的双向 Excel 内部超链接',
    descEn: 'Split master and detail records across sheets with clickable internal Excel hyperlinks',
    link: '/advanced/multi-sheet-linked',
    keywords: ['关联', '超链接', '主子表', 'RelatedSheet', '跳转', 'hyperlink'],
  },
  {
    title: '嵌套对象导入',
    titleEn: 'Nested Object Import',
    category: 'complex',
    badge: '@NestedProperty',
    icon: '🧩',
    desc: '导入时自动按路径实例化嵌套子对象并回填字段值',
    descEn: 'Automatically instantiate nested child objects by dot-path and populate values during import',
    link: '/import/nested-object',
    keywords: ['嵌套导入', 'nested', '子对象'],
  },
  {
    title: 'List 多行聚合导入',
    titleEn: 'Multi-Row List Aggregation Import',
    category: 'complex',
    badge: '@FlattenList',
    icon: '🧱',
    desc: '将多行明细数据按主表字段自动分组聚合回包含子集合的对象结构',
    descEn: 'Group multiple detail rows by master key back into parent objects with child lists',
    link: '/import/list-aggregation',
    keywords: ['聚合', 'list导入', '主子表导入', 'FlattenList', 'aggregation'],
  },
  // 导入与校验
  {
    title: '注解导入与单字段校验',
    titleEn: 'Declarative Import & Single-Field Validation',
    category: 'import',
    badge: '@ImportExcel',
    icon: '📥',
    desc: 'Controller 参数直接绑定 List，内置 JSR-380 校验注解与 @ExcelLine 行号回填',
    descEn: 'Bind List directly in Controller parameters with built-in JSR-380 validation and @ExcelLine row numbers',
    link: '/import/basic-import',
    keywords: ['导入', 'ImportExcel', 'jsr303', '校验', 'BindingResult', '行号'],
  },
  {
    title: '导入模板自动生成',
    titleEn: 'Automatic Import Template Generator',
    category: 'import',
    badge: 'ExcelTemplateGenerator',
    icon: '📄',
    desc: '根据实体类自动生成带下拉验证、批注与智能示例数据的标准导入模板',
    descEn: 'Generate ready-to-use import templates with dropdown validations, comments, and sample rows from entity classes',
    link: '/import/template-generator',
    keywords: ['模板生成', 'ExcelTemplateGenerator', '导入模板', '示例数据', 'template'],
  },
  {
    title: '10 种跨字段组合校验',
    titleEn: '10 Cross-Field Validation Rules',
    category: 'import',
    badge: '@FieldsCompare / @RequiredIf',
    icon: '🛡️',
    desc: '内置日期/数值比较、条件必填、互斥、至少填一项、表达式、公式计算等 10 种跨字段规则',
    descEn: 'Built-in date/number comparison, conditional required, mutual exclusion, at-least-one, expressions, and formulas',
    link: '/import/cross-field-validation',
    keywords: ['跨字段', '校验', 'validation', '比较', '条件必填', '互斥', '公式', 'cross-field'],
  },
  {
    title: '图片混合导入',
    titleEn: 'Hybrid Image Import',
    category: 'import',
    badge: '@ExcelImage (AUTO)',
    icon: '🖼️',
    desc: '结合 POI Drawing 锚点坐标匹配真实浮动图片与 Base64 单元格文本，支持导出再导入闭环',
    descEn: 'Extract floating POI Drawing images by cell anchor and Base64 cell text for full export-import roundtrips',
    link: '/import/image-import',
    keywords: ['图片导入', 'image', 'drawing', 'base64', '浮动图片'],
  },
  {
    title: '导入进度与行级错误收集',
    titleEn: 'Import Progress & Row-Level Error Collection',
    category: 'import',
    badge: '@ImportProgress / ErrorMessage',
    icon: '📋',
    desc: '收集校验失败的精准行号、字段名与错误原因，不中断合法行读取，支持实时进度回调',
    descEn: 'Collect exact row numbers, field names, and error messages without aborting valid rows, with live progress callbacks',
    link: '/import/progress-and-errors',
    keywords: ['错误', '进度', 'error', 'ErrorMessage', '异常'],
  },
  // 样式与视觉
  {
    title: '自定义样式与构建增强',
    titleEn: 'Custom Styles & Builder Enhancer',
    category: 'visual',
    badge: 'WriterBuilderEnhancer',
    icon: '🎨',
    desc: '自定义表头/内容样式、列宽策略、全局 Converter 与 WriterBuilder/SheetBuilder 扩展点',
    descEn: 'Customize header/content styles, column width strategies, global Converters, and WriterBuilder hooks',
    link: '/export/custom-style',
    keywords: ['样式', '列宽', '字体', 'handler', 'enhancer', 'style'],
  },
  {
    title: '表达式条件样式',
    titleEn: 'Expression-Based Conditional Style',
    category: 'visual',
    badge: '@ConditionalStyle',
    icon: '🎯',
    desc: '根据单元格值动态设置背景色、字体颜色、加粗等样式（如负值标红、高分标绿）',
    descEn: 'Dynamically style cells (background, font color, bold) based on cell values',
    link: '/export/conditional-style',
    keywords: ['条件样式', '高亮', '标红', '颜色', 'ConditionalStyle'],
  },
  {
    title: '原生 Excel 条件格式',
    titleEn: 'Native Excel Conditional Formatting',
    category: 'visual',
    badge: '@ConditionalFormat',
    icon: '📊',
    desc: '写入 Excel 原生条件格式（图标集、数据条、色阶、公式规则），打开即动态生效',
    descEn: 'Write native Excel conditional formatting (icon sets, data bars, color scales, formulas)',
    link: '/advanced/conditional-format',
    keywords: ['条件格式', '数据条', '图标集', '色阶', 'ConditionalFormat'],
  },
  {
    title: '多来源图片导出',
    titleEn: 'Multi-Source Image Export',
    category: 'visual',
    badge: '@ExcelImage',
    icon: '📷',
    desc: '支持网络 URL、本地路径、Base64、byte[] 与多图列表导出，自动调整单元格宽高',
    descEn: 'Export images from URLs, local files, Base64, byte[], and image lists with configurable anchor modes',
    link: '/advanced/image-export',
    keywords: ['图片导出', 'url', 'base64', '多图', 'ExcelImage'],
  },
  {
    title: '原生图表导出',
    titleEn: 'Native Chart Export',
    category: 'visual',
    badge: '@ExcelChart / ChartConfig',
    icon: '📉',
    desc: '自动在 Sheet 中生成折线图、柱状图、饼图等原生 Excel 图表，支持单表多图表',
    descEn: 'Generate native Excel line, bar, pie, and area charts directly in sheets, supporting multiple charts per sheet',
    link: '/advanced/chart-export',
    keywords: ['图表', 'chart', '折线图', '柱状图', '饼图'],
  },
  {
    title: '背景文字水印',
    titleEn: 'Background Text Watermark',
    category: 'visual',
    badge: '@ExcelWatermark / WatermarkConfig',
    icon: '💧',
    desc: '为工作表生成平铺防泄密水印，支持旋转角度、透明度、间距与动态变量',
    descEn: 'Render tiled anti-leak text watermarks with configurable rotation, opacity, and spacing',
    link: '/advanced/watermark',
    keywords: ['水印', 'watermark', '防泄密', '背景'],
  },
  {
    title: '冻结窗格与 Sheet 级样式',
    titleEn: 'Freeze Panes & Sheet-Level Styles',
    category: 'visual',
    badge: '@ExcelSheetStyle',
    icon: '❄️',
    desc: '一键配置首行/首列冻结、自动筛选器、默认列宽、缩放比例与网格线开关',
    descEn: 'Configure frozen rows/columns, auto-filter, default column width, zoom level, and gridlines',
    link: '/advanced/freeze-panes',
    keywords: ['冻结', 'freeze', '筛选', '缩放', 'ExcelSheetStyle'],
  },
  {
    title: '单元格批注',
    titleEn: 'Cell Comments',
    category: 'visual',
    badge: '@ExcelComment',
    icon: '💬',
    desc: '为表头或数据单元格添加悬停批注提示（如填写规范说明），支持自定义尺寸与作者',
    descEn: 'Attach hover comments to header or data cells with custom dimensions and author metadata',
    link: '/advanced/comment',
    keywords: ['批注', '注释', 'comment', '提示'],
  },
  {
    title: '数据验证与国际化动态下拉',
    titleEn: 'Data Validation & i18n Dynamic Dropdowns',
    category: 'visual',
    badge: '@ExcelValidation',
    icon: '✅',
    desc: '支持下拉列表、数值/日期/长度/公式校验，内置 {key} 国际化、ValidationOptionsProvider 与超 255 字符隐藏 Sheet 降级',
    descEn: 'Dropdown lists, numeric/date/length/formula constraints with {key} i18n, ValidationOptionsProvider & hidden-sheet fallback',
    link: '/advanced/data-validation',
    keywords: ['下拉', '下拉框', '数据验证', 'validation', '模板校验', 'dropdown', 'i18n'],
  },
  // 安全与转换
  {
    title: 'Excel 工作簿加密保护',
    titleEn: 'Workbook Password Encryption',
    category: 'security',
    badge: 'password / ExcelEncryptionUtil',
    icon: '🔐',
    desc: '导出时自动加密保护工作簿，导入时配合 password() 安全解密读取',
    descEn: 'Protect exported workbooks with passwords and decrypt seamlessly on import',
    link: '/advanced/encryption',
    keywords: ['加密', '密码', 'password', 'encryption', '安全'],
  },
  {
    title: '9 种敏感数据脱敏',
    titleEn: '9 Sensitive Data Masking Strategies',
    category: 'security',
    badge: '@Desensitize',
    icon: '🕶️',
    desc: '内置手机号、身份证、银行卡、邮箱、姓名、地址等 9 种脱敏策略与自定义正则掩码',
    descEn: 'Built-in masking for phone, ID card, bank card, email, name, address, and custom regex rules',
    link: '/advanced/data-masking',
    keywords: ['脱敏', '隐私', '手机号', '身份证', 'Desensitize', 'masking'],
  },
  {
    title: '枚举与 Map 统一双向映射',
    titleEn: 'Unified Enum & Map Bidirectional Mapping',
    category: 'security',
    badge: '@ExcelEnum / @ExcelMap',
    icon: '🔄',
    desc: '免写 converter 自动完成枚举、静态键值、运行时动态 Map 及 Provider 双向转换与跨类型还原',
    descEn: 'Converter-free bidirectional mapping for enums, static maps, runtime context maps, and Providers',
    link: '/advanced/enum-map-mapping',
    keywords: ['枚举', 'enum', 'map', 'ExcelEnum', 'ExcelMap', 'ExcelEnumValue', '映射', '转换'],
  },
  {
    title: '字典值 / 标签双向转换',
    titleEn: 'Dictionary Value / Label Conversion',
    category: 'security',
    badge: '@ExcelDict',
    icon: '📖',
    desc: '免写 converter 自动将字典码转为展示标签、导入反向还原，支持多值分隔符与对接 DB/Redis',
    descEn: 'Automatic dict code-to-label conversion on export and reverse lookup on import via DictService',
    link: '/advanced/dict-conversion',
    keywords: ['字典', '转换', 'dict', 'ExcelDict', 'dictionary'],
  },
  {
    title: '多语言表头国际化',
    titleEn: 'Multi-Language Header Internationalization',
    category: 'security',
    badge: 'i18nHeader',
    icon: '🌍',
    desc: '无缝集成 Spring MessageSource 与自定义 i18nResolver，按当前 Locale 动态翻译表头与校验提示',
    descEn: 'Integrate Spring MessageSource or custom i18nResolver to translate headers and validations by Locale',
    link: '/advanced/i18n',
    keywords: ['国际化', 'i18n', '多语言', '英文', 'MessageSource'],
  },
  {
    title: '自动行号（导出 + 导入）',
    titleEn: 'Auto Row Number (Export + Import)',
    category: 'security',
    badge: '@ExcelLine',
    icon: '🔢',
    desc: '导出时自动填充连续行号，导入时自动回填 Excel 真实物理行号便于错误定位',
    descEn: 'Auto-populate sequential row numbers on export and physical Excel row numbers on import',
    link: '/advanced/row-number',
    keywords: ['行号', 'ExcelLine', '序号', '物理行号', 'row'],
  },
  // 企业级实战
  {
    title: '导入预览与确认入库',
    titleEn: 'Import Preview & Confirmed Persistence',
    category: 'practice',
    badge: 'Preview + Confirm',
    icon: '👁️',
    desc: '上传 Excel 先分页预览数据与高亮错误行，用户确认后再按严格或容错模式批量入库',
    descEn: 'Preview uploaded rows with highlighted errors before confirming batch persistence in strict or tolerant mode',
    link: '/practice/preview-import',
    keywords: ['预览', 'preview', '确认导入', '分页预览', '容错'],
  },
  {
    title: '异步导入与 SSE 实时进度',
    titleEn: 'Async Import & Real-Time SSE Progress',
    category: 'practice',
    badge: '@Async + SseEmitter',
    icon: '⚡',
    desc: '大文件后台异步导入任务队列管理，结合 SSE 实时向前端推送读写进度百分比',
    descEn: 'Run large-file imports asynchronously and stream real-time progress percentages to the browser via SSE',
    link: '/practice/async-sse-progress',
    keywords: ['异步', 'async', 'sse', '进度条', '大文件导入', '任务队列'],
  },
  {
    title: '编程式内存闭环测试实践',
    titleEn: 'In-Memory Roundtrip Testing Practice',
    category: 'practice',
    badge: 'ByteArrayOutputStream',
    icon: '🧪',
    desc: '零磁盘 IO 验证加密多 Sheet 往返、分批流式与多行嵌入图片防串图的集成测试范式',
    descEn: 'Zero-disk-IO integration testing for encrypted multi-sheet roundtrips, batch streaming, and embedded images',
    link: '/practice/roundtrip-testing',
    keywords: ['测试', 'roundtrip', '内存流', '闭环', '单元测试', 'ci'],
  },
]

const activeCategory = ref('all')
const query = ref('')

const filteredFeatures = computed(() => {
  const q = query.value.trim().toLowerCase()
  return features.filter((item) => {
    const matchCategory = activeCategory.value === 'all' || item.category === activeCategory.value
    if (!matchCategory) return false
    if (!q) return true
    return (
      item.title.toLowerCase().includes(q) ||
      item.titleEn.toLowerCase().includes(q) ||
      item.badge.toLowerCase().includes(q) ||
      item.desc.toLowerCase().includes(q) ||
      item.descEn.toLowerCase().includes(q) ||
      item.keywords.some((k) => k.toLowerCase().includes(q))
    )
  })
})

function countByCategory(id: string) {
  if (id === 'all') return features.length
  return features.filter((f) => f.category === id).length
}

function localizedLink(link: string) {
  return withBase(isEn.value ? `/en${link}` : link)
}
</script>

<template>
  <div class="fep-finder">
    <div class="fep-finder-toolbar">
      <div class="fep-finder-tabs" role="tablist">
        <button
          v-for="cat in categories"
          :key="cat.id"
          type="button"
          class="fep-finder-tab"
          :class="{ active: activeCategory === cat.id }"
          @click="activeCategory = cat.id"
        >
          {{ cat.label }}
          <span class="fep-tab-count">{{ countByCategory(cat.id) }}</span>
        </button>
      </div>
      <div class="fep-finder-search">
        <span class="fep-search-icon">🔍</span>
        <input
          v-model="query"
          type="text"
          class="fep-search-input"
          :placeholder="isEn ? 'Search features, e.g. merge, masking, multi-sheet, image, batch, @ExcelDict...' : '快速定位功能，如：合并、脱敏、多Sheet、图片、大文件、@ExcelDict...'"
        />
        <button v-if="query" type="button" class="fep-search-clear" @click="query = ''">✕</button>
      </div>
    </div>

    <div v-if="filteredFeatures.length" class="fep-finder-grid">
      <a
        v-for="item in filteredFeatures"
        :key="item.link"
        :href="localizedLink(item.link)"
        class="fep-feature-card"
      >
        <div class="fep-feature-head">
          <span class="fep-feature-icon">{{ item.icon }}</span>
          <span class="fep-feature-badge">{{ item.badge }}</span>
        </div>
        <div class="fep-feature-title">{{ isEn ? item.titleEn : item.title }}</div>
        <p class="fep-feature-desc">{{ isEn ? item.descEn : item.desc }}</p>
      </a>
    </div>

    <div v-else class="fep-finder-empty">
      <template v-if="isEn">
        No features matched "<strong>{{ query }}</strong>". Try another keyword such as <code>merge</code>, <code>image</code>, <code>validation</code>, or <code>encryption</code>.
      </template>
      <template v-else>
        没有找到匹配「<strong>{{ query }}</strong>」的功能，试试换个关键词（如 <code>合并</code>、<code>图片</code>、<code>校验</code>、<code>加密</code>）。
      </template>
    </div>
  </div>
</template>

<style scoped>
.fep-finder {
  margin: 16px 0 8px;
}

.fep-finder-toolbar {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-bottom: 22px;
}

.fep-finder-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.fep-finder-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 14px;
  border-radius: 999px;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--vp-c-text-2);
  background: var(--fep-card-bg);
  border: 1px solid var(--fep-card-border);
  cursor: pointer;
  transition: all 0.18s ease;
}

.fep-finder-tab:hover {
  border-color: var(--vp-c-brand-1);
  color: var(--vp-c-brand-1);
}

.fep-finder-tab.active {
  background: var(--vp-c-brand-1);
  border-color: var(--vp-c-brand-1);
  color: #ffffff;
  box-shadow: 0 4px 12px rgba(5, 150, 105, 0.24);
}

.fep-tab-count {
  font-size: 11.5px;
  padding: 0 6px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.06);
}

.fep-finder-tab.active .fep-tab-count {
  background: rgba(255, 255, 255, 0.22);
  color: #ffffff;
}

.fep-finder-search {
  position: relative;
  display: flex;
  align-items: center;
}

.fep-search-icon {
  position: absolute;
  left: 14px;
  font-size: 14px;
  pointer-events: none;
  opacity: 0.7;
}

.fep-search-input {
  width: 100%;
  padding: 11px 38px 11px 40px;
  border-radius: 10px;
  border: 1px solid var(--fep-card-border);
  background: var(--fep-card-bg);
  color: var(--vp-c-text-1);
  font-size: 14px;
  outline: none;
  transition: border-color 0.18s ease, box-shadow 0.18s ease;
}

.fep-search-input:focus {
  border-color: var(--vp-c-brand-1);
  box-shadow: 0 0 0 3px var(--vp-c-brand-soft);
}

.fep-search-clear {
  position: absolute;
  right: 12px;
  border: none;
  background: transparent;
  color: var(--vp-c-text-3);
  cursor: pointer;
  font-size: 14px;
  padding: 4px;
}

.fep-finder-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(275px, 1fr));
  gap: 14px;
}

@media (max-width: 640px) {
  .fep-finder-grid {
    grid-template-columns: 1fr;
  }
}

.fep-feature-card {
  display: flex;
  flex-direction: column;
  padding: 16px 18px;
  border-radius: 12px;
  background: var(--fep-card-bg);
  border: 1px solid var(--fep-card-border);
  box-shadow: var(--fep-card-shadow);
  text-decoration: none !important;
  transition: transform 0.18s ease, border-color 0.18s ease, box-shadow 0.18s ease;
}

.fep-feature-card:hover {
  transform: translateY(-2px);
  border-color: var(--vp-c-brand-1);
  box-shadow: var(--fep-card-shadow-hover);
}

.fep-feature-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
}

.fep-feature-icon {
  font-size: 20px;
  line-height: 1;
}

.fep-feature-badge {
  font-family: var(--vp-font-family-mono);
  font-size: 11.5px;
  padding: 2px 8px;
  border-radius: 6px;
  color: var(--vp-code-color);
  background: var(--vp-code-bg);
  border: 1px solid rgba(16, 185, 129, 0.18);
  max-width: 78%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.fep-feature-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--vp-c-text-1);
  margin-bottom: 6px;
}

.fep-feature-card:hover .fep-feature-title {
  color: var(--vp-c-brand-1);
}

.fep-feature-desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.55;
  color: var(--vp-c-text-2);
}

.fep-finder-empty {
  text-align: center;
  padding: 32px 16px;
  border-radius: 12px;
  background: var(--fep-card-bg);
  border: 1px dashed var(--fep-card-border);
  color: var(--vp-c-text-2);
  font-size: 14px;
}
</style>
