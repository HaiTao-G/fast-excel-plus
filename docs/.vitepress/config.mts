import { defineConfig } from 'vitepress'

export default defineConfig({
  title: 'fast-excel-plus',
  base: '/fast-excel-plus/',

  head: [
    ['link', { rel: 'icon', type: 'image/svg+xml', href: '/fast-excel-plus/logo.svg' }],
  ],

  markdown: {
    lineNumbers: true,
  },

  locales: {
    root: {
      label: '简体中文',
      lang: 'zh-CN',
      description: '注解声明式与编程式双修的企业级 Excel 导入导出增强工具',
      themeConfig: {
        nav: [
          { text: '首页', link: '/' },
          { text: '功能地图', link: '/guide/feature-map', activeMatch: '^/guide/feature-map' },
          {
            text: '入门',
            activeMatch: '^/guide/(introduction|getting-started|installation)',
            items: [
              { text: '📖 项目介绍', link: '/guide/introduction' },
              { text: '🚀 快速开始', link: '/guide/getting-started' },
              { text: '⚙️ 安装配置', link: '/guide/installation' },
            ],
          },
          {
            text: '声明式接口',
            activeMatch: '^/(export/(basic-export|multi-sheet|template-export|dynamic-filename|progress-callback)|import/(basic-import|template-generator|cross-field-validation|progress-and-errors))',
            items: [
              {
                text: '导出接口（@ExportExcel）',
                items: [
                  { text: '📤 基本导出', link: '/export/basic-export' },
                  { text: '📑 多 Sheet 导出', link: '/export/multi-sheet' },
                  { text: '📋 模板导出与填充', link: '/export/template-export' },
                  { text: '🏷️ 动态文件名', link: '/export/dynamic-filename' },
                  { text: '📈 导出进度回调', link: '/export/progress-callback' },
                ],
              },
              {
                text: '导入接口（@ImportExcel）',
                items: [
                  { text: '📥 基本导入与校验', link: '/import/basic-import' },
                  { text: '📄 导入模板生成', link: '/import/template-generator' },
                  { text: '🛡️ 跨字段校验', link: '/import/cross-field-validation' },
                  { text: '📋 导入进度与错误处理', link: '/import/progress-and-errors' },
                ],
              },
            ],
          },
          {
            text: '编程式接口',
            activeMatch: '^/(api|programmatic)/',
            items: [
              { text: '⚡ 编程式接口总览', link: '/api/' },
              {
                text: '导出 API（FastExcelPlus.export）',
                items: [
                  { text: '📤 单 / 多 Sheet 与流式导出', link: '/programmatic/export' },
                  { text: '🌐 Web 响应导出 (FastExcelWeb)', link: '/programmatic/web-export' },
                  { text: '🎨 水印、图表、进度与扩展', link: '/programmatic/export-advanced' },
                ],
              },
              {
                text: '导入 API（FastExcelPlus.read）',
                items: [
                  { text: '📥 基础导入与结果校验', link: '/programmatic/import' },
                  { text: '🌊 大文件分批与多 Sheet 导入', link: '/programmatic/batch-and-multi-sheet' },
                ],
              },
            ],
          },
          {
            text: '高级特性',
            activeMatch: '^/(export/(nested-object|list-expand|dynamic-header|merge-cells|custom-style|conditional-style)|import/(nested-object|list-aggregation|image-import)|advanced/)',
            items: [
              {
                text: '复杂数据结构',
                items: [
                  { text: '🧬 嵌套对象导出', link: '/export/nested-object' },
                  { text: '🧩 嵌套对象导入', link: '/import/nested-object' },
                  { text: '📦 List 展开导出', link: '/export/list-expand' },
                  { text: '🧱 List 聚合导入', link: '/import/list-aggregation' },
                  { text: '🔀 动态表头导出', link: '/export/dynamic-header' },
                  { text: '🧭 多 Sheet 关联导出', link: '/advanced/multi-sheet-linked' },
                ],
              },
              {
                text: '样式、媒体与安全',
                items: [
                  { text: '🔗 合并、样式与条件格式', link: '/export/merge-cells' },
                  { text: '📷 图片导出与导入', link: '/advanced/image-export' },
                  { text: '📉 图表与水印', link: '/advanced/chart-export' },
                  { text: '🔄 枚举与 Map 映射', link: '/advanced/enum-map-mapping' },
                  { text: '🔐 加密、脱敏、字典与行号', link: '/advanced/encryption' },
                ],
              },
            ],
          },
          {
            text: '企业实战',
            activeMatch: '^/(practice/|technical-design)',
            items: [
              { text: '👁️ 导入预览与确认入库', link: '/practice/preview-import' },
              { text: '⚡ 异步导入与 SSE 实时进度', link: '/practice/async-sse-progress' },
              { text: '🧪 编程式内存闭环测试', link: '/practice/roundtrip-testing' },
              { text: '🏛️ 技术架构设计', link: '/technical-design' },
            ],
          },
        ],

        sidebar: [
          {
            text: '入门指南',
            collapsed: false,
            items: [
              { text: '📖 项目介绍', link: '/guide/introduction' },
              { text: '🗺️ 功能导航地图', link: '/guide/feature-map' },
              { text: '🚀 快速开始', link: '/guide/getting-started' },
              { text: '⚙️ 安装配置', link: '/guide/installation' },
            ],
          },
          {
            text: '声明式接口',
            collapsed: false,
            items: [
              {
                text: '导出接口（@ExportExcel）',
                collapsed: false,
                items: [
                  { text: '📤 基本导出', link: '/export/basic-export' },
                  { text: '📑 多 Sheet 导出', link: '/export/multi-sheet' },
                  { text: '📋 模板导出与填充', link: '/export/template-export' },
                  { text: '🏷️ 动态文件名', link: '/export/dynamic-filename' },
                  { text: '📈 导出进度回调', link: '/export/progress-callback' },
                ],
              },
              {
                text: '导入接口（@ImportExcel）',
                collapsed: false,
                items: [
                  { text: '📥 基本导入与校验', link: '/import/basic-import' },
                  { text: '📄 导入模板生成', link: '/import/template-generator' },
                  { text: '🛡️ 跨字段校验', link: '/import/cross-field-validation' },
                  { text: '📋 导入进度与错误处理', link: '/import/progress-and-errors' },
                ],
              },
            ],
          },
          {
            text: '编程式接口',
            collapsed: false,
            items: [
              { text: '⚡ 编程式接口总览', link: '/api/' },
              {
                text: '导出 API',
                collapsed: false,
                items: [
                  { text: '📤 单 / 多 Sheet 与流式导出', link: '/programmatic/export' },
                  { text: '🌐 Web 响应导出 (FastExcelWeb)', link: '/programmatic/web-export' },
                  { text: '🎨 水印、图表、进度与扩展', link: '/programmatic/export-advanced' },
                ],
              },
              {
                text: '导入 API',
                collapsed: false,
                items: [
                  { text: '📥 基础导入与结果校验', link: '/programmatic/import' },
                  { text: '🌊 大文件分批与多 Sheet 导入', link: '/programmatic/batch-and-multi-sheet' },
                ],
              },
            ],
          },
          {
            text: '复杂数据结构',
            collapsed: false,
            items: [
              { text: '🧬 嵌套对象导出', link: '/export/nested-object' },
              { text: '🧩 嵌套对象导入', link: '/import/nested-object' },
              { text: '📦 List 展开导出', link: '/export/list-expand' },
              { text: '🧱 List 聚合导入', link: '/import/list-aggregation' },
              { text: '🔀 动态表头导出', link: '/export/dynamic-header' },
              { text: '🧭 多 Sheet 关联导出', link: '/advanced/multi-sheet-linked' },
            ],
          },
          {
            text: '高级特性',
            collapsed: false,
            items: [
              {
                text: '样式与单元格增强',
                collapsed: false,
                items: [
                  { text: '🔗 合并单元格', link: '/export/merge-cells' },
                  { text: '🎨 自定义样式与扩展', link: '/export/custom-style' },
                  { text: '🎯 条件样式', link: '/export/conditional-style' },
                  { text: '📊 原生条件格式', link: '/advanced/conditional-format' },
                  { text: '❄️ Sheet 样式与冻结窗格', link: '/advanced/freeze-panes' },
                  { text: '💬 单元格批注', link: '/advanced/comment' },
                  { text: '✅ 数据验证下拉框', link: '/advanced/data-validation' },
                ],
              },
              {
                text: '图片、图表与水印',
                collapsed: false,
                items: [
                  { text: '📷 图片导出', link: '/advanced/image-export' },
                  { text: '🖼️ 图片导入', link: '/import/image-import' },
                  { text: '📉 图表导出', link: '/advanced/chart-export' },
                  { text: '💧 背景水印', link: '/advanced/watermark' },
                ],
              },
              {
                text: '安全、转换与辅助',
                collapsed: false,
                items: [
                  { text: '🔄 枚举与 Map 双向映射', link: '/advanced/enum-map-mapping' },
                  { text: '📖 字典转换', link: '/advanced/dict-conversion' },
                  { text: '🔐 Excel 加密保护', link: '/advanced/encryption' },
                  { text: '🕶️ 数据脱敏', link: '/advanced/data-masking' },
                  { text: '🌍 表头国际化', link: '/advanced/i18n' },
                  { text: '🔢 自动行号', link: '/advanced/row-number' },
                ],
              },
            ],
          },
          {
            text: '企业级实战与架构',
            collapsed: false,
            items: [
              { text: '👁️ 导入预览与确认入库', link: '/practice/preview-import' },
              { text: '⚡ 异步导入与 SSE 实时进度', link: '/practice/async-sse-progress' },
              { text: '🧪 编程式内存闭环测试', link: '/practice/roundtrip-testing' },
              { text: '🏛️ 技术架构设计', link: '/technical-design' },
            ],
          },
        ],

        outline: {
          label: '本页目录',
          level: [2, 3],
        },

        lastUpdated: {
          text: '最后更新于',
        },

        docFooter: {
          prev: '上一篇',
          next: '下一篇',
        },

        footer: {
          message: '基于 Apache License 2.0 许可发布',
          copyright: 'Copyright © 2024-2026 HaiTao_G',
        },

        returnToTopLabel: '回到顶部',
        sidebarMenuLabel: '菜单',
        darkModeSwitchLabel: '外观',
        lightModeSwitchTitle: '切换到浅色模式',
        darkModeSwitchTitle: '切换到深色模式',
        langMenuLabel: '切换语言',
      },
    },

    en: {
      label: 'English',
      lang: 'en-US',
      link: '/en/',
      description: 'Enterprise-grade Excel import/export toolkit supporting both declarative annotations and programmatic Fluent API',
      themeConfig: {
        nav: [
          { text: 'Home', link: '/en/' },
          { text: 'Feature Map', link: '/en/guide/feature-map', activeMatch: '^/en/guide/feature-map' },
          {
            text: 'Guide',
            activeMatch: '^/en/guide/(introduction|getting-started|installation)',
            items: [
              { text: '📖 Introduction', link: '/en/guide/introduction' },
              { text: '🚀 Getting Started', link: '/en/guide/getting-started' },
              { text: '⚙️ Installation', link: '/en/guide/installation' },
            ],
          },
          {
            text: 'Declarative',
            activeMatch: '^/en/(export/(basic-export|multi-sheet|template-export|dynamic-filename|progress-callback)|import/(basic-import|template-generator|cross-field-validation|progress-and-errors))',
            items: [
              {
                text: 'Export (@ExportExcel)',
                items: [
                  { text: '📤 Basic Export', link: '/en/export/basic-export' },
                  { text: '📑 Multi-Sheet Export', link: '/en/export/multi-sheet' },
                  { text: '📋 Template Export & Fill', link: '/en/export/template-export' },
                  { text: '🏷️ Dynamic Filename', link: '/en/export/dynamic-filename' },
                  { text: '📈 Export Progress Callback', link: '/en/export/progress-callback' },
                ],
              },
              {
                text: 'Import (@ImportExcel)',
                items: [
                  { text: '📥 Basic Import & Validation', link: '/en/import/basic-import' },
                  { text: '📄 Import Template Generator', link: '/en/import/template-generator' },
                  { text: '🛡️ Cross-Field Validation', link: '/en/import/cross-field-validation' },
                  { text: '📋 Import Progress & Errors', link: '/en/import/progress-and-errors' },
                ],
              },
            ],
          },
          {
            text: 'Programmatic',
            activeMatch: '^/en/(api|programmatic)/',
            items: [
              { text: '⚡ Programmatic API Overview', link: '/en/api/' },
              {
                text: 'Export API (FastExcelPlus.export)',
                items: [
                  { text: '📤 Single / Multi-Sheet & Streaming', link: '/en/programmatic/export' },
                  { text: '🌐 Web Response (FastExcelWeb)', link: '/en/programmatic/web-export' },
                  { text: '🎨 Watermark, Chart & Extensions', link: '/en/programmatic/export-advanced' },
                ],
              },
              {
                text: 'Import API (FastExcelPlus.read)',
                items: [
                  { text: '📥 Basic Import & Validation', link: '/en/programmatic/import' },
                  { text: '🌊 Batch & Multi-Sheet Import', link: '/en/programmatic/batch-and-multi-sheet' },
                ],
              },
            ],
          },
          {
            text: 'Advanced',
            activeMatch: '^/en/(export/(nested-object|list-expand|dynamic-header|merge-cells|custom-style|conditional-style)|import/(nested-object|list-aggregation|image-import)|advanced/)',
            items: [
              {
                text: 'Complex Data Structures',
                items: [
                  { text: '🧬 Nested Object Export', link: '/en/export/nested-object' },
                  { text: '🧩 Nested Object Import', link: '/en/import/nested-object' },
                  { text: '📦 List Expansion Export', link: '/en/export/list-expand' },
                  { text: '🧱 List Aggregation Import', link: '/en/import/list-aggregation' },
                  { text: '🔀 Dynamic Header Export', link: '/en/export/dynamic-header' },
                  { text: '🧭 Multi-Sheet Linked Export', link: '/en/advanced/multi-sheet-linked' },
                ],
              },
              {
                text: 'Styles, Media & Security',
                items: [
                  { text: '🔗 Merge, Styles & Formatting', link: '/en/export/merge-cells' },
                  { text: '📷 Image Export & Import', link: '/en/advanced/image-export' },
                  { text: '📉 Charts & Watermark', link: '/en/advanced/chart-export' },
                  { text: '🔄 Enum & Map Mapping', link: '/en/advanced/enum-map-mapping' },
                  { text: '🔐 Encryption, Masking & Dict', link: '/en/advanced/encryption' },
                ],
              },
            ],
          },
          {
            text: 'Practice',
            activeMatch: '^/en/(practice/|technical-design)',
            items: [
              { text: '👁️ Import Preview & Confirm', link: '/en/practice/preview-import' },
              { text: '⚡ Async Import & SSE Progress', link: '/en/practice/async-sse-progress' },
              { text: '🧪 In-Memory Roundtrip Testing', link: '/en/practice/roundtrip-testing' },
              { text: '🏛️ Technical Architecture', link: '/en/technical-design' },
            ],
          },
        ],

        sidebar: [
          {
            text: 'Getting Started',
            collapsed: false,
            items: [
              { text: '📖 Introduction', link: '/en/guide/introduction' },
              { text: '🗺️ Feature Map', link: '/en/guide/feature-map' },
              { text: '🚀 Quick Start', link: '/en/guide/getting-started' },
              { text: '⚙️ Installation', link: '/en/guide/installation' },
            ],
          },
          {
            text: 'Declarative API',
            collapsed: false,
            items: [
              {
                text: 'Export (@ExportExcel)',
                collapsed: false,
                items: [
                  { text: '📤 Basic Export', link: '/en/export/basic-export' },
                  { text: '📑 Multi-Sheet Export', link: '/en/export/multi-sheet' },
                  { text: '📋 Template Export & Fill', link: '/en/export/template-export' },
                  { text: '🏷️ Dynamic Filename', link: '/en/export/dynamic-filename' },
                  { text: '📈 Export Progress Callback', link: '/en/export/progress-callback' },
                ],
              },
              {
                text: 'Import (@ImportExcel)',
                collapsed: false,
                items: [
                  { text: '📥 Basic Import & Validation', link: '/en/import/basic-import' },
                  { text: '📄 Import Template Generator', link: '/en/import/template-generator' },
                  { text: '🛡️ Cross-Field Validation', link: '/en/import/cross-field-validation' },
                  { text: '📋 Import Progress & Errors', link: '/en/import/progress-and-errors' },
                ],
              },
            ],
          },
          {
            text: 'Programmatic API',
            collapsed: false,
            items: [
              { text: '⚡ API Overview', link: '/en/api/' },
              {
                text: 'Export API',
                collapsed: false,
                items: [
                  { text: '📤 Single / Multi-Sheet & Streaming', link: '/en/programmatic/export' },
                  { text: '🌐 Web Response (FastExcelWeb)', link: '/en/programmatic/web-export' },
                  { text: '🎨 Watermark, Chart & Extensions', link: '/en/programmatic/export-advanced' },
                ],
              },
              {
                text: 'Import API',
                collapsed: false,
                items: [
                  { text: '📥 Basic Import & Validation', link: '/en/programmatic/import' },
                  { text: '🌊 Batch & Multi-Sheet Import', link: '/en/programmatic/batch-and-multi-sheet' },
                ],
              },
            ],
          },
          {
            text: 'Complex Data Structures',
            collapsed: false,
            items: [
              { text: '🧬 Nested Object Export', link: '/en/export/nested-object' },
              { text: '🧩 Nested Object Import', link: '/en/import/nested-object' },
              { text: '📦 List Expansion Export', link: '/en/export/list-expand' },
              { text: '🧱 List Aggregation Import', link: '/en/import/list-aggregation' },
              { text: '🔀 Dynamic Header Export', link: '/en/export/dynamic-header' },
              { text: '🧭 Multi-Sheet Linked Export', link: '/en/advanced/multi-sheet-linked' },
            ],
          },
          {
            text: 'Advanced Features',
            collapsed: false,
            items: [
              {
                text: 'Styles & Cell Enhancements',
                collapsed: false,
                items: [
                  { text: '🔗 Merge Cells', link: '/en/export/merge-cells' },
                  { text: '🎨 Custom Styles & Extensions', link: '/en/export/custom-style' },
                  { text: '🎯 Conditional Style', link: '/en/export/conditional-style' },
                  { text: '📊 Conditional Formatting', link: '/en/advanced/conditional-format' },
                  { text: '❄️ Sheet Style & Freeze Panes', link: '/en/advanced/freeze-panes' },
                  { text: '💬 Cell Comments', link: '/en/advanced/comment' },
                  { text: '✅ Data Validation & Dropdowns', link: '/en/advanced/data-validation' },
                ],
              },
              {
                text: 'Images, Charts & Watermark',
                collapsed: false,
                items: [
                  { text: '📷 Image Export', link: '/en/advanced/image-export' },
                  { text: '🖼️ Image Import', link: '/en/import/image-import' },
                  { text: '📉 Chart Export', link: '/en/advanced/chart-export' },
                  { text: '💧 Background Watermark', link: '/en/advanced/watermark' },
                ],
              },
              {
                text: 'Security, Mapping & Utilities',
                collapsed: false,
                items: [
                  { text: '🔄 Enum & Map Bidirectional Mapping', link: '/en/advanced/enum-map-mapping' },
                  { text: '📖 Dictionary Conversion', link: '/en/advanced/dict-conversion' },
                  { text: '🔐 Excel Encryption', link: '/en/advanced/encryption' },
                  { text: '🕶️ Data Masking', link: '/en/advanced/data-masking' },
                  { text: '🌍 Header Internationalization', link: '/en/advanced/i18n' },
                  { text: '🔢 Auto Row Number', link: '/en/advanced/row-number' },
                ],
              },
            ],
          },
          {
            text: 'Enterprise Practice & Architecture',
            collapsed: false,
            items: [
              { text: '👁️ Import Preview & Confirm', link: '/en/practice/preview-import' },
              { text: '⚡ Async Import & SSE Progress', link: '/en/practice/async-sse-progress' },
              { text: '🧪 In-Memory Roundtrip Testing', link: '/en/practice/roundtrip-testing' },
              { text: '🏛️ Technical Architecture', link: '/en/technical-design' },
            ],
          },
        ],

        outline: {
          label: 'On this page',
          level: [2, 3],
        },

        lastUpdated: {
          text: 'Last updated',
        },

        docFooter: {
          prev: 'Previous page',
          next: 'Next page',
        },

        footer: {
          message: 'Released under the Apache License 2.0',
          copyright: 'Copyright © 2024-2026 HaiTao_G',
        },

        returnToTopLabel: 'Back to top',
        sidebarMenuLabel: 'Menu',
        darkModeSwitchLabel: 'Appearance',
        lightModeSwitchTitle: 'Switch to light theme',
        darkModeSwitchTitle: 'Switch to dark theme',
        langMenuLabel: 'Change language',
      },
    },
  },

  themeConfig: {
    logo: '/logo.svg',
    siteTitle: 'fast-excel-plus',

    socialLinks: [
      { icon: 'github', link: 'https://github.com/HaiTao-G/fast-excel-plus' },
    ],

    search: {
      provider: 'local',
      options: {
        detailedView: true,
        locales: {
          root: {
            translations: {
              button: {
                buttonText: '搜索文档 / 注解',
                buttonAriaLabel: '搜索文档',
              },
              modal: {
                displayDetails: '显示详细列表',
                noResultsText: '无法找到相关结果',
                resetButtonTitle: '清除查询条件',
                footer: {
                  selectText: '选择',
                  navigateText: '切换',
                  closeText: '关闭',
                },
              },
            },
          },
          en: {
            translations: {
              button: {
                buttonText: 'Search docs / annotations',
                buttonAriaLabel: 'Search documentation',
              },
              modal: {
                displayDetails: 'Display detailed list',
                noResultsText: 'No results found',
                resetButtonTitle: 'Reset search',
                footer: {
                  selectText: 'to select',
                  navigateText: 'to navigate',
                  closeText: 'to close',
                },
              },
            },
          },
        },
      },
    },
  },
})
