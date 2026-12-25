package io.gitee.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * FastExcelPlus 全局外部化配置属性（配置前缀：{@code excel}）
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29 16:04
 */
@Data
@ConfigurationProperties(prefix = ExcelConfigProperties.PREFIX)
public class ExcelConfigProperties {

    static final String PREFIX = "excel";

    /**
     * Excel 导出模板在 classpath 下的默认根目录（默认 {@code excel}）
     */
    private String templatePath = "excel";
}
