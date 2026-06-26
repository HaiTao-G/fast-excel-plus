package io.gitee.programmatic;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.support.ExcelTypeEnum;
import cn.idev.excel.write.handler.WriteHandler;
import io.gitee.head.HeadGenerator;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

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
    private String template;
    private String templatePath = "excel";
    private List<String> includeFields = new ArrayList<>();
    private List<String> excludeFields = new ArrayList<>();
    private boolean onlyExcelProperty = false;
    private boolean autoMerge = false;
    private boolean fill = false;
    private boolean i18nHeader = false;
    private Class<? extends HeadGenerator> headGeneratorClass;
    private List<Class<? extends WriteHandler>> writeHandlerClasses = new ArrayList<>();
    private List<Class<? extends Converter>> converterClasses = new ArrayList<>();
    private WatermarkConfig watermark;
    private List<ChartConfig> charts = new ArrayList<>();
    private List<SheetConfig> sheets = new ArrayList<>();
}
