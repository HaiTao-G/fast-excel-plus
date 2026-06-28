import { defineConfig } from 'vitepress'

export default defineConfig({
  lang: 'zh-CN',
  title: 'fast-excel-plus',
  description: '基于 FastExcel 的 Excel 导入导出增强工具',
  base: '/fast-excel-plus/',

  head: [
    ['link', { rel: 'icon', href: '/fast-excel-plus/favicon.ico' }],
  ],

  themeConfig: {
    logo: '/logo.svg',
    siteTitle: 'fast-excel-plus',

    nav: [
      { text: '指南', link: '/guide/introduction', activeMatch: '/guide/' },
      { text: 'API参考', link: '/api/', activeMatch: '/api/' },
      { text: 'GitHub', link: 'https://github.com/HaiTao-G/fast-excel-plus' },
    ],

    sidebar: [
      {
        text: '指南',
        collapsed: false,
        items: [
          { text: '介绍', link: '/guide/introduction' },
          { text: '快速开始', link: '/guide/getting-started' },
          { text: '安装配置', link: '/guide/installation' },
        ],
      },
      {
        text: '导出功能',
        collapsed: false,
        items: [
          { text: '基本导出', link: '/export/basic-export' },
          { text: '多Sheet导出', link: '/export/multi-sheet' },
          { text: '模板导出', link: '/export/template-export' },
          { text: '动态文件名', link: '/export/dynamic-filename' },
          { text: '自定义样式', link: '/export/custom-style' },
          { text: '合并单元格', link: '/export/merge-cells' },
          { text: '进度回调', link: '/export/progress-callback' },
          { text: '嵌套对象导出', link: '/export/nested-object' },
          { text: 'List展开', link: '/export/list-expand' },
          { text: '条件样式', link: '/export/conditional-style' },
          { text: '动态表头', link: '/export/dynamic-header' },
        ],
      },
      {
        text: '导入功能',
        collapsed: false,
        items: [
          { text: '基本导入', link: '/import/basic-import' },
          { text: '嵌套对象导入', link: '/import/nested-object' },
          { text: 'List聚合导入', link: '/import/list-aggregation' },
        ],
      },
      {
        text: '高级功能',
        collapsed: false,
        items: [
          { text: '数据验证', link: '/advanced/data-validation' },
          { text: '多Sheet关联导出', link: '/advanced/multi-sheet-linked' },
          { text: '数据脱敏', link: '/advanced/data-masking' },
          { text: '字典转换', link: '/advanced/dict-conversion' },
          { text: '国际化', link: '/advanced/i18n' },
          { text: '图片导出', link: '/advanced/image-export' },
          { text: 'Excel加密', link: '/advanced/encryption' },
          { text: '水印', link: '/advanced/watermark' },
          { text: '图表导出', link: '/advanced/chart-export' },
          { text: '冻结窗格', link: '/advanced/freeze-panes' },
          { text: '条件格式', link: '/advanced/conditional-format' },
          { text: '批注', link: '/advanced/comment' },
        ],
      },
      {
        text: 'API参考',
        collapsed: false,
        items: [
          { text: '编程式 API', link: '/api/index' },
        ],
      },
    ],

    outline: {
      label: '页面导航',
      level: [2, 3],
    },

    lastUpdated: {
      text: '最后更新于',
    },

    docFooter: {
      prev: '上一页',
      next: '下一页',
    },

    socialLinks: [
      { icon: 'github', link: 'https://github.com/HaiTao-G/fast-excel-plus' },
    ],

    footer: {
      message: '基于 Apache License 2.0 许可发布',
      copyright: 'Copyright © 2024-2026 HaiTao_G',
    },

    search: {
      provider: 'local',
      options: {
        translations: {
          button: {
            buttonText: '搜索文档',
            buttonAriaLabel: '搜索文档',
          },
          modal: {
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
    },

    returnToTopLabel: '回到顶部',
    sidebarMenuLabel: '菜单',
    darkModeSwitchLabel: '主题',
    lightModeSwitchTitle: '切换到浅色模式',
    darkModeSwitchTitle: '切换到深色模式',
  },
})
