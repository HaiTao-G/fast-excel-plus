package io.gitee.programmatic;

import cn.idev.excel.ExcelReader;
import cn.idev.excel.FastExcel;
import cn.idev.excel.context.AnalysisContext;
import cn.idev.excel.converters.Converter;
import cn.idev.excel.event.AnalysisEventListener;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.read.builder.ExcelReaderBuilder;
import cn.idev.excel.read.builder.ExcelReaderSheetBuilder;
import cn.idev.excel.read.metadata.ReadSheet;
import io.gitee.annotation.ExcelImage;
import io.gitee.annotation.FlattenList;
import io.gitee.annotation.ImportExcel;
import io.gitee.annotation.NestedProperty;
import io.gitee.convert.ImageBytesConverter;
import io.gitee.convert.LocalDateStringConverter;
import io.gitee.convert.LocalDateTimeStringConverter;
import io.gitee.convert.NestedObjectConverter;
import io.gitee.handle.HybridImageReadListener;
import io.gitee.handle.ListAnalysisEventListener;
import io.gitee.handle.SimpleImageReadListener;
import io.gitee.listener.FlattenListReadListener;
import io.gitee.listener.ImportProgressListener;
import io.gitee.listener.ProgressReadListener;
import io.gitee.mapping.ExcelMappingContext;
import io.gitee.mapping.MappingConverterRegistrar;
import io.gitee.util.ExcelColumnIndexResolver;
import io.gitee.vo.ErrorMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.util.StringUtils;

import java.io.*;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.Consumer;

/**
 * Excel 编程式导入核心引擎
 * <p>
 * 不依赖 Spring MVC 和 Servlet API，支持：
 * <ul>
 *     <li>普通实体读取与 JSR-303 校验（返回数据与错误信息）</li>
 *     <li>加密 Excel 密码读取</li>
 *     <li>大文件分批流式消费（避免全量加载 OOM）</li>
 *     <li>多 Sheet 一次解析读取</li>
 *     <li>图片混合读取（DRAWING / BASE64 / AUTO）</li>
 *     <li>@FlattenList 多行聚合读取</li>
 *     <li>@NestedProperty 嵌套对象读取</li>
 *     <li>导入进度回调</li>
 * </ul>
 * </p>
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
@Slf4j
public class ExcelImportEngine {

    private final List<Converter<?>> customConverters;

    /**
     * 使用全局自定义转换器列表构造导入引擎
     */
    public ExcelImportEngine(List<Converter<?>> customConverters) {
        this.customConverters = customConverters != null ? customConverters : Collections.emptyList();
    }

    /**
     * 构造无额外自定义转换器的默认导入引擎（适用于非 Spring 纯 Java 环境）
     */
    public ExcelImportEngine() {
        this(Collections.emptyList());
    }

    // ========== 单 Sheet 导入 ==========

    /**
     * 从 InputStream 导入 Excel
     */
    public <T> ImportResult<T> importExcel(InputStream inputStream, ImportConfig<T> config) {
        Objects.requireNonNull(inputStream, "InputStream must not be null");
        Objects.requireNonNull(config, "ImportConfig must not be null");
        Objects.requireNonNull(config.getDataClass(), "dataClass must not be null");

        Class<T> dataClass = config.getDataClass();
        boolean needsImage = hasAnnotationOnFields(dataClass, ExcelImage.class);
        boolean needsFlattenList = hasAnnotationOnFields(dataClass, FlattenList.class);
        boolean needsNestedProperty = hasAnnotationOnFields(dataClass, NestedProperty.class);

        // 1. @FlattenList 聚合读取路径
        if (needsFlattenList) {
            return readWithFlattenList(inputStream, config);
        }

        // 2. 确定监听器与输入流（Drawing/AUTO 图片模式需预读字节数组供 POI 提取图片）
        InputStream actualStream = inputStream;
        byte[] excelBytes = null;
        if (config.getReadListener() == null && needsImage
                && config.getImageReadMode() != ImportExcel.ImageReadMode.BASE64) {
            excelBytes = toByteArray(inputStream);
            actualStream = new ByteArrayInputStream(excelBytes);
        }
        ListAnalysisEventListener<?> listener = resolveReadListener(config, needsImage, excelBytes);

        // 4. 构建 ExcelReaderBuilder 并执行读取
        ExcelMappingContext.pushScope(config.getMappings());
        try {
            List<Converter<?>> allConverters = collectAllReadConverters(config);
            ExcelReaderBuilder readerBuilder = createReaderBuilder(
                    actualStream, dataClass, listener, config, needsImage, needsNestedProperty, allConverters);
            ExcelReaderSheetBuilder sheetBuilder = buildSheetBuilder(readerBuilder, config);
            MappingConverterRegistrar.registerForReadSheet(sheetBuilder, dataClass, allConverters);
            sheetBuilder.doRead();

            @SuppressWarnings("unchecked")
            List<T> dataList = (List<T>) listener.getList();
            return new ImportResult<>(dataList, listener.getErrors());
        } finally {
            ExcelMappingContext.popScope();
        }
    }

    /**
     * 从本地文件路径导入 Excel
     */
    public <T> ImportResult<T> importFromFile(String filePath, ImportConfig<T> config) throws IOException {
        return importFromFile(new File(filePath), config);
    }

    /**
     * 从本地文件导入 Excel
     */
    public <T> ImportResult<T> importFromFile(File file, ImportConfig<T> config) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            return importExcel(fis, config);
        }
    }

    /**
     * 从字节数组导入 Excel
     */
    public <T> ImportResult<T> importFromBytes(byte[] bytes, ImportConfig<T> config) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        return importExcel(new ByteArrayInputStream(bytes), config);
    }

    // ========== 大文件分批流式导入 ==========

    /**
     * 分批流式导入 Excel，每读取 {@code batchSize} 条回调一次 {@code batchConsumer}，不在内存中堆积全量数据
     *
     * @return 总计消费的数据行数
     */
    public <T> long importBatch(InputStream inputStream, ImportConfig<T> config,
                                int batchSize, Consumer<List<T>> batchConsumer) {
        Objects.requireNonNull(inputStream, "InputStream must not be null");
        Objects.requireNonNull(config, "ImportConfig must not be null");
        Objects.requireNonNull(config.getDataClass(), "dataClass must not be null");
        Objects.requireNonNull(batchConsumer, "batchConsumer must not be null");
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize must be positive: " + batchSize);
        }

        Class<T> dataClass = config.getDataClass();
        BatchReadListener<T> batchListener = new BatchReadListener<>(batchSize, batchConsumer);
        AnalysisEventListener<T> activeListener = config.getProgressListener() != null
                ? new ProgressReadListener<>(config.getProgressListener(), batchListener, config.getProgressInterval())
                : batchListener;

        ExcelMappingContext.pushScope(config.getMappings());
        try {
            List<Converter<?>> allConverters = collectAllReadConverters(config);
            ExcelReaderBuilder readerBuilder = createReaderBuilder(
                    inputStream, dataClass, activeListener, config,
                    hasAnnotationOnFields(dataClass, ExcelImage.class),
                    hasAnnotationOnFields(dataClass, NestedProperty.class),
                    allConverters);
            ExcelReaderSheetBuilder sheetBuilder = buildSheetBuilder(readerBuilder, config);
            MappingConverterRegistrar.registerForReadSheet(sheetBuilder, dataClass, allConverters);
            sheetBuilder.doRead();
            return batchListener.getTotalCount();
        } finally {
            ExcelMappingContext.popScope();
        }
    }

    /**
     * 从本地文件分批流式导入 Excel
     */
    public <T> long importBatchFromFile(File file, ImportConfig<T> config,
                                        int batchSize, Consumer<List<T>> batchConsumer) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            return importBatch(fis, config, batchSize, batchConsumer);
        }
    }

    /**
     * 从字节数组分批流式导入 Excel
     */
    public <T> long importBatchFromBytes(byte[] bytes, ImportConfig<T> config,
                                         int batchSize, Consumer<List<T>> batchConsumer) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        return importBatch(new ByteArrayInputStream(bytes), config, batchSize, batchConsumer);
    }

    // ========== 多 Sheet 导入 ==========

    /**
     * 多 Sheet 一次解析导入
     */
    public void importMultiSheet(InputStream inputStream, List<SheetReadTask<?>> tasks, String password) {
        importMultiSheet(inputStream, tasks, password, true);
    }

    /**
     * 多 Sheet 一次解析导入
     */
    public void importMultiSheet(InputStream inputStream, List<SheetReadTask<?>> tasks,
                                 String password, boolean ignoreEmptyRow) {
        Objects.requireNonNull(inputStream, "InputStream must not be null");
        if (tasks == null || tasks.isEmpty()) {
            throw new io.gitee.kit.ExcelException("At least one sheet must be configured for multi-sheet import");
        }

        boolean anyNeedsDrawingImage = tasks.stream().anyMatch(task -> {
            ImportConfig<?> cfg = task.getConfig();
            return !hasAnnotationOnFields(cfg.getDataClass(), FlattenList.class)
                    && cfg.getReadListener() == null
                    && hasAnnotationOnFields(cfg.getDataClass(), ExcelImage.class)
                    && cfg.getImageReadMode() != ImportExcel.ImageReadMode.BASE64;
        });

        byte[] excelBytes = null;
        InputStream actualStream = inputStream;
        if (anyNeedsDrawingImage) {
            excelBytes = toByteArray(inputStream);
            actualStream = new ByteArrayInputStream(excelBytes);
        }

        ExcelReaderBuilder readerBuilder = FastExcel.read(actualStream)
                .registerConverter(LocalDateStringConverter.INSTANCE)
                .registerConverter(LocalDateTimeStringConverter.INSTANCE)
                .ignoreEmptyRow(ignoreEmptyRow);
        if (StringUtils.hasText(password)) {
            readerBuilder.password(password);
        }
        for (Converter<?> converter : customConverters) {
            readerBuilder.registerConverter(converter);
        }

        ExcelReader excelReader = readerBuilder.build();
        try {
            for (SheetReadTask<?> task : tasks) {
                executeSheetTask(excelReader, task, excelBytes);
            }
        } finally {
            excelReader.finish();
        }
    }

    /**
     * 从本地文件执行多 Sheet 导入
     */
    public void importMultiSheetFromFile(File file, List<SheetReadTask<?>> tasks, String password) throws IOException {
        importMultiSheetFromFile(file, tasks, password, true);
    }

    /**
     * 从本地文件执行多 Sheet 导入
     */
    public void importMultiSheetFromFile(File file, List<SheetReadTask<?>> tasks,
                                         String password, boolean ignoreEmptyRow) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            importMultiSheet(fis, tasks, password, ignoreEmptyRow);
        }
    }

    /**
     * 从字节数组执行多 Sheet 导入
     */
    public void importMultiSheetFromBytes(byte[] bytes, List<SheetReadTask<?>> tasks, String password) {
        importMultiSheetFromBytes(bytes, tasks, password, true);
    }

    /**
     * 从字节数组执行多 Sheet 导入
     */
    public void importMultiSheetFromBytes(byte[] bytes, List<SheetReadTask<?>> tasks,
                                          String password, boolean ignoreEmptyRow) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        importMultiSheet(new ByteArrayInputStream(bytes), tasks, password, ignoreEmptyRow);
    }

    @SuppressWarnings("unchecked")
    private <T> void executeSheetTask(ExcelReader excelReader, SheetReadTask<T> task, byte[] excelBytes) {
        ImportConfig<T> config = task.getConfig();
        Class<T> dataClass = config.getDataClass();
        boolean needsFlattenList = hasAnnotationOnFields(dataClass, FlattenList.class);
        boolean needsImage = hasAnnotationOnFields(dataClass, ExcelImage.class);
        boolean needsNestedProperty = hasAnnotationOnFields(dataClass, NestedProperty.class);

        ExcelReaderSheetBuilder sheetBuilder = (config.getSheetNo() != null || config.getSheetName() != null)
                ? FastExcel.readSheet(config.getSheetNo(), config.getSheetName())
                : FastExcel.readSheet();
        if (config.getHeadRowNumber() != null) {
            sheetBuilder.headRowNumber(config.getHeadRowNumber());
        }
        List<Converter<?>> allSheetConverters = collectAllReadConverters(config);
        registerSheetConverters(sheetBuilder, config);
        MappingConverterRegistrar.registerForReadSheet(sheetBuilder, dataClass, allSheetConverters);

        ExcelMappingContext.pushScope(config.getMappings());
        ImportResult<T> result;
        try {
            if (needsFlattenList) {
                FlattenListReadListener<T> flattenListener = new FlattenListReadListener<>(dataClass);
                FlattenListReadListener<T> activeListener = config.getProgressListener() != null
                        ? new FlattenListProgressWrapper<>(config.getProgressListener(), flattenListener,
                        config.getProgressInterval(), dataClass)
                        : flattenListener;
                ReadSheet readSheet = sheetBuilder.registerReadListener(activeListener).build();
                excelReader.read(readSheet);
                result = new ImportResult<>(activeListener.getResult(), Collections.emptyList());
            } else {
                ListAnalysisEventListener<?> listener = resolveReadListener(config, needsImage, excelBytes);
                sheetBuilder.head(dataClass).registerReadListener(listener);
                if (needsImage) {
                    sheetBuilder.registerConverter(new ImageBytesConverter());
                }
                if (needsNestedProperty) {
                    sheetBuilder.registerConverter(new NestedObjectConverter());
                }
                excelReader.read(sheetBuilder.build());
                result = new ImportResult<>((List<T>) listener.getList(), listener.getErrors());
            }
        } finally {
            ExcelMappingContext.popScope();
        }

        if (task.getConsumer() != null) {
            task.getConsumer().accept(result);
        }
    }

    // ========== 内部辅助方法 ==========

    private <T> ImportResult<T> readWithFlattenList(InputStream inputStream, ImportConfig<T> config) {
        FlattenListReadListener<T> flattenListener = new FlattenListReadListener<>(config.getDataClass());
        FlattenListReadListener<T> activeListener = config.getProgressListener() != null
                ? new FlattenListProgressWrapper<>(config.getProgressListener(), flattenListener,
                config.getProgressInterval(), config.getDataClass())
                : flattenListener;

        ExcelMappingContext.pushScope(config.getMappings());
        try {
            ExcelReaderBuilder readerBuilder = createReaderBuilder(
                    inputStream, null, activeListener, config, false, false, collectAllReadConverters(config));
            buildSheetBuilder(readerBuilder, config).doRead();
            return new ImportResult<>(activeListener.getResult(), Collections.emptyList());
        } finally {
            ExcelMappingContext.popScope();
        }
    }

    private ExcelReaderBuilder createReaderBuilder(InputStream inputStream,
                                                   Class<?> headClass,
                                                   AnalysisEventListener<?> listener,
                                                   ImportConfig<?> config,
                                                   boolean needsImage,
                                                   boolean needsNestedProperty,
                                                   List<Converter<?>> allConverters) {
        ExcelReaderBuilder readerBuilder = (headClass != null
                ? FastExcel.read(inputStream, headClass, listener)
                : FastExcel.read(inputStream, listener))
                .ignoreEmptyRow(config.isIgnoreEmptyRow());

        if (StringUtils.hasText(config.getPassword())) {
            readerBuilder.password(config.getPassword());
        }
        if (needsImage) {
            readerBuilder.registerConverter(new ImageBytesConverter());
        }
        if (needsNestedProperty) {
            readerBuilder.registerConverter(new NestedObjectConverter());
        }
        for (Converter<?> converter : allConverters) {
            readerBuilder.registerConverter(converter);
        }
        return readerBuilder;
    }

    private List<Converter<?>> collectAllReadConverters(ImportConfig<?> config) {
        List<Converter<?>> list = new ArrayList<>();
        list.add(LocalDateStringConverter.INSTANCE);
        list.add(LocalDateTimeStringConverter.INSTANCE);
        for (Converter<?> converter : customConverters) {
            if (converter != null) {
                list.add(converter);
            }
        }
        for (Class<? extends Converter> clazz : config.getConverterClasses()) {
            list.add(BeanUtils.instantiateClass(clazz));
        }
        for (Converter<?> converter : config.getConverters()) {
            if (converter != null) {
                list.add(converter);
            }
        }
        return list;
    }

    private void registerSheetConverters(ExcelReaderSheetBuilder sheetBuilder, ImportConfig<?> config) {
        for (Class<? extends Converter> clazz : config.getConverterClasses()) {
            sheetBuilder.registerConverter(BeanUtils.instantiateClass(clazz));
        }
        for (Converter<?> converter : config.getConverters()) {
            if (converter != null) {
                sheetBuilder.registerConverter(converter);
            }
        }
    }

    private ExcelReaderSheetBuilder buildSheetBuilder(ExcelReaderBuilder readerBuilder, ImportConfig<?> config) {
        ExcelReaderSheetBuilder sheetBuilder;
        if (config.getSheetNo() != null || config.getSheetName() != null) {
            sheetBuilder = readerBuilder.sheet(config.getSheetNo(), config.getSheetName());
        } else {
            sheetBuilder = readerBuilder.sheet();
        }
        if (config.getHeadRowNumber() != null) {
            sheetBuilder.headRowNumber(config.getHeadRowNumber());
        }
        return sheetBuilder;
    }

    private byte[] toByteArray(InputStream inputStream) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int len;
            while ((len = inputStream.read(buffer)) != -1) {
                baos.write(buffer, 0, len);
            }
            return baos.toByteArray();
        } catch (IOException e) {
            throw new io.gitee.kit.ExcelException("Failed to read Excel InputStream: " + e.getMessage(), e);
        }
    }

    private ListAnalysisEventListener<?> resolveReadListener(ImportConfig<?> config,
                                                             boolean needsImage,
                                                             byte[] excelBytes) {
        ListAnalysisEventListener<?> listener = config.getReadListener();
        if (listener == null) {
            if (needsImage) {
                ImportExcel.ImageReadMode mode = config.getImageReadMode() != null
                        ? config.getImageReadMode() : ImportExcel.ImageReadMode.AUTO;
                listener = mode == ImportExcel.ImageReadMode.BASE64
                        ? new SimpleImageReadListener()
                        : new HybridImageReadListener(excelBytes);
            } else {
                listener = BeanUtils.instantiateClass(config.getReadListenerClass());
            }
        }
        if (config.getProgressListener() != null) {
            listener = wrapWithProgress(listener, config.getProgressListener(), config.getProgressInterval());
        }
        return listener;
    }

    /**
     * 检查类及其父类字段上是否存在指定注解
     */
    private boolean hasAnnotationOnFields(Class<?> dataClass, Class<? extends Annotation> annotationType) {
        for (Field field : ExcelColumnIndexResolver.collectFieldsSuperFirst(dataClass)) {
            if (field.isAnnotationPresent(annotationType)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ListAnalysisEventListener<?> wrapWithProgress(ListAnalysisEventListener<?> delegate,
                                                          ImportProgressListener progressListener,
                                                          int interval) {
        return new ProgressReadListenerWrapper(progressListener, delegate, interval);
    }

    /**
     * 多 Sheet 读取任务描述符（封装单个目标 Sheet 的读取配置与结果消费回调）
     */
    public static class SheetReadTask<T> {
        private final ImportConfig<T> config;
        private final Consumer<ImportResult<T>> consumer;

        /**
         * 构造单个 Sheet 的读取任务
         *
         * @param config   当前 Sheet 导入配置（必须指定 dataClass）
         * @param consumer 当前 Sheet 读取完成后的结果回调
         */
        public SheetReadTask(ImportConfig<T> config, Consumer<ImportResult<T>> consumer) {
            this.config = Objects.requireNonNull(config, "ImportConfig must not be null");
            Objects.requireNonNull(config.getDataClass(), "dataClass must not be null");
            this.consumer = consumer;
        }

        /**
         * 获取当前 Sheet 的导入配置
         */
        public ImportConfig<T> getConfig() {
            return config;
        }

        /**
         * 获取当前 Sheet 解析结果的消费回调
         */
        public Consumer<ImportResult<T>> getConsumer() {
            return consumer;
        }
    }

    private static class BatchReadListener<T> extends AnalysisEventListener<T> {
        private final int batchSize;
        private final Consumer<List<T>> batchConsumer;
        private List<T> buffer;
        private long totalCount = 0;

        BatchReadListener(int batchSize, Consumer<List<T>> batchConsumer) {
            this.batchSize = batchSize;
            this.batchConsumer = batchConsumer;
            this.buffer = new ArrayList<>(Math.min(batchSize, 1024));
        }

        @Override
        public void invoke(T data, AnalysisContext context) {
            buffer.add(data);
            totalCount++;
            if (buffer.size() >= batchSize) {
                flush();
            }
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
            if (!buffer.isEmpty()) {
                flush();
            }
        }

        private void flush() {
            List<T> batch = this.buffer;
            this.buffer = new ArrayList<>(Math.min(batchSize, 1024));
            batchConsumer.accept(batch);
        }

        long getTotalCount() {
            return totalCount;
        }
    }

    private static class ProgressReadListenerWrapper<T> extends ListAnalysisEventListener<T> {
        private final ProgressReadListener<T> progressListener;
        private final ListAnalysisEventListener<T> delegate;

        ProgressReadListenerWrapper(ImportProgressListener progressListener,
                                    ListAnalysisEventListener<T> delegate,
                                    int interval) {
            this.progressListener = new ProgressReadListener<>(progressListener, delegate, interval);
            this.delegate = delegate;
        }

        @Override
        public void invoke(T data, AnalysisContext context) {
            progressListener.invoke(data, context);
        }

        @Override
        public void invokeHead(Map<Integer, ReadCellData<?>> headMap, AnalysisContext context) {
            progressListener.invokeHead(headMap, context);
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
            progressListener.doAfterAllAnalysed(context);
        }

        @Override
        public void onException(Exception exception, AnalysisContext context) throws Exception {
            progressListener.onException(exception, context);
        }

        @Override
        public boolean hasNext(AnalysisContext context) {
            return progressListener.hasNext(context);
        }

        @Override
        public List<T> getList() {
            return delegate.getList();
        }

        @Override
        public List<ErrorMessage> getErrors() {
            return delegate.getErrors();
        }
    }

    /**
     * FlattenList 进度监听包装器
     * <p>
     * 注意：{@link ProgressReadListener} 内部已自动将 invokeHead / invoke / doAfterAllAnalysed / onException / hasNext
     * 转发给 {@code delegate}，此处不得再次直接调用 {@code delegate}，否则会导致每行被重复聚合、末条对象重复输出。
     * </p>
     */
    private static class FlattenListProgressWrapper<T> extends FlattenListReadListener<T> {
        private final ProgressReadListener<Map<Integer, String>> progressListener;
        private final FlattenListReadListener<T> delegate;

        FlattenListProgressWrapper(ImportProgressListener progressListener,
                                   FlattenListReadListener<T> delegate,
                                   int interval,
                                   Class<T> targetClass) {
            super(targetClass);
            this.progressListener = new ProgressReadListener<>(progressListener, delegate, interval);
            this.delegate = delegate;
        }

        @Override
        public void invokeHead(Map<Integer, ReadCellData<?>> headMap, AnalysisContext context) {
            progressListener.invokeHead(headMap, context);
        }

        @Override
        public void invoke(Map<Integer, String> data, AnalysisContext context) {
            progressListener.invoke(data, context);
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
            progressListener.doAfterAllAnalysed(context);
        }

        @Override
        public void onException(Exception exception, AnalysisContext context) throws Exception {
            progressListener.onException(exception, context);
        }

        @Override
        public boolean hasNext(AnalysisContext context) {
            return progressListener.hasNext(context);
        }

        @Override
        public List<T> getResult() {
            return delegate.getResult();
        }
    }
}
