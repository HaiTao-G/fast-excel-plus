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

        public FastExcelPlusBuilder fileName(String fileName) {
            config.setFileName(fileName);
            return this;
        }

        public FastExcelPlusBuilder suffix(ExcelTypeEnum suffix) {
            config.setSuffix(suffix);
            return this;
        }

        public FastExcelPlusBuilder password(String password) {
            config.setPassword(password);
            return this;
        }

        public FastExcelPlusBuilder inMemory(boolean inMemory) {
            config.setInMemory(inMemory);
            return this;
        }

        public FastExcelPlusBuilder autoCloseStream(boolean autoCloseStream) {
            config.setAutoCloseStream(autoCloseStream);
            return this;
        }

        public FastExcelPlusBuilder template(String template) {
            config.setTemplate(template);
            return this;
        }

        public FastExcelPlusBuilder templatePath(String templatePath) {
            config.setTemplatePath(templatePath);
            return this;
        }

        public FastExcelPlusBuilder include(String... fields) {
            config.getIncludeFields().addAll(Arrays.asList(fields));
            return this;
        }

        public FastExcelPlusBuilder exclude(String... fields) {
            config.getExcludeFields().addAll(Arrays.asList(fields));
            return this;
        }

        public FastExcelPlusBuilder onlyExcelProperty(boolean onlyExcelProperty) {
            config.setOnlyExcelProperty(onlyExcelProperty);
            return this;
        }

        public FastExcelPlusBuilder autoMerge(boolean autoMerge) {
            config.setAutoMerge(autoMerge);
            return this;
        }

        public FastExcelPlusBuilder fill(boolean fill) {
            config.setFill(fill);
            return this;
        }

        public FastExcelPlusBuilder i18nHeader(boolean i18nHeader) {
            config.setI18nHeader(i18nHeader);
            return this;
        }

        public FastExcelPlusBuilder headGenerator(Class<? extends HeadGenerator> headGeneratorClass) {
            config.setHeadGeneratorClass(headGeneratorClass);
            return this;
        }

        @SafeVarargs
        public final FastExcelPlusBuilder writeHandler(Class<? extends WriteHandler>... handlers) {
            config.getWriteHandlerClasses().addAll(Arrays.asList(handlers));
            return this;
        }

        public FastExcelPlusBuilder writeHandler(WriteHandler... handlers) {
            config.getWriteHandlers().addAll(Arrays.asList(handlers));
            return this;
        }

        @SafeVarargs
        public final FastExcelPlusBuilder converter(Class<? extends Converter>... converters) {
            config.getConverterClasses().addAll(Arrays.asList(converters));
            return this;
        }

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

        public FastExcelPlusBuilder progressListener(ExportProgressListener listener) {
            config.setProgressListener(listener);
            return this;
        }

        public FastExcelPlusBuilder progressListener(ExportProgressListener listener, int interval) {
            config.setProgressListener(listener);
            config.setProgressInterval(interval);
            return this;
        }

        public FastExcelPlusBuilder watermark(WatermarkConfig watermark) {
            config.setWatermark(watermark);
            return this;
        }

        public FastExcelPlusBuilder chart(ChartConfig chart) {
            config.getCharts().add(chart);
            return this;
        }

        // === 当前 Sheet 快捷配置（作用于 export(data) 或最近一次 .sheet(...) 添加的 Sheet） ===

        public FastExcelPlusBuilder sheetName(String sheetName) {
            ensureCurrentSheet().setSheetName(sheetName);
            return this;
        }

        public FastExcelPlusBuilder sheetNo(int sheetNo) {
            ensureCurrentSheet().setSheetNo(sheetNo);
            return this;
        }

        public FastExcelPlusBuilder dataClass(Class<?> dataClass) {
            ensureCurrentSheet().setDataClass(dataClass);
            return this;
        }

        public FastExcelPlusBuilder sheetIncludes(String... fields) {
            ensureCurrentSheet().getIncludes().addAll(Arrays.asList(fields));
            return this;
        }

        public FastExcelPlusBuilder sheetExcludes(String... fields) {
            ensureCurrentSheet().getExcludes().addAll(Arrays.asList(fields));
            return this;
        }

        public FastExcelPlusBuilder sheetOnlyExcelProperty(boolean onlyExcelProperty) {
            ensureCurrentSheet().setOnlyExcelProperty(onlyExcelProperty);
            return this;
        }

        public FastExcelPlusBuilder sheetAutoMerge(boolean autoMerge) {
            ensureCurrentSheet().setAutoMerge(autoMerge);
            return this;
        }

        public FastExcelPlusBuilder validationStartRow(int row) {
            ensureCurrentSheet().setValidationStartRow(row);
            return this;
        }

        public FastExcelPlusBuilder validationEndRow(int row) {
            ensureCurrentSheet().setValidationEndRow(row);
            return this;
        }

        public FastExcelPlusBuilder sheetHeadGenerator(Class<? extends HeadGenerator> headGeneratorClass) {
            ensureCurrentSheet().setHeadGenerateClass(headGeneratorClass);
            return this;
        }

        // === 多 Sheet ===

        public FastExcelPlusBuilder sheet(String sheetName, Class<?> dataClass, List<?> data) {
            return sheet(sheetName, dataClass, data, null);
        }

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

        public FastExcelPlusBuilder sheet(SheetConfig sheetConfig) {
            Objects.requireNonNull(sheetConfig, "SheetConfig must not be null");
            config.getSheets().add(sheetConfig);
            this.currentSheet = sheetConfig;
            return this;
        }

        // === 引擎覆盖 ===

        public FastExcelPlusBuilder engine(ExcelExportEngine engine) {
            this.engine = engine;
            return this;
        }

        // === 终端方法 ===

        public void writeTo(OutputStream outputStream) {
            resolveExportEngine().export(buildExportConfig(), outputStream);
        }

        public void writeToFile(String filePath) throws IOException {
            resolveExportEngine().exportToFile(buildExportConfig(), filePath);
        }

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

        public FastExcelImportBuilder<T> sheetNo(int sheetNo) {
            config.setSheetNo(sheetNo);
            return this;
        }

        public FastExcelImportBuilder<T> sheetName(String sheetName) {
            config.setSheetName(sheetName);
            return this;
        }

        public FastExcelImportBuilder<T> headRowNumber(int headRowNumber) {
            config.setHeadRowNumber(headRowNumber);
            return this;
        }

        public FastExcelImportBuilder<T> password(String password) {
            config.setPassword(password);
            return this;
        }

        public FastExcelImportBuilder<T> ignoreEmptyRow(boolean ignoreEmptyRow) {
            config.setIgnoreEmptyRow(ignoreEmptyRow);
            return this;
        }

        public FastExcelImportBuilder<T> imageReadMode(ImportExcel.ImageReadMode imageReadMode) {
            config.setImageReadMode(imageReadMode);
            return this;
        }

        public FastExcelImportBuilder<T> readListener(ListAnalysisEventListener<T> listener) {
            config.setReadListener(listener);
            return this;
        }

        public FastExcelImportBuilder<T> readListener(Class<? extends ListAnalysisEventListener<?>> listenerClass) {
            config.setReadListenerClass(listenerClass);
            return this;
        }

        @SafeVarargs
        public final FastExcelImportBuilder<T> converter(Class<? extends Converter>... converters) {
            config.getConverterClasses().addAll(Arrays.asList(converters));
            return this;
        }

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

        public FastExcelImportBuilder<T> progressListener(ImportProgressListener listener) {
            config.setProgressListener(listener);
            return this;
        }

        public FastExcelImportBuilder<T> progressListener(ImportProgressListener listener, int interval) {
            config.setProgressListener(listener);
            config.setProgressInterval(interval);
            return this;
        }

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

        public FastExcelMultiImportBuilder password(String password) {
            this.password = password;
            return this;
        }

        public FastExcelMultiImportBuilder ignoreEmptyRow(boolean ignoreEmptyRow) {
            this.ignoreEmptyRow = ignoreEmptyRow;
            return this;
        }

        public <T> FastExcelMultiImportBuilder sheet(int sheetNo, Class<T> dataClass,
                                                     Consumer<ImportResult<T>> consumer) {
            ImportConfig<T> cfg = new ImportConfig<T>()
                    .setSheetNo(sheetNo)
                    .setDataClass(dataClass);
            return sheet(cfg, consumer);
        }

        public <T> FastExcelMultiImportBuilder sheet(String sheetName, Class<T> dataClass,
                                                     Consumer<ImportResult<T>> consumer) {
            ImportConfig<T> cfg = new ImportConfig<T>()
                    .setSheetName(sheetName)
                    .setDataClass(dataClass);
            return sheet(cfg, consumer);
        }

        public <T> FastExcelMultiImportBuilder sheet(ImportConfig<T> sheetConfig,
                                                     Consumer<ImportResult<T>> consumer) {
            tasks.add(new ExcelImportEngine.SheetReadTask<>(sheetConfig, consumer));
            return this;
        }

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
