<script setup lang="ts">
import { ref, computed } from 'vue'
import { useData, withBase } from 'vitepress'
import FeatureFinder from './FeatureFinder.vue'

const { lang } = useData()
const isEn = computed(() => (lang.value || '').toLowerCase().startsWith('en'))

const pillarsZh = [
  {
    icon: '🚀',
    title: '声明式与编程式双修',
    desc: 'Controller 层用 @ExportExcel / @ImportExcel 零样板代码；Service、定时任务与非 Spring 环境用 FastExcelPlus 链式 API 自由读写。',
  },
  {
    icon: '🧬',
    title: '复杂结构原生建模',
    desc: '轻松应对嵌套对象展开、一对多主子表拆分与回聚、Map 动态表头与多 Sheet 内部超链接跳转。',
  },
  {
    icon: '🛡️',
    title: '单字段 + 跨字段双校验',
    desc: '结合 JSR-380 单字段校验与 10 种跨字段组合规则，行级精准收集错误且不中断合法数据解析。',
  },
  {
    icon: '🎨',
    title: '丰富的表格与视觉增强',
    desc: '支持同值级联聚合合并、条件样式、原生条件格式、图表、防泄密水印、批注、下拉验证与冻结窗格。',
  },
  {
    icon: '🔐',
    title: '企业级安全与双向映射',
    desc: '内置 @ExcelEnum / @ExcelMap / @ExcelDict 免 converter 统一双向转换、9 种敏感数据脱敏、表头与下拉多语言国际化及工作簿加解密。',
  },
  {
    icon: '⚡',
    title: '大文件友好与高兼容',
    desc: '提供导入导出实时进度回调、大文件分批流式消费（防 OOM），核心引擎零 Servlet 依赖，兼容 Spring Boot 2.x / 3.x / 4.x。',
  },
]

const pillarsEn = [
  {
    icon: '🚀',
    title: 'Declarative & Programmatic Dual Mode',
    desc: 'Zero-boilerplate @ExportExcel / @ImportExcel in Controllers; fluent FastExcelPlus API in Services, scheduled jobs, and non-Spring environments.',
  },
  {
    icon: '🧬',
    title: 'Native Complex Data Modeling',
    desc: 'Effortlessly handles nested object flattening, one-to-many list expansion & aggregation, Map dynamic headers, and cross-sheet hyperlinks.',
  },
  {
    icon: '🛡️',
    title: 'Single-Field & Cross-Field Validation',
    desc: 'Combines JSR-380 / Jakarta Bean Validation with 10 cross-field rules, collecting row-level errors without interrupting valid rows.',
  },
  {
    icon: '🎨',
    title: 'Rich Styling & Visual Enhancements',
    desc: 'Supports cascading cell merge, conditional styles, native conditional formatting, charts, watermarks, comments, dropdown validations, and freeze panes.',
  },
  {
    icon: '🔐',
    title: 'Enterprise Security & Bidirectional Mapping',
    desc: 'Built-in @ExcelEnum / @ExcelMap / @ExcelDict without custom converters, 9 data-masking strategies, i18n headers & dropdowns, and workbook encryption.',
  },
  {
    icon: '⚡',
    title: 'Large-File Friendly & Broad Compatibility',
    desc: 'Real-time progress callbacks and batched streaming import (OOM-safe), zero Servlet dependency in core engine, compatible with Spring Boot 2.x / 3.x / 4.x.',
  },
]

const pillars = computed(() => (isEn.value ? pillarsEn : pillarsZh))

const checklistZh = [
  '注解声明式与编程式统一内核，特性 100% 对齐',
  '单 Sheet / 多 Sheet / 模板填充 / 多 Sheet 一次导入',
  '大文件分批流式导入 doReadBatch()，避免全量 OOM',
  '同值级联合并单元格 @ExcelMerge',
  '嵌套对象提取/展开与一对多 @FlattenList 展开/聚合',
  'Map 动态表头 @DynamicHeaders 与关联超链接 @RelatedSheet',
  'URL / 本地 / Base64 / byte[] 图片全链路导出与 Drawing 混合导入',
  'JSR-380 单字段校验 + 10 种跨字段组合校验规则',
  '条件样式 @ConditionalStyle + 原生条件格式 @ConditionalFormat',
  '原生图表、防泄密水印、单元格批注、国际化动态数据验证下拉框',
  '统一双向映射 @ExcelEnum / @ExcelMap / @ExcelDict（免写 converter）',
  '9 种敏感数据脱敏 @Desensitize、多语言国际化与工作簿密码加解密',
]

const checklistEn = [
  'Unified engine for declarative annotations & programmatic Fluent API (100% feature parity)',
  'Single-sheet, multi-sheet, template fill, and multi-sheet import in one pass',
  'Batched streaming import via doReadBatch() to prevent OOM on large files',
  'Cascading cell merge for identical values via @ExcelMerge',
  'Nested object extraction/flattening and one-to-many @FlattenList expansion/aggregation',
  'Map dynamic headers via @DynamicHeaders and cross-sheet hyperlinks via @RelatedSheet',
  'Full-pipeline image export (URL / file / Base64 / byte[]) & hybrid Drawing import',
  'JSR-380 / Jakarta single-field validation + 10 cross-field validation rules',
  'Expression conditional style @ConditionalStyle + native @ConditionalFormat',
  'Native charts, watermarks, cell comments, and i18n dynamic data validation dropdowns',
  'Unified bidirectional mapping via @ExcelEnum / @ExcelMap / @ExcelDict (no custom converter)',
  '9 sensitive data-masking strategies via @Desensitize, i18n support & workbook encryption',
]

const checklist = computed(() => (isEn.value ? checklistEn : checklistZh))

interface CodeTab {
  id: string
  label: string
  file: string
  code: string
}

const codeTabsZh: CodeTab[] = [
  {
    id: 'anno-export',
    label: '注解声明式导出',
    file: 'UserExportController.java',
    code: `@GetMapping("/export")
@ExportExcel(
    name = "用户报表_#{T(java.time.LocalDate).now()}",
    sheets = @Sheet(sheetName = "用户列表", autoMerge = true),
    watermark = @ExcelWatermark(text = "内部资料", opacity = 0.25)
)
public List<UserExportDTO> exportUsers() {
    // 只需返回普通 List，自动完成脱敏、字典转换、合并单元格与下载响应
    return userService.listExportUsers();
}`,
  },
  {
    id: 'prog-export',
    label: '编程式流式导出',
    file: 'ReportJobService.java',
    code: `// Service / 定时任务 / OSS 上传 / 邮件附件，零 Servlet 依赖
InputStream excelStream = FastExcelPlus.export()
    .password("secret2026")
    .sheet("用户列表", UserDTO.class, users).sheetAutoMerge(true)
    .sheet("订单明细", OrderDTO.class, orders, s -> s.getExcludes().add("internalNote"))
    .watermark(new WatermarkConfig().setText("机密报表"))
    .progressListener(myListener, 200)
    .asInputStream();

ossClient.putObject("reports", "monthly.xlsx", excelStream);`,
  },
  {
    id: 'prog-import',
    label: '编程式分批 / 多 Sheet 导入',
    file: 'OrderImportService.java',
    code: `// 1. 大文件分批流式消费（每 500 行落库，内存恒定）
long total = FastExcelPlus.read(inputStream, OrderDTO.class)
    .password("secret2026")
    .doReadBatch(500, batch -> orderMapper.insertBatch(batch));

// 2. 多 Sheet 一次解析并获取校验错误明细
FastExcelPlus.readSheets(file)
    .sheet(0, UserDTO.class, res -> handleUsers(res.getData(), res.getErrors()))
    .sheet("订单明细", OrderDTO.class, res -> handleOrders(res.getData()))
    .doRead();`,
  },
  {
    id: 'anno-import',
    label: '注解校验导入',
    file: 'UserImportController.java',
    code: `@PostMapping("/import")
@ImportProgress(listener = MyImportProgressListener.class, interval = 100)
public ApiResult<?> importUsers(
        @ImportExcel(readListener = CrossFieldValidationListener.class)
        List<UserImportDTO> users,
        BindingResult bindingResult) {
    // 自动完成 JSR-380 单字段 + 10 种跨字段组合校验，精准定位错误行号
    return userService.saveValidRows(users, bindingResult);
}`,
  },
]

const codeTabsEn: CodeTab[] = [
  {
    id: 'anno-export',
    label: 'Declarative Export',
    file: 'UserExportController.java',
    code: `@GetMapping("/export")
@ExportExcel(
    name = "UserReport_#{T(java.time.LocalDate).now()}",
    sheets = @Sheet(sheetName = "Users", autoMerge = true),
    watermark = @ExcelWatermark(text = "CONFIDENTIAL", opacity = 0.25)
)
public List<UserExportDTO> exportUsers() {
    // Just return a List: masking, dict mapping, cell merge & download handled automatically
    return userService.listExportUsers();
}`,
  },
  {
    id: 'prog-export',
    label: 'Programmatic Streaming Export',
    file: 'ReportJobService.java',
    code: `// Works in Services, scheduled jobs, OSS uploads, or email attachments — zero Servlet dependency
InputStream excelStream = FastExcelPlus.export()
    .password("secret2026")
    .sheet("Users", UserDTO.class, users).sheetAutoMerge(true)
    .sheet("Orders", OrderDTO.class, orders, s -> s.getExcludes().add("internalNote"))
    .watermark(new WatermarkConfig().setText("CONFIDENTIAL"))
    .progressListener(myListener, 200)
    .asInputStream();

ossClient.putObject("reports", "monthly.xlsx", excelStream);`,
  },
  {
    id: 'prog-import',
    label: 'Batched / Multi-Sheet Import',
    file: 'OrderImportService.java',
    code: `// 1. Batched streaming consumption for large files (constant memory footprint)
long total = FastExcelPlus.read(inputStream, OrderDTO.class)
    .password("secret2026")
    .doReadBatch(500, batch -> orderMapper.insertBatch(batch));

// 2. Parse multiple sheets in a single pass with row-level validation errors
FastExcelPlus.readSheets(file)
    .sheet(0, UserDTO.class, res -> handleUsers(res.getData(), res.getErrors()))
    .sheet("Orders", OrderDTO.class, res -> handleOrders(res.getData()))
    .doRead();`,
  },
  {
    id: 'anno-import',
    label: 'Declarative Validated Import',
    file: 'UserImportController.java',
    code: `@PostMapping("/import")
@ImportProgress(listener = MyImportProgressListener.class, interval = 100)
public ApiResult<?> importUsers(
        @ImportExcel(readListener = CrossFieldValidationListener.class)
        List<UserImportDTO> users,
        BindingResult bindingResult) {
    // Runs JSR-380 single-field + 10 cross-field rules with exact row-number error reporting
    return userService.saveValidRows(users, bindingResult);
}`,
  },
]

const codeTabs = computed(() => (isEn.value ? codeTabsEn : codeTabsZh))
const activeCodeTab = ref('anno-export')
const copiedCode = ref(false)

function currentCodeTab(): CodeTab {
  return codeTabs.value.find((t) => t.id === activeCodeTab.value) || codeTabs.value[0]
}

async function copyText(text: string, target: 'code' | 'dep') {
  try {
    await navigator.clipboard.writeText(text)
    if (target === 'code') {
      copiedCode.value = true
      setTimeout(() => (copiedCode.value = false), 1800)
    } else {
      copiedDep.value = true
      setTimeout(() => (copiedDep.value = false), 1800)
    }
  } catch {
    // ignore clipboard errors in restricted contexts
  }
}

interface DepTab {
  id: string
  label: string
  lang: string
  code: string
}

const depTabsZh: DepTab[] = [
  {
    id: 'maven',
    label: 'Maven (Spring Boot 2.x / 3.x / 4.x)',
    lang: 'xml',
    code: `<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.7.0</version>
</dependency>`,
  },
  {
    id: 'gradle',
    label: 'Gradle',
    lang: 'groovy',
    code: `implementation 'io.gitee.haitao1997:fast-excel-plus:2.7.0'`,
  },
  {
    id: 'standalone',
    label: '非 Spring 原生 Java',
    lang: 'java',
    code: `// 无需启动 Spring 容器，直接使用 FastExcelPlus 或自行构造引擎
FastExcelPlus.export(dataList)
    .sheetName("报表")
    .writeToFile("/tmp/report.xlsx");

ImportResult<UserDTO> result = FastExcelPlus.read("/tmp/report.xlsx", UserDTO.class)
    .doReadWithResult();`,
  },
]

const depTabsEn: DepTab[] = [
  {
    id: 'maven',
    label: 'Maven (Spring Boot 2.x / 3.x / 4.x)',
    lang: 'xml',
    code: `<dependency>
    <groupId>io.gitee.haitao1997</groupId>
    <artifactId>fast-excel-plus</artifactId>
    <version>2.7.0</version>
</dependency>`,
  },
  {
    id: 'gradle',
    label: 'Gradle',
    lang: 'groovy',
    code: `implementation 'io.gitee.haitao1997:fast-excel-plus:2.7.0'`,
  },
  {
    id: 'standalone',
    label: 'Standalone Java (No Spring)',
    lang: 'java',
    code: `// No Spring container required — call FastExcelPlus directly
FastExcelPlus.export(dataList)
    .sheetName("Report")
    .writeToFile("/tmp/report.xlsx");

ImportResult<UserDTO> result = FastExcelPlus.read("/tmp/report.xlsx", UserDTO.class)
    .doReadWithResult();`,
  },
]

const depTabs = computed(() => (isEn.value ? depTabsEn : depTabsZh))
const activeDepTab = ref('maven')
const copiedDep = ref(false)

function currentDepTab(): DepTab {
  return depTabs.value.find((t) => t.id === activeDepTab.value) || depTabs.value[0]
}
</script>

<template>
  <div class="fep-home">
    <!-- 1. 核心优势 3x2 宫格 -->
    <section class="fep-section">
      <div class="fep-pillar-grid">
        <div v-for="p in pillars" :key="p.title" class="fep-pillar-card">
          <div class="fep-pillar-icon">{{ p.icon }}</div>
          <h3 class="fep-pillar-title">{{ p.title }}</h3>
          <p class="fep-pillar-desc">{{ p.desc }}</p>
        </div>
      </div>
    </section>

    <!-- 2. 特性清单 + 架构图 -->
    <section class="fep-section">
      <div class="fep-section-header">
        <h2>{{ isEn ? 'Features & Unified Dual-Engine Architecture' : '特性与双引擎架构' }}</h2>
        <p>{{ isEn ? 'Declarative annotations and programmatic API share the exact same core engine with zero drift' : '注解声明式与编程式底层完全同源，避免功能割裂与重复维护' }}</p>
      </div>

      <div class="fep-arch-split">
        <ul class="fep-checklist">
          <li v-for="item in checklist" :key="item">
            <span class="fep-check-mark">✔</span>
            <span>{{ item }}</span>
          </li>
        </ul>

        <div class="fep-arch-card">
          <div class="fep-arch-caption">{{ isEn ? 'fast-excel-plus Dual-Mode Unified Architecture' : 'fast-excel-plus 双模式统一架构' }}</div>

          <div class="fep-arch-row fep-arch-two">
            <div class="fep-node fep-node-entry">
              <div class="fep-node-title">{{ isEn ? 'Declarative (Web Layer)' : '注解声明式（Web 层）' }}</div>
              <div class="fep-node-sub">@ExportExcel / @ImportExcel</div>
            </div>
            <div class="fep-node fep-node-entry">
              <div class="fep-node-title">{{ isEn ? 'Programmatic API (Anywhere)' : '编程式 API（任意场景）' }}</div>
              <div class="fep-node-sub">FastExcelPlus / FastExcelWeb</div>
            </div>
          </div>

          <div class="fep-arch-arrow">{{ isEn ? '▼ Unified Config Model: ExportConfig / ImportConfig ▼' : '▼ 统一配置模型 ExportConfig / ImportConfig ▼' }}</div>

          <div class="fep-node fep-node-core">
            <div class="fep-node-title">{{ isEn ? 'Unified Core Engine (Zero Servlet Dependency)' : '统一核心引擎（零 Servlet 依赖）' }}</div>
            <div class="fep-node-tags">
              <span>ExcelExportEngine</span>
              <span>ExcelImportEngine</span>
            </div>
          </div>

          <div class="fep-arch-arrow">{{ isEn ? '▼ Auto-Detected Annotations & Handler Chain ▼' : '▼ 自动识别注解与增强插件链 ▼' }}</div>

          <div class="fep-node fep-node-plugins">
            <div class="fep-node-title">{{ isEn ? 'Enterprise Handlers & Converters' : '企业级增强处理器与转换器' }}</div>
            <div class="fep-plugin-grid">
              <span>{{ isEn ? 'Merge / Style' : '合并 / 样式' }}</span>
              <span>{{ isEn ? 'Chart / Watermark' : '图表 / 水印' }}</span>
              <span>{{ isEn ? 'Comment / Validation' : '批注 / 验证' }}</span>
              <span>{{ isEn ? 'Enum / Map' : '枚举 / Map 映射' }}</span>
              <span>{{ isEn ? 'Image / i18n' : '图片 / 国际化' }}</span>
              <span>{{ isEn ? 'Field / Cross Rules' : '单/跨字段校验' }}</span>
              <span>{{ isEn ? 'Nested / Flatten' : '嵌套 / 展开' }}</span>
              <span>{{ isEn ? 'Batch / Progress' : '分批 / 进度' }}</span>
            </div>
          </div>

          <div class="fep-arch-arrow">▼</div>

          <div class="fep-node fep-node-bottom">
            <div class="fep-node-title">FastExcel 1.3.0 &amp; Apache POI</div>
            <div class="fep-node-sub">{{ isEn ? 'XLSX / XLS · In-Memory / Streaming · Encryption' : '支持 XLSX / XLS · 内存模式 / 流式模式 · 加密保护' }}</div>
          </div>
        </div>
      </div>
    </section>

    <!-- 3. 双范式代码体验 -->
    <section class="fep-section">
      <div class="fep-section-header">
        <h2>{{ isEn ? 'One Annotation, or One Fluent Call' : '一行注解，或一条链式语句' }}</h2>
        <p>{{ isEn ? 'Pick declarative or programmatic style freely per use case' : '按业务场景自由选择声明式或编程式，无缝切换' }}</p>
      </div>

      <div class="fep-code-showcase">
        <div class="fep-code-tabs">
          <button
            v-for="tab in codeTabs"
            :key="tab.id"
            type="button"
            class="fep-code-tab"
            :class="{ active: activeCodeTab === tab.id }"
            @click="activeCodeTab = tab.id"
          >
            {{ tab.label }}
          </button>
        </div>

        <div class="fep-code-window">
          <div class="fep-window-bar">
            <div class="fep-window-dots">
              <span class="dot red"></span>
              <span class="dot yellow"></span>
              <span class="dot green"></span>
            </div>
            <span class="fep-window-file">{{ currentCodeTab().file }}</span>
            <button
              type="button"
              class="fep-copy-btn"
              @click="copyText(currentCodeTab().code, 'code')"
            >
              {{ copiedCode ? (isEn ? '✓ Copied' : '✓ 已复制') : (isEn ? 'Copy Code' : '复制代码') }}
            </button>
          </div>
          <pre class="fep-code-pre"><code>{{ currentCodeTab().code }}</code></pre>
        </div>
      </div>
    </section>

    <!-- 4. 交互式功能快速直达 -->
    <section class="fep-section">
      <div class="fep-section-header fep-section-header-row">
        <div>
          <h2>{{ isEn ? 'Feature Map' : '功能导航地图' }}</h2>
          <p>{{ isEn ? 'Filter by category or keyword to jump straight to annotation and programmatic docs' : '按分类筛选或输入关键词，一秒直达对应的注解与编程式文档' }}</p>
        </div>
        <a :href="withBase(isEn ? '/en/guide/feature-map' : '/guide/feature-map')" class="fep-more-link">
          {{ isEn ? 'Open Full Feature Reference →' : '打开完整功能速查表 →' }}
        </a>
      </div>

      <FeatureFinder />
    </section>

    <!-- 5. 最新版本依赖与环境要求 -->
    <section class="fep-section">
      <div class="fep-section-header">
        <h2>{{ isEn ? 'Latest Release · v2.7.0' : '最新版本 · v2.7.0' }}</h2>
        <p>{{ isEn ? 'Choose your build tool and integrate in under a minute' : '选择你的构建方式，一分钟集成到项目中' }}</p>
      </div>

      <div class="fep-dep-card">
        <div class="fep-dep-tabs">
          <button
            v-for="tab in depTabs"
            :key="tab.id"
            type="button"
            class="fep-dep-tab"
            :class="{ active: activeDepTab === tab.id }"
            @click="activeDepTab = tab.id"
          >
            {{ tab.label }}
          </button>
        </div>

        <div class="fep-code-window fep-dep-window">
          <div class="fep-window-bar">
            <span class="fep-window-file">{{ currentDepTab().lang.toUpperCase() }}</span>
            <button
              type="button"
              class="fep-copy-btn"
              @click="copyText(currentDepTab().code, 'dep')"
            >
              {{ copiedDep ? (isEn ? '✓ Copied' : '✓ 已复制') : (isEn ? 'Copy' : '复制') }}
            </button>
          </div>
          <pre class="fep-code-pre"><code>{{ currentDepTab().code }}</code></pre>
        </div>

        <div class="fep-env-box">
          <div class="fep-env-title">{{ isEn ? 'Requirements & Compatibility' : '所需环境与兼容性' }}</div>
          <ul v-if="isEn">
            <li>Java: supports <code>JDK 11+</code> (<code>JDK 17+</code> for Spring Boot 4.x; JDK 17 / 21 recommended)</li>
            <li>Spring Boot: single-JAR compatibility for <code>Spring Boot 2.7+</code>, <code>3.x</code>, and <code>4.x</code> (including Jakarta EE 11 / Servlet 6.1) plus standalone Java apps</li>
            <li>Core Engine: built on <code>FastExcel 1.3.0</code> with automatic Apache POI dependency management</li>
          </ul>
          <ul v-else>
            <li>Java 版本：支持 <code>JDK 11+</code>（Spring Boot 4.x 需 <code>JDK 17+</code>，推荐 JDK 17 / 21）</li>
            <li>Spring Boot：自动装配与 MVC 桥接单包兼容 <code>Spring Boot 2.7+</code>、<code>3.x</code> 与 <code>4.x</code>（含 Jakarta EE 11 / Servlet 6.1）及非 Spring 应用</li>
            <li>底层引擎：基于 <code>FastExcel 1.3.0</code>，自动处理 POI 依赖与兼容转换</li>
          </ul>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.fep-home {
  max-width: 1152px;
  margin: 0 auto;
  padding: 24px 24px 64px;
}

.fep-section {
  margin-top: 52px;
}

.fep-section:first-child {
  margin-top: 24px;
}

.fep-section-header {
  margin-bottom: 24px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--fep-card-border);
}

.fep-section-header-row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.fep-section-header h2 {
  margin: 0 0 6px;
  font-size: 24px;
  font-weight: 700;
  color: var(--vp-c-text-1);
  border: none;
  padding: 0;
}

.fep-section-header p {
  margin: 0;
  font-size: 14.5px;
  color: var(--vp-c-text-2);
}

.fep-more-link {
  font-size: 14px;
  font-weight: 600;
  color: var(--vp-c-brand-1);
  text-decoration: none;
}

.fep-more-link:hover {
  text-decoration: underline;
}

/* 3x2 Pillars */
.fep-pillar-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}

@media (max-width: 900px) {
  .fep-pillar-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 600px) {
  .fep-pillar-grid {
    grid-template-columns: 1fr;
  }
}

.fep-pillar-card {
  padding: 24px 22px;
  border-radius: 14px;
  background: var(--fep-card-bg);
  border: 1px solid var(--fep-card-border);
  box-shadow: var(--fep-card-shadow);
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.fep-pillar-card:hover {
  transform: translateY(-2px);
  border-color: rgba(16, 185, 129, 0.45);
  box-shadow: var(--fep-card-shadow-hover);
}

.fep-pillar-icon {
  font-size: 28px;
  margin-bottom: 12px;
}

.fep-pillar-title {
  margin: 0 0 8px;
  font-size: 17px;
  font-weight: 700;
  color: var(--vp-c-text-1);
}

.fep-pillar-desc {
  margin: 0;
  font-size: 13.8px;
  line-height: 1.65;
  color: var(--vp-c-text-2);
}

/* Architecture Split */
.fep-arch-split {
  display: grid;
  grid-template-columns: 1fr 1.08fr;
  gap: 28px;
  align-items: center;
}

@media (max-width: 900px) {
  .fep-arch-split {
    grid-template-columns: 1fr;
  }
}

.fep-checklist {
  list-style: none;
  margin: 0;
  padding: 22px 24px;
  border-radius: 14px;
  background: var(--fep-card-bg);
  border: 1px solid var(--fep-card-border);
  box-shadow: var(--fep-card-shadow);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.fep-checklist li {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  font-size: 14px;
  line-height: 1.55;
  color: var(--vp-c-text-1);
}

.fep-check-mark {
  color: #10b981;
  font-weight: 700;
  flex-shrink: 0;
}

.fep-arch-card {
  padding: 24px 22px;
  border-radius: 16px;
  background: linear-gradient(160deg, #121c1a 0%, #162226 100%);
  border: 1px solid rgba(52, 211, 153, 0.22);
  box-shadow: 0 14px 36px rgba(6, 30, 22, 0.22);
  color: #e6f4ef;
}

.fep-arch-caption {
  text-align: center;
  font-size: 12.5px;
  font-weight: 600;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: #6ee7b7;
  margin-bottom: 16px;
}

.fep-arch-two {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.fep-node {
  border-radius: 10px;
  padding: 12px 14px;
  text-align: center;
}

.fep-node-entry {
  background: rgba(16, 185, 129, 0.14);
  border: 1px solid rgba(52, 211, 153, 0.35);
}

.fep-node-core {
  background: linear-gradient(90deg, rgba(5, 150, 105, 0.32), rgba(13, 148, 136, 0.32));
  border: 1px solid #34d399;
}

.fep-node-plugins {
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.14);
}

.fep-node-bottom {
  background: rgba(245, 158, 11, 0.12);
  border: 1px solid rgba(251, 191, 36, 0.35);
}

.fep-node-title {
  font-size: 13.5px;
  font-weight: 700;
  color: #ffffff;
}

.fep-node-sub {
  margin-top: 4px;
  font-size: 11.5px;
  font-family: var(--vp-font-family-mono);
  color: #a7f3d0;
}

.fep-node-tags {
  display: flex;
  justify-content: center;
  gap: 10px;
  margin-top: 8px;
  flex-wrap: wrap;
}

.fep-node-tags span {
  font-family: var(--vp-font-family-mono);
  font-size: 12px;
  padding: 2px 10px;
  border-radius: 999px;
  background: rgba(6, 78, 59, 0.85);
  border: 1px solid rgba(110, 231, 183, 0.45);
  color: #d1fae5;
}

.fep-plugin-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 6px;
  margin-top: 10px;
}

@media (max-width: 520px) {
  .fep-plugin-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.fep-plugin-grid span {
  font-size: 11.5px;
  padding: 4px 6px;
  border-radius: 6px;
  background: rgba(16, 185, 129, 0.12);
  color: #d1fae5;
}

.fep-arch-arrow {
  text-align: center;
  font-size: 11.5px;
  color: #6ee7b7;
  margin: 8px 0;
  opacity: 0.85;
}

/* Code Showcase & Dep Card */
.fep-code-showcase,
.fep-dep-card {
  background: var(--fep-card-bg);
  border: 1px solid var(--fep-card-border);
  border-radius: 14px;
  padding: 18px 20px 20px;
  box-shadow: var(--fep-card-shadow);
}

.fep-code-tabs,
.fep-dep-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  border-bottom: 1px solid var(--fep-card-border);
  margin-bottom: 16px;
}

.fep-code-tab,
.fep-dep-tab {
  position: relative;
  padding: 8px 16px 11px;
  font-size: 14px;
  font-weight: 600;
  color: var(--vp-c-text-2);
  background: transparent;
  border: none;
  cursor: pointer;
  transition: color 0.18s ease;
}

.fep-code-tab:hover,
.fep-dep-tab:hover {
  color: var(--vp-c-brand-1);
}

.fep-code-tab.active,
.fep-dep-tab.active {
  color: var(--vp-c-brand-1);
}

.fep-code-tab.active::after,
.fep-dep-tab.active::after {
  content: '';
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: -1px;
  height: 2.5px;
  border-radius: 2px;
  background: var(--vp-c-brand-1);
}

.fep-code-window {
  border-radius: 12px;
  overflow: hidden;
  background: #1e242b;
  border: 1px solid #2d3640;
}

.fep-window-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px;
  background: #161b20;
  border-bottom: 1px solid #2a323b;
}

.fep-window-dots {
  display: flex;
  gap: 6px;
}

.dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
}

.dot.red { background: #ef4444; }
.dot.yellow { background: #f59e0b; }
.dot.green { background: #10b981; }

.fep-window-file {
  font-family: var(--vp-font-family-mono);
  font-size: 12px;
  color: #94a3b8;
}

.fep-copy-btn {
  padding: 4px 10px;
  border-radius: 6px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  background: rgba(255, 255, 255, 0.06);
  color: #e2e8f0;
  font-size: 12px;
  cursor: pointer;
  transition: background 0.15s;
}

.fep-copy-btn:hover {
  background: rgba(16, 185, 129, 0.24);
  border-color: rgba(52, 211, 153, 0.5);
}

.fep-code-pre {
  margin: 0;
  padding: 18px 20px;
  overflow-x: auto;
  font-family: var(--vp-font-family-mono);
  font-size: 13.5px;
  line-height: 1.7;
  color: #e2e8f0;
}

/* Environment Callout (Forest yellow callout style) */
.fep-env-box {
  margin-top: 18px;
  padding: 16px 20px;
  border-radius: 10px;
  background: var(--vp-custom-block-warning-bg);
  border-left: 4px solid var(--vp-custom-block-warning-border);
  color: var(--vp-c-text-1);
}

.fep-env-title {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--vp-custom-block-warning-text);
  margin-bottom: 8px;
}

.fep-env-box ul {
  margin: 0;
  padding-left: 18px;
  font-size: 13.8px;
  line-height: 1.75;
}

.fep-env-box code {
  font-family: var(--vp-font-family-mono);
  font-size: 12.5px;
  padding: 2px 6px;
  border-radius: 5px;
  color: var(--vp-code-color);
  background: var(--vp-code-bg);
}
</style>
