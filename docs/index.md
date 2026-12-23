---
layout: home

hero:
  name: fast-excel-plus
  text: Excel 导入导出增强工具
  tagline: 基于 FastExcel，支持注解声明式与编程式双引擎，一站式解决企业级复杂 Excel 读写场景
  actions:
    - theme: brand
      text: 快速开始
      link: /guide/getting-started
    - theme: alt
      text: 编程式 API
      link: /api/
    - theme: alt
      text: 项目简介
      link: /guide/introduction
    - theme: alt
      text: GitHub
      link: https://github.com/HaiTao-G/fast-excel-plus

features:
  - icon: 🚀
    title: 注解式 + 编程式双引擎
    details: Controller 层通过 @ExportExcel / @ImportExcel 零样板代码；Service / 定时任务可通过 FastExcelPlus 流式 API 自由读写任意流
  - icon: 🧩
    title: 复杂对象与多表建模
    details: 支持嵌套路径提取（@NestedProperty）、对象自动展开（@FlattenProperty）、List 展开/聚合（@FlattenList）与多 Sheet 关联超链接导出
  - icon: 🖼️
    title: 全链路图片导入导出
    details: 导出支持 URL、本地路径、Base64、byte[] 与多图排版；导入结合 POI Drawing 坐标范围匹配与 Base64 自动兼容
  - icon: ✅
    title: 单字段 + 跨字段组合校验
    details: 导入内置 JSR-380 单字段校验与 10 种跨字段校验规则（字段比较、条件必填、唯一组合、公式计算等），精准返回行号与字段错误
  - icon: 🎨
    title: 丰富的视觉与表格增强
    details: 支持同值级联聚合合并单元格、动态表头、条件样式/条件格式、数据验证下拉框、图表、水印、批注与冻结窗格
  - icon: 🔐
    title: 企业级安全与国际化
    details: 内置 9 种敏感数据脱敏规则、字典值/标签双向转换、Spring MessageSource 表头国际化及密码加密保护
  - icon: 📈
    title: 进度回调与大数据友好
    details: 导入导出均支持可配置间隔的进度监听回调，轻松接入 WebSocket / SSE 展示实时进度
  - icon: ⚡
    title: Spring Boot 2.x & 3.x 兼容
    details: 基于 FastExcel 1.3.0，核心编程式引擎零 Servlet 依赖，通过 FastExcelWeb 隔离 Web 层，无缝适配 Spring Boot 2.x 与 3.x
---
