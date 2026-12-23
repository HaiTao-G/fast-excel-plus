package io.gitee.programmatic;

import cn.idev.excel.FastExcel;
import cn.idev.excel.context.AnalysisContext;
import cn.idev.excel.converters.Converter;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.read.builder.ExcelReaderBuilder;
import cn.idev.excel.read.builder.ExcelReaderSheetBuilder;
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
import io.gitee.vo.ErrorMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;

import java.io.*;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.*;

/**
 * Excel 编程式导入核心引擎
 * <p>
 * 不依赖 Spring MVC 和 Servlet API，支持：
 * <ul>
 *     <li>普通实体读取与 JSR-303 校验（返回数据与错误信息）</li>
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

    public ExcelImportEngine(List<Converter<?>> customConverters) {
        this.customConverters = customConverters != null ? customConverters : Collections.emptyList();
    }

    public ExcelImportEngine() {
        this(Collections.emptyList());
    }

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
        ListAnalysisEventListener<?> listener = config.getReadListener();

        if (listener == null) {
            if (needsImage) {
                ImportExcel.ImageReadMode mode = config.getImageReadMode() != null
                        ? config.getImageReadMode() : ImportExcel.ImageReadMode.AUTO;
                if (mode == ImportExcel.ImageReadMode.BASE64) {
                    listener = new SimpleImageReadListener();
                } else {
                    byte[] excelBytes = toByteArray(inputStream);
                    actualStream = new ByteArrayInputStream(excelBytes);
                    listener = new HybridImageReadListener(excelBytes);
                }
            } else {
                listener = BeanUtils.instantiateClass(config.getReadListenerClass());
            }
        }

        // 3. 包装导入进度监听
        if (config.getProgressListener() != null) {
            listener = wrapWithProgress(listener, config.getProgressListener(), config.getProgressInterval());
        }

        // 4. 构建 ExcelReaderBuilder 并执行读取
        ExcelReaderBuilder readerBuilder = FastExcel.read(actualStream, dataClass, listener)
                .registerConverter(LocalDateStringConverter.INSTANCE)
                .registerConverter(LocalDateTimeStringConverter.INSTANCE)
                .ignoreEmptyRow(config.isIgnoreEmptyRow());

        if (needsImage) {
            readerBuilder.registerConverter(new ImageBytesConverter());
        }
        if (needsNestedProperty) {
            readerBuilder.registerConverter(new NestedObjectConverter());
        }
        registerConverters(readerBuilder, config);

        buildSheetBuilder(readerBuilder, config).doRead();

        @SuppressWarnings("unchecked")
        List<T> dataList = (List<T>) listener.getList();
        return new ImportResult<>(dataList, listener.getErrors());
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

    // ========== 内部辅助方法 ==========

    private <T> ImportResult<T> readWithFlattenList(InputStream inputStream, ImportConfig<T> config) {
        FlattenListReadListener<T> flattenListener = new FlattenListReadListener<>(config.getDataClass());
        FlattenListReadListener<T> activeListener = config.getProgressListener() != null
                ? new FlattenListProgressWrapper<>(config.getProgressListener(), flattenListener,
                config.getProgressInterval(), config.getDataClass())
                : flattenListener;

        ExcelReaderBuilder readerBuilder = FastExcel.read(inputStream, activeListener)
                .registerConverter(LocalDateStringConverter.INSTANCE)
                .registerConverter(LocalDateTimeStringConverter.INSTANCE)
                .ignoreEmptyRow(config.isIgnoreEmptyRow());
        registerConverters(readerBuilder, config);

        buildSheetBuilder(readerBuilder, config).doRead();
        return new ImportResult<>(activeListener.getResult(), Collections.emptyList());
    }

    private void registerConverters(ExcelReaderBuilder readerBuilder, ImportConfig<?> config) {
        for (Converter<?> converter : customConverters) {
            readerBuilder.registerConverter(converter);
        }
        for (Class<? extends Converter> clazz : config.getConverterClasses()) {
            readerBuilder.registerConverter(BeanUtils.instantiateClass(clazz));
        }
        for (Converter<?> converter : config.getConverters()) {
            if (converter != null) {
                readerBuilder.registerConverter(converter);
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
            throw new io.gitee.kit.ExcelException("Failed to read Excel InputStream: " + e.getMessage());
        }
    }

    private boolean hasAnnotationOnFields(Class<?> dataClass, Class<? extends Annotation> annotationType) {
        for (Field field : dataClass.getDeclaredFields()) {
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
        public List<T> getList() {
            return delegate.getList();
        }

        @Override
        public List<ErrorMessage> getErrors() {
            return delegate.getErrors();
        }
    }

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
        public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
            super.invokeHeadMap(headMap, context);
            Map<Integer, ReadCellData<?>> cellDataMap = new HashMap<>();
            headMap.forEach((k, v) -> {
                ReadCellData<String> cellData = new ReadCellData<>();
                cellData.setStringValue(v);
                cellDataMap.put(k, cellData);
            });
            progressListener.invokeHead(cellDataMap, context);
        }

        @Override
        public void invoke(Map<Integer, String> data, AnalysisContext context) {
            progressListener.invoke(data, context);
            delegate.invoke(data, context);
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
            delegate.doAfterAllAnalysed(context);
            progressListener.doAfterAllAnalysed(context);
        }

        @Override
        public void onException(Exception exception, AnalysisContext context) throws Exception {
            progressListener.onException(exception, context);
            delegate.onException(exception, context);
        }

        @Override
        public List<T> getResult() {
            return delegate.getResult();
        }
    }
}
