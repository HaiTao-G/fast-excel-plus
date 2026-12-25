package io.gitee.programmatic;

import cn.idev.excel.ExcelWriter;
import cn.idev.excel.FastExcel;
import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.converters.Converter;
import cn.idev.excel.write.builder.ExcelWriterBuilder;
import cn.idev.excel.write.builder.ExcelWriterSheetBuilder;
import cn.idev.excel.write.handler.WriteHandler;
import cn.idev.excel.write.metadata.WriteSheet;
import io.gitee.annotation.*;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.convert.LocalDateStringConverter;
import io.gitee.convert.LocalDateTimeStringConverter;
import io.gitee.convert.NestedObjectConverter;
import io.gitee.enhance.DefaultWriterBuilderEnhancer;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.handle.*;
import io.gitee.head.HeadGenerator;
import io.gitee.head.HeadMeta;
import io.gitee.head.I18nHeaderCellWriteHandler;
import io.gitee.mapping.ExcelMappingContext;
import io.gitee.mapping.MappingConverterRegistrar;
import io.gitee.util.DynamicHeaderProcessor;
import io.gitee.util.FlattenFieldProcessor;
import io.gitee.util.ListEntityExpander;
import io.gitee.util.MultiSheetRelationProcessor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.util.StringUtils;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import cn.idev.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import java.io.*;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Excel 编程式导出核心引擎
 * <p>
 * 从 AbstractSheetWriteHandler 中抽取的核心构建逻辑，不依赖注解和 Spring MVC。
 * 非 Spring 环境可直接 new ExcelExportEngine() 使用，Spring 环境由自动配置注入。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
@Slf4j
public class ExcelExportEngine implements ApplicationContextAware {

    private final String templatePath;
    private final List<Converter<?>> customConverters;
    private final WriterBuilderEnhancer enhancer;
    private ApplicationContext applicationContext;
    private I18nHeaderCellWriteHandler i18nHeaderCellWriteHandler;

    public ExcelExportEngine(ExcelConfigProperties configProperties,
                             List<Converter<?>> converters,
                             WriterBuilderEnhancer enhancer) {
        this.templatePath = configProperties != null ? configProperties.getTemplatePath() : "excel";
        this.customConverters = converters != null ? converters : Collections.emptyList();
        this.enhancer = enhancer != null ? enhancer : new DefaultWriterBuilderEnhancer();
    }

    public ExcelExportEngine() {
        this(null, null, null);
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    public void setI18nHeaderCellWriteHandler(I18nHeaderCellWriteHandler handler) {
        this.i18nHeaderCellWriteHandler = handler;
    }

    // ========== 核心导出方法 ==========

    /**
     * 导出到任意 OutputStream
     */
    public void export(ExportConfig config, OutputStream outputStream) {
        Objects.requireNonNull(config, "ExportConfig must not be null");
        Objects.requireNonNull(outputStream, "OutputStream must not be null");

        ExcelMappingContext.pushScope(config.getMappings());
        try {
            ExcelWriter writer = buildWriter(config, outputStream);
            try {
                for (SheetConfig sheetConfig : config.getSheets()) {
                    List<?> data = sheetConfig.getData() != null ? sheetConfig.getData() : Collections.emptyList();
                    Class<?> dataClass = sheetConfig.getDataClass();
                    boolean hasData = !data.isEmpty();

                    if (hasData && dataClass != null && hasEnabledDynamicHeaders(dataClass)) {
                        writeDynamicHeaders(writer, sheetConfig, config);
                    } else if (hasData && dataClass != null && hasAnnotationOnFields(dataClass, FlattenList.class)) {
                        writeFlattenList(writer, sheetConfig, config);
                    } else if (hasData && dataClass != null && hasAnnotationOnFields(dataClass, FlattenProperty.class)) {
                        writeFlattenProperty(writer, sheetConfig, config);
                    } else if (hasData && dataClass != null && hasEnabledRelatedSheet(dataClass)) {
                        writeRelatedSheet(writer, sheetConfig, config);
                    } else {
                        WriteSheet sheet = buildSheet(sheetConfig, config);
                        if (config.isFill()) {
                            writer.fill(data, sheet);
                        } else {
                            writer.write(data, sheet);
                        }
                    }
                }
            } catch (cn.idev.excel.exception.ExcelWriteDataConvertException e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                throw new io.gitee.kit.ExcelException(
                        cause.getMessage() != null ? cause.getMessage() : e.getMessage(), cause);
            } finally {
                writer.finish();
            }
        } finally {
            ExcelMappingContext.popScope();
        }
    }

    /**
     * 导出为 InputStream（内部使用 ByteArrayOutputStream 缓冲）
     */
    public InputStream exportAsInputStream(ExportConfig config) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        export(config, bos);
        return new ByteArrayInputStream(bos.toByteArray());
    }

    /**
     * 导出到文件
     */
    public void exportToFile(ExportConfig config, String filePath) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(filePath)) {
            export(config, fos);
        }
    }

    // ========== Writer 构建 ==========

    private ExcelWriter buildWriter(ExportConfig config, OutputStream os) {
        boolean needInMemory = config.isInMemory();
        WatermarkConfig watermark = config.getWatermark();
        boolean hasWatermark = watermark != null && watermark.isEnabled() && StringUtils.hasText(watermark.getText());
        boolean hasChart = config.getCharts().stream()
                .anyMatch(c -> c != null && c.isEnabled() && StringUtils.hasText(c.getTitle()));
        boolean hasComment = config.getSheets().stream()
                .map(SheetConfig::getDataClass)
                .filter(Objects::nonNull)
                .anyMatch(clazz -> hasAnnotationOnFields(clazz, ExcelComment.class));
        if (hasChart || hasWatermark || hasComment) {
            needInMemory = true;
            log.info("Chart, watermark, or comment feature enabled, forcing inMemory mode for XSSFSheet support");
        }

        ExcelWriterBuilder builder = FastExcel.write(os)
                .registerConverter(LocalDateStringConverter.INSTANCE)
                .registerConverter(LocalDateTimeStringConverter.INSTANCE)
                .registerConverter(new NestedObjectConverter())
                .autoCloseStream(config.isAutoCloseStream())
                .excelType(config.getSuffix())
                .inMemory(needInMemory);

        if (StringUtils.hasText(config.getPassword())) {
            builder.password(config.getPassword());
        }
        if (!config.getIncludeFields().isEmpty()) {
            builder.includeColumnFieldNames(config.getIncludeFields());
        }
        if (!config.getExcludeFields().isEmpty()) {
            builder.excludeColumnFieldNames(config.getExcludeFields());
        }

        for (Class<? extends WriteHandler> clazz : config.getWriteHandlerClasses()) {
            builder.registerWriteHandler(BeanUtils.instantiateClass(clazz));
        }
        for (WriteHandler handler : config.getWriteHandlers()) {
            if (handler != null) {
                builder.registerWriteHandler(handler);
            }
        }
        if (config.isI18nHeader() && i18nHeaderCellWriteHandler != null) {
            builder.registerWriteHandler(i18nHeaderCellWriteHandler);
        }

        if (hasWatermark) {
            builder.registerWriteHandler(new ExcelWatermarkWriteHandler(toExcelWatermarkAnnotation(watermark)));
        }

        // 注册 Workbook 级别的批注、条件格式与图表处理器，确保 afterWorkbookDispose 正常触发
        for (SheetConfig sheetConfig : config.getSheets()) {
            Class<?> dataClass = sheetConfig.getDataClass();
            if (dataClass == null) {
                continue;
            }
            if (hasAnnotationOnFields(dataClass, ExcelComment.class)) {
                builder.registerWriteHandler(new ExcelCommentWriteHandler(dataClass));
            }
            if (hasAnnotationOnFields(dataClass, ConditionalFormat.class)
                    || hasAnnotationOnFields(dataClass, ConditionalFormats.class)) {
                builder.registerWriteHandler(new ConditionalFormatWriteHandler(dataClass));
            }
            int totalRows = sheetConfig.getData() != null ? sheetConfig.getData().size() : 0;
            if (totalRows > 0 && !config.getCharts().isEmpty()) {
                for (ChartConfig chartConfig : config.getCharts()) {
                    if (chartConfig != null && chartConfig.isEnabled() && StringUtils.hasText(chartConfig.getTitle())) {
                        builder.registerWriteHandler(
                                new ExcelChartWriteHandler(toExcelChartAnnotation(chartConfig), dataClass, 1, totalRows));
                    }
                }
            }
        }

        for (Converter<?> converter : customConverters) {
            builder.registerConverter(converter);
        }
        for (Class<? extends Converter> clazz : config.getConverterClasses()) {
            builder.registerConverter(BeanUtils.instantiateClass(clazz));
        }
        for (Converter<?> converter : config.getConverters()) {
            if (converter != null) {
                builder.registerConverter(converter);
            }
        }

        String resolvedTemplatePath = StringUtils.hasText(config.getTemplatePath())
                ? config.getTemplatePath() : this.templatePath;
        InputStream templateStream = null;
        if (StringUtils.hasText(config.getTemplate())) {
            String path = resolveTemplateClasspath(resolvedTemplatePath, config.getTemplate());
            try {
                if (applicationContext != null) {
                    templateStream = new org.springframework.core.io.ClassPathResource(path).getInputStream();
                } else {
                    templateStream = Thread.currentThread().getContextClassLoader().getResourceAsStream(path);
                }
                if (templateStream == null) {
                    throw new io.gitee.kit.ExcelException("Template not found on classpath: " + path);
                }
                builder.withTemplate(templateStream);
            } catch (IOException e) {
                throw new io.gitee.kit.ExcelException("Failed to load template [" + path + "]: " + e.getMessage(), e);
            }
        }

        try {
            if (config.getWriterBuilderCustomizer() != null) {
                builder = config.getWriterBuilderCustomizer().apply(builder);
            } else {
                builder = enhancer.enhanceExcel(builder, config, resolvedTemplatePath);
            }
            return builder.build();
        } catch (RuntimeException e) {
            if (templateStream != null) {
                try {
                    templateStream.close();
                } catch (IOException ignored) {
                }
            }
            throw e;
        }
    }

    private String resolveTemplateClasspath(String basePath, String templateName) {
        String normalizedBase = basePath != null ? basePath.replace('\\', '/').replaceAll("^/+|/+$", "") : "";
        String normalizedName = templateName.replace('\\', '/').replaceAll("^/+", "");
        return normalizedBase.isEmpty() ? normalizedName : normalizedBase + "/" + normalizedName;
    }

    // ========== Sheet 构建 ==========

    private WriteSheet buildSheet(SheetConfig sheetConfig, ExportConfig config) {
        Integer sheetNo = sheetConfig.getSheetNo() >= 0 ? sheetConfig.getSheetNo() : null;
        String sheetName = sheetConfig.getSheetName();
        String template = config.getTemplate();
        Class<?> dataClass = sheetConfig.getDataClass();
        if (dataClass == null && sheetConfig.getData() != null && !sheetConfig.getData().isEmpty()) {
            Object first = sheetConfig.getData().get(0);
            if (first != null) {
                dataClass = first.getClass();
            }
        }

        ExcelWriterSheetBuilder writerSheetBuilder = StringUtils.hasText(template)
                ? FastExcel.writerSheet(sheetNo)
                : FastExcel.writerSheet(sheetNo, sheetName);

        // 按需在 Sheet 级别注册映射转换器（隔离全局 DefaultConverterLoader 缓存）
        MappingConverterRegistrar.registerForWriteSheet(writerSheetBuilder, dataClass);

        // HeadGenerator
        Class<? extends HeadGenerator> headGenerateClass = null;
        if (sheetConfig.getHeadGenerateClass() != null && isNotInterface(sheetConfig.getHeadGenerateClass())) {
            headGenerateClass = sheetConfig.getHeadGenerateClass();
        } else if (config.getHeadGeneratorClass() != null && isNotInterface(config.getHeadGeneratorClass())) {
            headGenerateClass = config.getHeadGeneratorClass();
        }
        if (headGenerateClass != null) {
            fillCustomHeadInfo(dataClass, headGenerateClass, writerSheetBuilder);
        } else if (dataClass != null) {
            writerSheetBuilder.head(dataClass);
            Set<String> excludedFields = new LinkedHashSet<>();
            boolean shouldOnlyExcelProperty = sheetConfig.isOnlyExcelProperty() || config.isOnlyExcelProperty();
            if (shouldOnlyExcelProperty) {
                excludedFields.addAll(getFieldsWithoutExcelProperty(dataClass));
            }
            if (!sheetConfig.getExcludes().isEmpty()) {
                excludedFields.addAll(sheetConfig.getExcludes());
            }
            if (!excludedFields.isEmpty()) {
                writerSheetBuilder.excludeColumnFieldNames(excludedFields);
            }
            if (!sheetConfig.getIncludes().isEmpty()) {
                writerSheetBuilder.includeColumnFieldNames(sheetConfig.getIncludes());
            }
        }

        // AutoMerge
        if ((sheetConfig.isAutoMerge() || config.isAutoMerge()) && dataClass != null) {
            writerSheetBuilder.registerWriteHandler(new MergeCellWriteHandler(dataClass));
        }

        // ExcelValidation
        if (dataClass != null && hasAnnotationOnFields(dataClass, ExcelValidation.class)) {
            int startRow = sheetConfig.getValidationStartRow() >= 0 ? sheetConfig.getValidationStartRow() : 1;
            int endRow = sheetConfig.getValidationEndRow() >= 0 ? sheetConfig.getValidationEndRow() : 65535;
            writerSheetBuilder.registerWriteHandler(new ExcelValidationWriteHandler(dataClass, startRow, endRow));
        }

        // ConditionalStyle
        if (dataClass != null && hasAnnotationOnFields(dataClass, ConditionalStyle.class)) {
            writerSheetBuilder.registerWriteHandler(new ConditionalStyleWriteHandler(dataClass));
        }

        // ExcelImage
        if (dataClass != null && hasAnnotationOnFields(dataClass, ExcelImage.class)) {
            writerSheetBuilder.registerWriteHandler(new ImageWriteHandler(dataClass));
        }

        // ExcelLine
        if (dataClass != null && hasAnnotationOnFields(dataClass, ExcelLine.class)) {
            writerSheetBuilder.registerWriteHandler(new ExcelLineWriteHandler(dataClass));
        }

        int totalRows = sheetConfig.getData() != null ? sheetConfig.getData().size() : 0;
        writerSheetBuilder = applyCommonSheetEnhancements(writerSheetBuilder, sheetConfig, config,
                totalRows, headGenerateClass);
        return writerSheetBuilder.build();
    }

    /**
     * 为普通及特殊写入路径统一附加进度回调、Sheet 样式与 SheetBuilder 增强器
     */
    private ExcelWriterSheetBuilder applyCommonSheetEnhancements(ExcelWriterSheetBuilder writerSheetBuilder,
                                                                 SheetConfig sheetConfig,
                                                                 ExportConfig config,
                                                                 int totalRows,
                                                                 Class<? extends HeadGenerator> headGenerateClass) {
        Integer sheetNo = sheetConfig.getSheetNo() >= 0 ? sheetConfig.getSheetNo() : null;
        String sheetName = sheetConfig.getSheetName();
        Class<?> dataClass = sheetConfig.getDataClass();

        // Progress
        if (config.getProgressListener() != null && totalRows > 0) {
            writerSheetBuilder.registerWriteHandler(
                    new ProgressWriteHandler(config.getProgressListener(), totalRows, config.getProgressInterval(), sheetName));
        }

        // ExcelSheetStyle（支持继承自父类）
        if (dataClass != null && findClassAnnotation(dataClass, ExcelSheetStyle.class) != null) {
            writerSheetBuilder.registerWriteHandler(new ExcelSheetStyleWriteHandler(dataClass));
        }

        return enhancer.enhanceSheet(writerSheetBuilder, sheetNo, sheetName, dataClass,
                config.getTemplate(), headGenerateClass);
    }

    // ========== 工具方法 ==========

    // ========== 特殊写入路径 ==========

    /**
     * 动态表头写入（复用 DynamicHeaderProcessor）
     */
    @SuppressWarnings("unchecked")
    private void writeDynamicHeaders(ExcelWriter writer, SheetConfig sheetConfig, ExportConfig config) {
        List<?> data = sheetConfig.getData();
        Class<?> dataClass = sheetConfig.getDataClass();

        List<Map<String, Object>> expandedData = DynamicHeaderProcessor.expandData((List<Object>) data);
        DynamicHeaderProcessor.DynamicHeaderMetadata metadata =
                DynamicHeaderProcessor.analyzeClass(dataClass, data);
        List<String> headers = DynamicHeaderProcessor.generateHeaders(metadata);
        List<List<String>> head = headers.stream().map(Collections::singletonList).collect(Collectors.toList());

        List<List<Object>> rows = new ArrayList<>();
        for (Map<String, Object> rowMap : expandedData) {
            List<Object> row = new ArrayList<>();
            for (String header : headers) {
                row.add(rowMap.get(header));
            }
            rows.add(row);
        }

        ExcelWriterSheetBuilder sheetBuilder = FastExcel.writerSheet(
                sheetConfig.getSheetNo() >= 0 ? sheetConfig.getSheetNo() : null,
                sheetConfig.getSheetName()).head(head);
        sheetBuilder = applyCommonSheetEnhancements(sheetBuilder, sheetConfig, config, rows.size(), null);
        writer.write(rows, sheetBuilder.build());
    }

    /**
     * FlattenList 写入（复用 ListEntityExpander）
     */
    @SuppressWarnings("unchecked")
    private void writeFlattenList(ExcelWriter writer, SheetConfig sheetConfig, ExportConfig config) {
        List<?> data = sheetConfig.getData();
        Class<?> dataClass = sheetConfig.getDataClass();

        List<Map<String, Object>> expandedData = ListEntityExpander.expandData((List<Object>) data);
        ListEntityExpander.ListExpandMetadata metadata = ListEntityExpander.analyzeClass(dataClass);
        List<ListEntityExpander.MergeRegion> mergeRegions =
                ListEntityExpander.generateMergeRegions(expandedData, metadata);
        List<String> headers = ListEntityExpander.generateHeaders(metadata);
        List<List<String>> head = headers.stream().map(Collections::singletonList).collect(Collectors.toList());
        List<List<Object>> rows = ListEntityExpander.convertToListData(expandedData, headers);

        ExcelWriterSheetBuilder sheetBuilder = FastExcel.writerSheet(
                sheetConfig.getSheetNo() >= 0 ? sheetConfig.getSheetNo() : null,
                sheetConfig.getSheetName())
                .head(head)
                .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                .registerWriteHandler(new FlattenMergeCellHandler(mergeRegions));
        sheetBuilder = applyCommonSheetEnhancements(sheetBuilder, sheetConfig, config, rows.size(), null);
        writer.write(rows, sheetBuilder.build());
    }

    /**
     * FlattenProperty 写入（复用 FlattenFieldProcessor）
     */
    private void writeFlattenProperty(ExcelWriter writer, SheetConfig sheetConfig, ExportConfig config) {
        List<?> data = sheetConfig.getData();
        Class<?> dataClass = sheetConfig.getDataClass();

        List<FlattenFieldProcessor.FlattenFieldInfo> fieldInfos =
                FlattenFieldProcessor.processFlattenFields(dataClass);
        List<List<String>> head = fieldInfos.stream()
                .map(info -> Collections.singletonList(info.getHeadName()))
                .collect(Collectors.toList());

        List<List<Object>> rows = new ArrayList<>();
        for (Object item : data) {
            List<Object> row = new ArrayList<>();
            for (FlattenFieldProcessor.FlattenFieldInfo fieldInfo : fieldInfos) {
                row.add(FlattenFieldProcessor.extractValue(item, fieldInfo));
            }
            rows.add(row);
        }

        ExcelWriterSheetBuilder sheetBuilder = FastExcel.writerSheet(
                sheetConfig.getSheetNo() >= 0 ? sheetConfig.getSheetNo() : null,
                sheetConfig.getSheetName()).head(head);
        sheetBuilder = applyCommonSheetEnhancements(sheetBuilder, sheetConfig, config, rows.size(), null);
        writer.write(rows, sheetBuilder.build());
    }

    /**
     * 关联 Sheet 写入（复用 MultiSheetRelationProcessor）
     */
    @SuppressWarnings("unchecked")
    private void writeRelatedSheet(ExcelWriter writer, SheetConfig sheetConfig, ExportConfig config) {
        List<Object> data = (List<Object>) sheetConfig.getData();
        Class<Object> dataClass = (Class<Object>) sheetConfig.getDataClass();
        String mainSheetName = sheetConfig.getSheetName();

        List<MultiSheetRelationProcessor.HyperlinkInfo> hyperlinks =
                MultiSheetRelationProcessor.exportWithRelations(writer, data, mainSheetName, dataClass);

        if (!hyperlinks.isEmpty()) {
            Workbook workbook = writer.writeContext().writeWorkbookHolder().getWorkbook();
            MultiSheetRelationProcessor.applyHyperlinks(workbook, hyperlinks);
        }
    }

    /**
     * FlattenList 合并单元格处理器（内部类）
     */
    private static class FlattenMergeCellHandler implements cn.idev.excel.write.handler.SheetWriteHandler,
                                                             cn.idev.excel.write.handler.WorkbookWriteHandler {
        private final List<ListEntityExpander.MergeRegion> mergeRegions;
        private org.apache.poi.ss.usermodel.Sheet sheet;

        FlattenMergeCellHandler(List<ListEntityExpander.MergeRegion> mergeRegions) {
            this.mergeRegions = mergeRegions;
        }

        @Override
        public void afterSheetCreate(cn.idev.excel.write.metadata.holder.WriteWorkbookHolder workbookHolder,
                                     cn.idev.excel.write.metadata.holder.WriteSheetHolder sheetHolder) {
            this.sheet = sheetHolder.getSheet();
        }

        @Override
        public void afterWorkbookDispose(cn.idev.excel.write.metadata.holder.WriteWorkbookHolder workbookHolder) {
            if (sheet != null && mergeRegions != null && !mergeRegions.isEmpty()) {
                for (ListEntityExpander.MergeRegion region : mergeRegions) {
                    if (region.getFirstRow() == region.getLastRow()
                            && region.getFirstColumn() == region.getLastColumn()) {
                        continue;
                    }
                    sheet.addMergedRegionUnsafe(new CellRangeAddress(
                            region.getFirstRow(), region.getLastRow(),
                            region.getFirstColumn(), region.getLastColumn()));
                }
            }
        }
    }

    private boolean isNotInterface(Class<? extends HeadGenerator> clazz) {
        return !Modifier.isInterface(clazz.getModifiers());
    }

    private void fillCustomHeadInfo(Class<?> dataClass, Class<? extends HeadGenerator> headEnhancerClass,
                                    ExcelWriterSheetBuilder writerSheetBuilder) {
        HeadGenerator headGenerator;
        if (applicationContext != null) {
            headGenerator = applicationContext.getBean(headEnhancerClass);
        } else {
            headGenerator = BeanUtils.instantiateClass(headEnhancerClass);
        }
        HeadMeta head = headGenerator.head(dataClass);
        writerSheetBuilder.head(head.getHead());
        writerSheetBuilder.excludeColumnFieldNames(head.getIgnoreHeadFields());
    }

    private List<String> getFieldsWithoutExcelProperty(Class<?> dataClass) {
        List<String> fields = new ArrayList<>();
        for (Field field : getAllFields(dataClass)) {
            if (!field.isAnnotationPresent(ExcelProperty.class)) {
                fields.add(field.getName());
            }
        }
        return fields;
    }

    private boolean hasAnnotationOnFields(Class<?> dataClass, Class<? extends Annotation> annotationType) {
        for (Field field : getAllFields(dataClass)) {
            if (field.isAnnotationPresent(annotationType)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasEnabledDynamicHeaders(Class<?> dataClass) {
        for (Field field : getAllFields(dataClass)) {
            DynamicHeaders annotation = field.getAnnotation(DynamicHeaders.class);
            if (annotation != null && annotation.enabled()) {
                return true;
            }
        }
        return false;
    }

    private boolean hasEnabledRelatedSheet(Class<?> dataClass) {
        for (Field field : getAllFields(dataClass)) {
            RelatedSheet annotation = field.getAnnotation(RelatedSheet.class);
            if (annotation != null && annotation.enabled()) {
                return true;
            }
        }
        return false;
    }

    /**
     * 递归获取类及其所有父类的非静态字段（父类字段在前，保持与 FastExcel 列顺序一致，子类同名字段覆盖父类）
     */
    private List<Field> getAllFields(Class<?> clazz) {
        Deque<Class<?>> hierarchy = new ArrayDeque<>();
        for (Class<?> current = clazz; current != null && current != Object.class; current = current.getSuperclass()) {
            hierarchy.push(current);
        }
        Map<String, Field> fieldMap = new LinkedHashMap<>();
        while (!hierarchy.isEmpty()) {
            for (Field field : hierarchy.pop().getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                    fieldMap.put(field.getName(), field);
                }
            }
        }
        return new ArrayList<>(fieldMap.values());
    }

    private <A extends Annotation> A findClassAnnotation(Class<?> clazz, Class<A> annotationType) {
        for (Class<?> current = clazz; current != null && current != Object.class; current = current.getSuperclass()) {
            A annotation = current.getAnnotation(annotationType);
            if (annotation != null) {
                return annotation;
            }
        }
        return null;
    }

    // ========== 注解代理 ==========

    @SuppressWarnings("unchecked")
    private ExcelWatermark toExcelWatermarkAnnotation(WatermarkConfig cfg) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("text", cfg.getText());
        values.put("enabled", cfg.isEnabled());
        values.put("fontName", cfg.getFontName());
        values.put("fontSize", cfg.getFontSize());
        values.put("color", cfg.getColor());
        values.put("rotation", cfg.getRotation());
        values.put("opacity", cfg.getOpacity());
        values.put("horizontalSpacing", cfg.getHorizontalSpacing());
        values.put("verticalSpacing", cfg.getVerticalSpacing());
        values.put("startRow", cfg.getStartRow());
        values.put("startColumn", cfg.getStartColumn());
        return (ExcelWatermark) createAnnotationProxy(ExcelWatermark.class, values);
    }

    @SuppressWarnings("unchecked")
    private ExcelChart toExcelChartAnnotation(ChartConfig cfg) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("title", cfg.getTitle());
        values.put("enabled", cfg.isEnabled());
        values.put("type", cfg.getType());
        values.put("xAxisField", cfg.getXAxisField());
        values.put("yAxisFields", cfg.getYAxisFields());
        values.put("startRow", cfg.getStartRow());
        values.put("startColumn", cfg.getStartColumn());
        values.put("endRow", cfg.getEndRow());
        values.put("endColumn", cfg.getEndColumn());
        values.put("xAxisTitle", cfg.getXAxisTitle());
        values.put("yAxisTitle", cfg.getYAxisTitle());
        values.put("showLegend", cfg.isShowLegend());
        values.put("legendPosition", cfg.getLegendPosition());
        return (ExcelChart) createAnnotationProxy(ExcelChart.class, values);
    }

    private Object createAnnotationProxy(Class<? extends Annotation> annotationType, Map<String, Object> values) {
        return Proxy.newProxyInstance(
                annotationType.getClassLoader(),
                new Class[]{annotationType},
                (proxy, method, args) -> {
                    String name = method.getName();
                    switch (name) {
                        case "toString": return annotationType.getSimpleName();
                        case "hashCode": return System.identityHashCode(proxy);
                        case "equals": return proxy == args[0];
                        case "annotationType": return annotationType;
                        default:
                            return values.containsKey(name) ? values.get(name) : method.getDefaultValue();
                    }
                }
        );
    }
}
