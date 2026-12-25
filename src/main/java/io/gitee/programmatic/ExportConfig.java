package io.gitee.programmatic;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.support.ExcelTypeEnum;
import cn.idev.excel.write.builder.ExcelWriterBuilder;
import cn.idev.excel.write.handler.WriteHandler;
import io.gitee.annotation.ExcelChart;
import io.gitee.annotation.ExportExcel;
import io.gitee.head.HeadGenerator;
import io.gitee.listener.ExportProgressListener;
import lombok.Data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * 编程式导出配置 - 对标 @ExportExcel 注解
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
@Data
public class ExportConfig {

    private String fileName;
    private ExcelTypeEnum suffix = ExcelTypeEnum.XLSX;
    private String password;
    private boolean inMemory = false;
    private boolean autoCloseStream = false;
    private String template;
    /**
     * 模板根路径，为 null 时使用引擎默认配置（ExcelConfigProperties.templatePath）
     */
    private String templatePath;
    private List<String> includeFields = new ArrayList<>();
    private List<String> excludeFields = new ArrayList<>();
    private boolean onlyExcelProperty = false;
    private boolean autoMerge = false;
    private boolean fill = false;
    private boolean i18nHeader = false;
    private Class<? extends HeadGenerator> headGeneratorClass;
    private List<Class<? extends WriteHandler>> writeHandlerClasses = new ArrayList<>();
    private List<WriteHandler> writeHandlers = new ArrayList<>();
    private List<Class<? extends Converter>> converterClasses = new ArrayList<>();
    private List<Converter<?>> converters = new ArrayList<>();
    private ExportProgressListener progressListener;
    private int progressInterval = 100;
    private WatermarkConfig watermark;
    private List<ChartConfig> charts = new ArrayList<>();
    private List<SheetConfig> sheets = new ArrayList<>();
    /**
     * 运行时动态键值映射表（key -> (Java值 -> Excel标签)），配合 @ExcelMap(key = "...") 使用
     */
    private Map<String, Map<?, String>> mappings = new LinkedHashMap<>();
    /**
     * 可选的 WriterBuilder 后置定制器（用于注解模式兼容旧版 WriterBuilderEnhancer）
     */
    private UnaryOperator<ExcelWriterBuilder> writerBuilderCustomizer;

    /**
     * 添加运行时动态键值映射表
     */
    public ExportConfig addMapping(String key, Map<?, String> mapping) {
        if (key != null && !key.isEmpty() && mapping != null) {
            this.mappings.put(key, mapping);
        }
        return this;
    }

    /**
     * 从 @ExportExcel 注解构建 ExportConfig（不含 sheets，由调用方按单/多 Sheet 追加）
     */
    public static ExportConfig fromAnnotation(ExportExcel annotation) {
        ExportConfig config = new ExportConfig();
        config.setFileName(annotation.name());
        config.setSuffix(annotation.suffix());
        config.setPassword(annotation.password());
        config.setInMemory(annotation.inMemory());
        config.setAutoCloseStream(true);
        config.setTemplate(annotation.template());
        if (annotation.include().length > 0) {
            config.getIncludeFields().addAll(Arrays.asList(annotation.include()));
        }
        if (annotation.exclude().length > 0) {
            config.getExcludeFields().addAll(Arrays.asList(annotation.exclude()));
        }
        config.setOnlyExcelProperty(annotation.onlyExcelProperty());
        config.setAutoMerge(annotation.autoMerge());
        config.setFill(annotation.fill());
        config.setI18nHeader(annotation.i18nHeader());
        config.setHeadGeneratorClass(annotation.headGenerator());
        if (annotation.writeHandler().length > 0) {
            config.getWriteHandlerClasses().addAll(Arrays.asList(annotation.writeHandler()));
        }
        if (annotation.converter().length > 0) {
            config.getConverterClasses().addAll(Arrays.asList(annotation.converter()));
        }
        if (annotation.watermark() != null && annotation.watermark().enabled()) {
            config.setWatermark(WatermarkConfig.fromAnnotation(annotation.watermark()));
        }
        if (annotation.chart() != null && annotation.chart().enabled()) {
            config.getCharts().add(ChartConfig.fromAnnotation(annotation.chart()));
        }
        if (annotation.charts() != null && annotation.charts().length > 0) {
            for (ExcelChart chart : annotation.charts()) {
                if (chart != null && chart.enabled()) {
                    config.getCharts().add(ChartConfig.fromAnnotation(chart));
                }
            }
        }
        return config;
    }
}
