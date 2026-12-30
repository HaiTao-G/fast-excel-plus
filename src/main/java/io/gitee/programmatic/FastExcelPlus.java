package io.gitee.programmatic;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.support.ExcelTypeEnum;
import cn.idev.excel.write.handler.WriteHandler;
import io.gitee.annotation.ImportExcel;
import io.gitee.handle.ListAnalysisEventListener;
import io.gitee.head.HeadGenerator;
import io.gitee.listener.ExportProgressListener;
import io.gitee.listener.ImportProgressListener;

import java.io.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * 编程式 Excel 导出与导入入口
 * <p>
 * 使用示例：
 * <pre>
 * // 单 Sheet 导出
 * FastExcelPlus.export(userList)
 *     .fileName("用户列表")
 *     .sheetName("用户")
 *     .dataClass(User.class)
 *     .writeTo(outputStream);
 *
 * // 多 Sheet 导出（支持紧跟 .sheetAutoMerge() 等方法配置当前 Sheet，或传入 customizer）
 * FastExcelPlus.export()
 *     .fileName("报表")
 *     .sheet("用户", User.class, userList).sheetAutoMerge(true)
 *     .sheet("订单", Order.class, orderList, s -> s.getIncludes().add("orderNo"))
 *     .writeTo(outputStream);
 *
 * // 单 Sheet 导入 / 分批流式导入
 * ImportResult&lt;User&gt; result = FastExcelPlus.read(inputStream, User.class)
 *     .password("123456")
 *     .doReadWithResult();
 *
 * FastExcelPlus.read(inputStream, User.class)
 *     .doReadBatch(500, batch -> userService.saveBatch(batch));
 *
 * // 多 Sheet 导入
 * FastExcelPlus.readSheets(inputStream)
 *     .sheet(0, User.class, r -> saveUsers(r.getData()))
 *     .sheet("订单", Order.class, r -> saveOrders(r.getData()))
 *     .doRead();
 * </pre>
 * </p>
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
public final class FastExcelPlus {

    private static volatile ExcelExportEngine defaultEngine;
    private static volatile ExcelImportEngine defaultImportEngine;

    private FastExcelPlus() {
    }

    /**
     * 设置默认导出引擎（由 Spring 自动配置调用）
     */
    public static void setDefaultEngine(ExcelExportEngine engine) {
        defaultEngine = engine;
    }

    /**
     * 获取默认导出引擎（非 Spring 环境自动降级为默认实例）
     */
    public static ExcelExportEngine getDefaultExportEngine() {
        return defaultEngine != null ? defaultEngine : new ExcelExportEngine();
    }

    /**
     * 设置默认导入引擎（由 Spring 自动配置调用）
     */
    public static void setDefaultImportEngine(ExcelImportEngine engine) {
        defaultImportEngine = engine;
    }

    /**
     * 获取默认导入引擎（非 Spring 环境自动降级为默认实例）
     */
    public static ExcelImportEngine getDefaultImportEngine() {
        return defaultImportEngine != null ? defaultImportEngine : new ExcelImportEngine();
    }

    // ========== 导出入口 ==========

    /**
     * 单 Sheet 导出，预设数据
     */
    public static FastExcelPlusBuilder export(List<?> data) {
        return new FastExcelPlusBuilder(data);
    }

    /**
     * 多 Sheet 导出，通过 .sheet() 追加
     */
    public static FastExcelPlusBuilder export() {
        return new FastExcelPlusBuilder();
    }

    /**
     * 模板填充模式
     */
    public static FastExcelPlusBuilder fill(List<?> data) {
        return new FastExcelPlusBuilder(data).fill(true);
    }

    // ========== 单 Sheet 导入入口 ==========

    /**
     * 从 InputStream 编程式导入 Excel
     */
    public static <T> FastExcelImportBuilder<T> read(InputStream inputStream, Class<T> dataClass) {
        return new FastExcelImportBuilder<>(inputStream, dataClass);
    }

    /**
     * 从本地 File 编程式导入 Excel
     */
    public static <T> FastExcelImportBuilder<T> read(File file, Class<T> dataClass) {
        return new FastExcelImportBuilder<>(file, dataClass);
    }

    /**
     * 从本地文件路径编程式导入 Excel
     */
    public static <T> FastExcelImportBuilder<T> read(String filePath, Class<T> dataClass) {
        return new FastExcelImportBuilder<>(new File(filePath), dataClass);
    }

    /**
     * 从字节数组编程式导入 Excel
     */
    public static <T> FastExcelImportBuilder<T> read(byte[] bytes, Class<T> dataClass) {
        return new FastExcelImportBuilder<>(bytes, dataClass);
    }

    // ========== 多 Sheet 导入入口 ==========

    /**
     * 从 InputStream 多 Sheet 导入 Excel
     */
    public static FastExcelMultiImportBuilder readSheets(InputStream inputStream) {
        return new FastExcelMultiImportBuilder(inputStream);
    }

    /**
     * 从本地 File 多 Sheet 导入 Excel
     */
    public static FastExcelMultiImportBuilder readSheets(File file) {
        return new FastExcelMultiImportBuilder(file);
    }

    /**
     * 从本地文件路径多 Sheet 导入 Excel
     */
    public static FastExcelMultiImportBuilder readSheets(String filePath) {
        return new FastExcelMultiImportBuilder(new File(filePath));
    }

    /**
     * 从字节数组多 Sheet 导入 Excel
     */
    public static FastExcelMultiImportBuilder readSheets(byte[] bytes) {
        return new FastExcelMultiImportBuilder(bytes);
    }

    // ========== 导出 Builder ==========

    /**
     * 编程式 Excel 导出链式构建器（支持单 Sheet、多 Sheet、模板填充、加密、水印与图表配置）
     */
    public static class FastExcelPlusBuilder {

        private final ExportConfig config = new ExportConfig();
        private SheetConfig currentSheet;
        private ExcelExportEngine engine;

        FastExcelPlusBuilder(List<?> data) {
            SheetConfig sheet = new SheetConfig();
            sheet.setData(data != null ? data : Collections.emptyList());
            config.getSheets().add(sheet);
            this.currentSheet = sheet;
        }

        FastExcelPlusBuilder() {
        }

        // === 全局配置 ===

        /** 设置导出文件名（不含扩展名，Web 响应下载时生效） */
        public FastExcelPlusBuilder fileName(String fileName) {
            config.setFileName(fileName);
            return this;
        }

        /** 设置导出 Excel 格式类型（XLSX / XLS / CSV，默认 XLSX） */
        public FastExcelPlusBuilder suffix(ExcelTypeEnum suffix) {
            config.setSuffix(suffix);
            return this;
        }

        /** 设置工作簿打开密码 */
        public FastExcelPlusBuilder password(String password) {
            config.setPassword(password);
            return this;
        }

        /** 设置是否使用内存模式构建工作簿（默认 false 流式 SXSSF） */
        public FastExcelPlusBuilder inMemory(boolean inMemory) {
            config.setInMemory(inMemory);
            return this;
        }

        /** 设置写出完成后是否自动关闭目标输出流 */
        public FastExcelPlusBuilder autoCloseStream(boolean autoCloseStream) {
            config.setAutoCloseStream(autoCloseStream);
            return this;
        }

        /** 设置 classpath 下的导出模板文件名 */
        public FastExcelPlusBuilder template(String template) {
            config.setTemplate(template);
            return this;
        }

        /** 设置模板所在根目录路径（覆盖全局默认 excel 目录） */
        public FastExcelPlusBuilder templatePath(String templatePath) {
            config.setTemplatePath(templatePath);
            return this;
        }

        /** 设置全局仅导出的字段名白名单 */
        public FastExcelPlusBuilder include(String... fields) {
            config.getIncludeFields().addAll(Arrays.asList(fields));
            return this;
        }

        /** 设置全局需排除的字段名黑名单 */
        public FastExcelPlusBuilder exclude(String... fields) {
            config.getExcludeFields().addAll(Arrays.asList(fields));
            return this;
        }

        /** 设置是否仅导出带有 @ExcelProperty 注解的字段 */
        public FastExcelPlusBuilder onlyExcelProperty(boolean onlyExcelProperty) {
            config.setOnlyExcelProperty(onlyExcelProperty);
            return this;
        }

        /** 设置是否开启 @ExcelMerge 连续相同值自动合并单元格 */
        public FastExcelPlusBuilder autoMerge(boolean autoMerge) {
            config.setAutoMerge(autoMerge);
            return this;
        }

        /** 设置是否启用模板变量填充模式 */
        public FastExcelPlusBuilder fill(boolean fill) {
            config.setFill(fill);
            return this;
        }

        /** 设置是否启用表头国际化转换 */
        public FastExcelPlusBuilder i18nHeader(boolean i18nHeader) {
            config.setI18nHeader(i18nHeader);
            return this;
        }

        /** 设置全局自定义表头生成器类型 */
        public FastExcelPlusBuilder headGenerator(Class<? extends HeadGenerator> headGeneratorClass) {
            config.setHeadGeneratorClass(headGeneratorClass);
            return this;
        }

        /** 按类型注册自定义 WriteHandler */
        @SafeVarargs
        public final FastExcelPlusBuilder writeHandler(Class<? extends WriteHandler>... handlers) {
            config.getWriteHandlerClasses().addAll(Arrays.asList(handlers));
            return this;
        }

        /** 按实例注册自定义 WriteHandler */
        public FastExcelPlusBuilder writeHandler(WriteHandler... handlers) {
            config.getWriteHandlers().addAll(Arrays.asList(handlers));
            return this;
        }

        /** 按类型注册自定义类型转换器 Converter */
        @SafeVarargs
        public final FastExcelPlusBuilder converter(Class<? extends Converter>... converters) {
            config.getConverterClasses().addAll(Arrays.asList(converters));
            return this;
        }

        /** 按实例注册自定义类型转换器 Converter */
        public FastExcelPlusBuilder converter(Converter<?>... converters) {
            config.getConverters().addAll(Arrays.asList(converters));
            return this;
        }

        /**
         * 添加运行时动态键值映射表（配合 @ExcelMap(key = "...") 使用）
         */
        public FastExcelPlusBuilder mapping(String key, Map<?, String> mapping) {
            config.addMapping(key, mapping);
            return this;
        }

        /**
         * 批量添加运行时动态键值映射表
         */
        public FastExcelPlusBuilder mappings(Map<String, Map<?, String>> mappings) {
            if (mappings != null) {
                mappings.forEach(config::addMapping);
            }
            return this;
        }

        /**
         * 添加运行时动态下拉验证选项列表（配合 @ExcelValidation(type = LIST) 使用，key 匹配 optionsKey 或字段名）
         */
        public FastExcelPlusBuilder validationOptions(String key, Collection<String> options) {
            config.addValidationOptions(key, options);
            return this;
        }

        /**
         * 添加运行时动态下拉验证选项数组（配合 @ExcelValidation(type = LIST) 使用，key 匹配 optionsKey 或字段名）
         */
        public FastExcelPlusBuilder validationOptions(String key, String... options) {
            if (options != null) {
                config.addValidationOptions(key, Arrays.asList(options));
            }
            return this;
        }

        /**
         * 批量添加运行时动态下拉验证选项表
         */
        public FastExcelPlusBuilder validationOptions(Map<String, ? extends Collection<String>> optionsMap) {
            if (optionsMap != null) {
                optionsMap.forEach(config::addValidationOptions);
            }
            return this;
        }

        /**
         * 显式指定导出语种（用于异步任务或非 Spring 环境的国际化文案与动态下拉选项解析）
         */
        public FastExcelPlusBuilder locale(Locale locale) {
            config.setLocale(locale);
            return this;
        }

        /**
         * 自定义国际化占位符解析器（输入 {key} 中的 key，返回译文；返回 null 时保留原占位符）
         */
        public FastExcelPlusBuilder i18nResolver(UnaryOperator<String> i18nResolver) {
            config.setI18nResolver(i18nResolver);
            return this;
        }

        /** 设置导出进度回调监听器（使用默认回调间隔 100 行） */
        public FastExcelPlusBuilder progressListener(ExportProgressListener listener) {
            config.setProgressListener(listener);
            return this;
        }

        /** 设置导出进度回调监听器及触发行数间隔 */
        public FastExcelPlusBuilder progressListener(ExportProgressListener listener, int interval) {
            config.setProgressListener(listener);
            config.setProgressInterval(interval);
            return this;
        }

        /** 设置工作簿文字水印配置 */
        public FastExcelPlusBuilder watermark(WatermarkConfig watermark) {
            config.setWatermark(watermark);
            return this;
        }

        /** 追加图表配置 */
        public FastExcelPlusBuilder chart(ChartConfig chart) {
            config.getCharts().add(chart);
            return this;
        }

        // === 当前 Sheet 快捷配置（作用于 export(data) 或最近一次 .sheet(...) 添加的 Sheet） ===

        /** 设置当前 Sheet 名称 */
        public FastExcelPlusBuilder sheetName(String sheetName) {
            ensureCurrentSheet().setSheetName(sheetName);
            return this;
        }

        /** 设置当前 Sheet 序号（0-based） */
        public FastExcelPlusBuilder sheetNo(int sheetNo) {
            ensureCurrentSheet().setSheetNo(sheetNo);
            return this;
        }

        /** 设置当前 Sheet 的实体数据类型（用于解析表头与注解，空列表导出表头时必填） */
        public FastExcelPlusBuilder dataClass(Class<?> dataClass) {
            ensureCurrentSheet().setDataClass(dataClass);
            return this;
        }

        /** 设置当前 Sheet 仅导出的字段名列表 */
        public FastExcelPlusBuilder sheetIncludes(String... fields) {
            ensureCurrentSheet().getIncludes().addAll(Arrays.asList(fields));
            return this;
        }

        /** 设置当前 Sheet 排除导出的字段名列表 */
        public FastExcelPlusBuilder sheetExcludes(String... fields) {
            ensureCurrentSheet().getExcludes().addAll(Arrays.asList(fields));
            return this;
        }

        /** 设置当前 Sheet 是否仅导出标注 @ExcelProperty 的字段 */
        public FastExcelPlusBuilder sheetOnlyExcelProperty(boolean onlyExcelProperty) {
            ensureCurrentSheet().setOnlyExcelProperty(onlyExcelProperty);
            return this;
        }

        /** 设置当前 Sheet 是否自动合并相同值单元格 */
        public FastExcelPlusBuilder sheetAutoMerge(boolean autoMerge) {
            ensureCurrentSheet().setAutoMerge(autoMerge);
            return this;
        }

        /** 设置当前 Sheet 数据验证起始行（0-based） */
        public FastExcelPlusBuilder validationStartRow(int row) {
            ensureCurrentSheet().setValidationStartRow(row);
            return this;
        }

        /** 设置当前 Sheet 数据验证结束行（0-based） */
        public FastExcelPlusBuilder validationEndRow(int row) {
            ensureCurrentSheet().setValidationEndRow(row);
            return this;
        }

        /** 设置当前 Sheet 专属的表头生成器类型 */
        public FastExcelPlusBuilder sheetHeadGenerator(Class<? extends HeadGenerator> headGeneratorClass) {
            ensureCurrentSheet().setHeadGenerateClass(headGeneratorClass);
            return this;
        }

        // === 多 Sheet ===

        /** 追加一个导出 Sheet 并切换为当前活动 Sheet */
        public FastExcelPlusBuilder sheet(String sheetName, Class<?> dataClass, List<?> data) {
            return sheet(sheetName, dataClass, data, null);
        }

        /** 追加一个导出 Sheet 并通过回调定制该 Sheet 配置 */
        public FastExcelPlusBuilder sheet(String sheetName, Class<?> dataClass, List<?> data,
                                          Consumer<SheetConfig> customizer) {
            SheetConfig sheet = new SheetConfig();
            sheet.setSheetName(sheetName);
            sheet.setDataClass(dataClass);
            sheet.setData(data != null ? data : Collections.emptyList());
            if (customizer != null) {
                customizer.accept(sheet);
            }
            config.getSheets().add(sheet);
            this.currentSheet = sheet;
            return this;
        }

        /** 直接追加一个构建好的 SheetConfig 对象 */
        public FastExcelPlusBuilder sheet(SheetConfig sheetConfig) {
            Objects.requireNonNull(sheetConfig, "SheetConfig must not be null");
            config.getSheets().add(sheetConfig);
            this.currentSheet = sheetConfig;
            return this;
        }

        // === 引擎覆盖 ===

        /** 指定执行本次导出的自定义 ExcelExportEngine 实例 */
        public FastExcelPlusBuilder engine(ExcelExportEngine engine) {
            this.engine = engine;
            return this;
        }

        // === 终端方法 ===

        /** 执行导出并将生成的 Excel 写入指定输出流 */
        public void writeTo(OutputStream outputStream) {
            resolveExportEngine().export(buildExportConfig(), outputStream);
        }

        /** 执行导出并将生成的 Excel 保存至本地文件路径 */
        public void writeToFile(String filePath) throws IOException {
            resolveExportEngine().exportToFile(buildExportConfig(), filePath);
        }

        /** 执行导出并返回包含 Excel 字节数据的内存输入流（适用于直接上传 OSS/S3） */
        public InputStream asInputStream() {
            return resolveExportEngine().exportAsInputStream(buildExportConfig());
        }

        // === 内部（包内可见供 FastExcelWeb 复用） ===

        private SheetConfig ensureCurrentSheet() {
            if (currentSheet == null) {
                currentSheet = new SheetConfig();
                config.getSheets().add(currentSheet);
            }
            return currentSheet;
        }

        ExportConfig buildExportConfig() {
            for (SheetConfig sheet : config.getSheets()) {
                autoDetectDataClass(sheet);
            }
            if (config.getSheets().isEmpty()) {
                throw new io.gitee.kit.ExcelException("At least one sheet must be configured");
            }
            return config;
        }

        private void autoDetectDataClass(SheetConfig sheet) {
            if (sheet.getDataClass() == null && sheet.getData() != null && !sheet.getData().isEmpty()) {
                sheet.setDataClass(sheet.getData().get(0).getClass());
            }
        }

        ExcelExportEngine resolveExportEngine() {
            if (this.engine != null) {
                return this.engine;
            }
            return getDefaultExportEngine();
        }
    }

    // ========== 单 Sheet 导入 Builder ==========

    /**
     * 编程式单 Sheet Excel 导入链式构建器（支持全量校验读取与分批流式读取）
     *
     * @param <T> 目标行实体类型
     */
    public static class FastExcelImportBuilder<T> {

        private final ImportConfig<T> config = new ImportConfig<>();
        private final InputStream inputStream;
        private final File file;
        private final byte[] bytes;
        private ExcelImportEngine engine;

        FastExcelImportBuilder(InputStream inputStream, Class<T> dataClass) {
            this.inputStream = Objects.requireNonNull(inputStream, "InputStream must not be null");
            this.file = null;
            this.bytes = null;
            this.config.setDataClass(Objects.requireNonNull(dataClass, "dataClass must not be null"));
        }

        FastExcelImportBuilder(File file, Class<T> dataClass) {
            this.inputStream = null;
            this.file = Objects.requireNonNull(file, "File must not be null");
            this.bytes = null;
            this.config.setDataClass(Objects.requireNonNull(dataClass, "dataClass must not be null"));
        }

        FastExcelImportBuilder(byte[] bytes, Class<T> dataClass) {
            this.inputStream = null;
            this.file = null;
            this.bytes = Objects.requireNonNull(bytes, "bytes must not be null");
            this.config.setDataClass(Objects.requireNonNull(dataClass, "dataClass must not be null"));
        }

        /** 指定要读取的 Sheet 序号（0-based） */
        public FastExcelImportBuilder<T> sheetNo(int sheetNo) {
            config.setSheetNo(sheetNo);
            return this;
        }

        /** 指定要读取的 Sheet 名称 */
        public FastExcelImportBuilder<T> sheetName(String sheetName) {
            config.setSheetName(sheetName);
            return this;
        }

        /** 指定表头占用的行数 */
        public FastExcelImportBuilder<T> headRowNumber(int headRowNumber) {
            config.setHeadRowNumber(headRowNumber);
            return this;
        }

        /** 设置加密 Excel 的解密密码 */
        public FastExcelImportBuilder<T> password(String password) {
            config.setPassword(password);
            return this;
        }

        /** 设置是否跳过空行（默认 true） */
        public FastExcelImportBuilder<T> ignoreEmptyRow(boolean ignoreEmptyRow) {
            config.setIgnoreEmptyRow(ignoreEmptyRow);
            return this;
        }

        /** 设置单元格图片读取模式（AUTO / DRAWING / BASE64） */
        public FastExcelImportBuilder<T> imageReadMode(ImportExcel.ImageReadMode imageReadMode) {
            config.setImageReadMode(imageReadMode);
            return this;
        }

        /** 指定自定义行解析与校验监听器实例 */
        public FastExcelImportBuilder<T> readListener(ListAnalysisEventListener<T> listener) {
            config.setReadListener(listener);
            return this;
        }

        /** 指定自定义行解析与校验监听器类型（例如 CrossFieldValidationListener.class） */
        public FastExcelImportBuilder<T> readListener(Class<? extends ListAnalysisEventListener<?>> listenerClass) {
            config.setReadListenerClass(listenerClass);
            return this;
        }

        /** 按类型注册自定义类型转换器 Converter */
        @SafeVarargs
        public final FastExcelImportBuilder<T> converter(Class<? extends Converter>... converters) {
            config.getConverterClasses().addAll(Arrays.asList(converters));
            return this;
        }

        /** 按实例注册自定义类型转换器 Converter */
        public FastExcelImportBuilder<T> converter(Converter<?>... converters) {
            config.getConverters().addAll(Arrays.asList(converters));
            return this;
        }

        /**
         * 添加运行时动态键值映射表（配合 @ExcelMap(key = "...") 使用）
         */
        public FastExcelImportBuilder<T> mapping(String key, Map<?, String> mapping) {
            config.addMapping(key, mapping);
            return this;
        }

        /**
         * 批量添加运行时动态键值映射表
         */
        public FastExcelImportBuilder<T> mappings(Map<String, Map<?, String>> mappings) {
            if (mappings != null) {
                mappings.forEach(config::addMapping);
            }
            return this;
        }

        /** 设置导入进度回调监听器（默认每 100 行触发一次） */
        public FastExcelImportBuilder<T> progressListener(ImportProgressListener listener) {
            config.setProgressListener(listener);
            return this;
        }

        /** 设置导入进度回调监听器及回调行数间隔 */
        public FastExcelImportBuilder<T> progressListener(ImportProgressListener listener, int interval) {
            config.setProgressListener(listener);
            config.setProgressInterval(interval);
            return this;
        }

        /** 指定执行本次导入的自定义 ExcelImportEngine 实例 */
        public FastExcelImportBuilder<T> engine(ExcelImportEngine engine) {
            this.engine = engine;
            return this;
        }

        /**
         * 执行导入并返回数据列表
         */
        public List<T> doRead() {
            return doReadWithResult().getData();
        }

        /**
         * 执行导入并返回完整结果（包含数据列表和校验错误信息）
         */
        public ImportResult<T> doReadWithResult() {
            ExcelImportEngine targetEngine = this.engine != null ? this.engine : getDefaultImportEngine();
            if (inputStream != null) {
                return targetEngine.importExcel(inputStream, config);
            }
            if (bytes != null) {
                return targetEngine.importFromBytes(bytes, config);
            }
            try {
                return targetEngine.importFromFile(file, config);
            } catch (IOException e) {
                throw new io.gitee.kit.ExcelException("Failed to import Excel from file [" + file + "]: " + e.getMessage());
            }
        }

        /**
         * 分批流式导入，每读取 {@code batchSize} 条回调一次 {@code batchConsumer}，适合大文件场景
         *
         * @return 总计消费的数据行数
         */
        public long doReadBatch(int batchSize, Consumer<List<T>> batchConsumer) {
            ExcelImportEngine targetEngine = this.engine != null ? this.engine : getDefaultImportEngine();
            if (inputStream != null) {
                return targetEngine.importBatch(inputStream, config, batchSize, batchConsumer);
            }
            if (bytes != null) {
                return targetEngine.importBatchFromBytes(bytes, config, batchSize, batchConsumer);
            }
            try {
                return targetEngine.importBatchFromFile(file, config, batchSize, batchConsumer);
            } catch (IOException e) {
                throw new io.gitee.kit.ExcelException("Failed to batch import Excel from file [" + file + "]: " + e.getMessage());
            }
        }
    }

    // ========== 多 Sheet 导入 Builder ==========

    /**
     * 编程式多 Sheet 一次性解析导入构建器（单次打开工作簿按序读取多个不同结构的 Sheet）
     */
    public static class FastExcelMultiImportBuilder {

        private final InputStream inputStream;
        private final File file;
        private final byte[] bytes;
        private final List<ExcelImportEngine.SheetReadTask<?>> tasks = new ArrayList<>();
        private String password;
        private boolean ignoreEmptyRow = true;
        private ExcelImportEngine engine;

        FastExcelMultiImportBuilder(InputStream inputStream) {
            this.inputStream = Objects.requireNonNull(inputStream, "InputStream must not be null");
            this.file = null;
            this.bytes = null;
        }

        FastExcelMultiImportBuilder(File file) {
            this.inputStream = null;
            this.file = Objects.requireNonNull(file, "File must not be null");
            this.bytes = null;
        }

        FastExcelMultiImportBuilder(byte[] bytes) {
            this.inputStream = null;
            this.file = null;
            this.bytes = Objects.requireNonNull(bytes, "bytes must not be null");
        }

        /** 设置加密工作簿的解密密码 */
        public FastExcelMultiImportBuilder password(String password) {
            this.password = password;
            return this;
        }

        /** 设置是否忽略空行（默认 true） */
        public FastExcelMultiImportBuilder ignoreEmptyRow(boolean ignoreEmptyRow) {
            this.ignoreEmptyRow = ignoreEmptyRow;
            return this;
        }

        /** 按 Sheet 序号（0-based）注册一个 Sheet 读取任务及结果消费回调 */
        public <T> FastExcelMultiImportBuilder sheet(int sheetNo, Class<T> dataClass,
                                                     Consumer<ImportResult<T>> consumer) {
            ImportConfig<T> cfg = new ImportConfig<T>()
                    .setSheetNo(sheetNo)
                    .setDataClass(dataClass);
            return sheet(cfg, consumer);
        }

        /** 按 Sheet 名称注册一个 Sheet 读取任务及结果消费回调 */
        public <T> FastExcelMultiImportBuilder sheet(String sheetName, Class<T> dataClass,
                                                     Consumer<ImportResult<T>> consumer) {
            ImportConfig<T> cfg = new ImportConfig<T>()
                    .setSheetName(sheetName)
                    .setDataClass(dataClass);
            return sheet(cfg, consumer);
        }

        /** 使用完整自定义 ImportConfig 注册一个 Sheet 读取任务及结果消费回调 */
        public <T> FastExcelMultiImportBuilder sheet(ImportConfig<T> sheetConfig,
                                                     Consumer<ImportResult<T>> consumer) {
            tasks.add(new ExcelImportEngine.SheetReadTask<>(sheetConfig, consumer));
            return this;
        }

        /** 指定执行本次多 Sheet 导入的自定义 ExcelImportEngine 实例 */
        public FastExcelMultiImportBuilder engine(ExcelImportEngine engine) {
            this.engine = engine;
            return this;
        }

        /**
         * 执行多 Sheet 导入，按添加顺序逐个回调每个 Sheet 的解析结果
         */
        public void doRead() {
            ExcelImportEngine targetEngine = this.engine != null ? this.engine : getDefaultImportEngine();
            if (inputStream != null) {
                targetEngine.importMultiSheet(inputStream, tasks, password, ignoreEmptyRow);
                return;
            }
            if (bytes != null) {
                targetEngine.importMultiSheetFromBytes(bytes, tasks, password, ignoreEmptyRow);
                return;
            }
            try {
                targetEngine.importMultiSheetFromFile(file, tasks, password, ignoreEmptyRow);
            } catch (IOException e) {
                throw new io.gitee.kit.ExcelException("Failed to import multi-sheet Excel from file [" + file + "]: " + e.getMessage());
            }
        }
    }
}
