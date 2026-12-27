# 项目介绍

fast-excel-plus 是基于 [FastExcel](https://github.com/apache/fesod) 的 Excel 导入导出增强工具，通过注解即可实现 Excel 的导入导出功能。无需编写繁琐的文件处理代码，只需在实体类和 Controller 方法上添加注解，即可快速完成 Excel 的读写操作。

## 特性

- **简单易用** — 通过注解即可实现 Excel 导入导出
- **功能丰富** — 支持单/多 Sheet、模板导出、数据验证等
- **灵活定制** — 支持自定义转换器、样式处理器
- **统一双向映射** — 支持 `@ExcelEnum`、`ExcelEnumValue`、`@ExcelMap`（静态/动态/Provider）与 `@ExcelDict` 免写 `converter` 自动双向转换
- **字典转换** — 支持对接全局 `DictService` 的字典值与标签自动互转
- **数据脱敏** — 支持手机号、身份证等敏感数据脱敏
- **国际化支持** — Excel 表头支持国际化
- **数据验证** — 导入时自动进行数据校验
- **空数据导出** — 支持导出只有表头的空 Excel
- **合并单元格** — 支持同值自动合并，支持依赖关系合并
- **进度回调** — 支持实时监听导出进度
- **嵌套对象导出** — 支持从嵌套对象、集合、Map 中提取字段值
- **对象自动展开** — 自动展开嵌套对象的所有字段
- **List 展开** — 将 List 集合展开为多行
- **条件样式** — 根据单元格值自动应用不同样式
- **动态表头** — 根据数据动态生成表头列
- **嵌套对象导入** — 导入时自动创建并填充嵌套对象
- **List 聚合导入** — 将多行数据聚合回包含 List 的对象
- **数据验证** — Excel 列添加数据验证规则
- **多 Sheet 关联** — 主表和关联数据自动导出到不同 Sheet
- **冻结窗格** — 支持冻结指定行和列
- **条件格式** — 支持数据条、色阶、图标集等
- **批注** — 为单元格添加批注说明
- **图片导出** — 支持将图片嵌入到 Excel 单元格中
- **Excel 加密** — 支持密码保护 Excel 文件
- **水印** — 为 Excel 添加水印保护
- **图表导出** — 在 Excel 中自动生成图表

## 依赖要求

- JDK 11+（Spring Boot 4.x 需 JDK 17+）
- Spring Boot 2.7+、3.x 或 4.x

## 致谢

- [FastExcel](https://github.com/apache/fesod) — 阿里巴巴开源的 Excel 处理工具
- [Spring Boot](https://spring.io/projects/spring-boot) — Spring Boot 框架

## 许可证

本项目采用 [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) 许可证。
