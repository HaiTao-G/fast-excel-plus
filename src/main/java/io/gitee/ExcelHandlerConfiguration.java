package io.gitee;

import cn.idev.excel.converters.Converter;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.enhance.DefaultWriterBuilderEnhancer;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.head.I18nHeaderCellWriteHandler;
import io.gitee.programmatic.ExcelExportEngine;
import io.gitee.programmatic.ExcelImportEngine;
import io.gitee.programmatic.FastExcelPlus;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;
import java.util.List;

/**
 * 核心引擎与基础组件装配配置（Web 与非 Web 环境均生效）
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29 16:03
 */
@Configuration
@RequiredArgsConstructor
public class ExcelHandlerConfiguration {
    private final ExcelConfigProperties configProperties;

    private final ObjectProvider<List<Converter<?>>> converterProvider;

    /**
     * 注册默认的 Excel WriterBuilder/SheetBuilder 增强器
     */
    @Bean
    @ConditionalOnMissingBean
    public WriterBuilderEnhancer writerBuilderEnhancer() {
        return new DefaultWriterBuilderEnhancer();
    }

    /**
     * 注册核心导出引擎并绑定为 {@link FastExcelPlus} 全局默认导出引擎
     */
    @Bean
    @ConditionalOnMissingBean
    public ExcelExportEngine excelExportEngine(ApplicationContext applicationContext,
                                               ObjectProvider<I18nHeaderCellWriteHandler> i18nProvider) {
        ExcelExportEngine engine = new ExcelExportEngine(
                configProperties,
                converterProvider.getIfAvailable(Collections::emptyList),
                writerBuilderEnhancer());
        engine.setApplicationContext(applicationContext);
        i18nProvider.ifAvailable(engine::setI18nHeaderCellWriteHandler);
        FastExcelPlus.setDefaultEngine(engine);
        return engine;
    }

    /**
     * 注册核心导入引擎并绑定为 {@link FastExcelPlus} 全局默认导入引擎
     */
    @Bean
    @ConditionalOnMissingBean
    public ExcelImportEngine excelImportEngine() {
        ExcelImportEngine engine = new ExcelImportEngine(
                converterProvider.getIfAvailable(Collections::emptyList));
        FastExcelPlus.setDefaultImportEngine(engine);
        return engine;
    }

    /**
     * 当容器中存在 {@link MessageSource} 时自动注册国际化表头写入处理器
     */
    @Bean
    @ConditionalOnBean(MessageSource.class)
    @ConditionalOnMissingBean
    public I18nHeaderCellWriteHandler i18nHeaderCellWriteHandler(MessageSource messageSource) {
        return new I18nHeaderCellWriteHandler(messageSource);
    }
}
