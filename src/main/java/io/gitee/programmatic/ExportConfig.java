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
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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

    /** 导出文件名称（不含扩展名，Web 下载时用于生成 Content-Disposition） */
    private String fileName;
    /** Excel 文件格式后缀（默认 .xlsx） */
    private ExcelTypeEnum suffix = ExcelTypeEnum.XLSX;
    /** 工作簿打开密码（为空则不加密） */
    private String password;
    /** 是否启用全内存模式（图表/水印/批注开启时引擎会自动切换为 true） */
    private boolean inMemory = false;
    /** 写出完成后是否自动关闭目标 OutputStream */
    private boolean autoCloseStream = false;
    /** classpath 下的导出模板文件名 */
    private String template;
    /**
     * 模板根路径，为 null 时使用引擎默认配置（ExcelConfigProperties.templatePath）
     */
    private String templatePath;
    /** 全局仅包含导出的字段名列表 */
    private List<String> includeFields = new ArrayList<>();
    /** 全局排除导出的字段名列表 */
    private List<String> excludeFields = new ArrayList<>();
    /** 是否仅导出标注了 @ExcelProperty 的字段 */
    private boolean onlyExcelProperty = false;
    /** 是否全局开启 @ExcelMerge 相同值单元格自动合并 */
    private boolean autoMerge = false;
    /** 是否使用模板填充模式（writer.fill）替代普通追加写入（writer.write） */
    private boolean fill = false;
    /** 是否启用表头国际化转换（需配合 MessageSource） */
    private boolean i18nHeader = false;
    /** 全局自定义表头生成器类型 */
    private Class<? extends HeadGenerator> headGeneratorClass;
    /** 按类型注册的自定义 WriteHandler 列表 */
    private List<Class<? extends WriteHandler>> writeHandlerClasses = new ArrayList<>();
    /** 按实例注册的自定义 WriteHandler 列表 */
    private List<WriteHandler> writeHandlers = new ArrayList<>();
    /** 按类型注册的自定义 Converter 列表 */
    private List<Class<? extends Converter>> converterClasses = new ArrayList<>();
    /** 按实例注册的自定义 Converter 列表 */
    private List<Converter<?>> converters = new ArrayList<>();
    /** 导出进度回调监听器 */
    private ExportProgressListener progressListener;
    /** 触发导出进度回调的行数间隔（默认每 100 行） */
    private int progressInterval = 100;
    /** 工作簿水印配置 */
    private WatermarkConfig watermark;
    /** 图表配置列表 */
    private List<ChartConfig> charts = new ArrayList<>();
    /** 待导出的各 Sheet 配置列表 */
    private List<SheetConfig> sheets = new ArrayList<>();
    /**
     * 运行时动态键值映射表（key -> (Java值 -> Excel标签)），配合 @ExcelMap(key = "...") 使用
     */
    private Map<String, Map<?, String>> mappings = new LinkedHashMap<>();
    /**
     * 运行时动态下拉验证选项表（key -> 选项列表），配合 @ExcelValidation(type = LIST) 使用
     */
    private Map<String, List<String>> validationOptions = new LinkedHashMap<>();
    /**
     * 显式指定的导出语种（为空时默认取 Spring LocaleContextHolder 或系统默认 Locale）
     */
    private Locale locale;
    /**
     * 自定义国际化文案解析器（输入占位符 key，返回翻译文本；返回 null 时保留原占位符）
     */
    private UnaryOperator<String> i18nResolver;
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
     * 添加运行时动态下拉验证选项列表
     */
    public ExportConfig addValidationOptions(String key, Collection<String> options) {
        if (key != null && !key.isEmpty() && options != null) {
            this.validationOptions.put(key, new ArrayList<>(options));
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
