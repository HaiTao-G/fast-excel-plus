package io.gitee;

import cn.idev.excel.converters.Converter;
import io.gitee.aop.ExportExcelReturnValueHandler;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.enhance.DefaultWriterBuilderEnhancer;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.handle.ManySheetWriteHandler;
import io.gitee.handle.SheetWriteHandler;
import io.gitee.handle.SingleSheetWriteHandler;
import io.gitee.head.I18nHeaderCellWriteHandler;
import io.gitee.programmatic.ExcelExportEngine;
import io.gitee.programmatic.ExcelImportEngine;
import io.gitee.programmatic.FastExcelPlus;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

import java.util.Collections;
import java.util.List;

/**
 * 核心引擎与写入处理器装配配置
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

    @Bean
    @ConditionalOnMissingBean
    public WriterBuilderEnhancer writerBuilderEnhancer() {
        return new DefaultWriterBuilderEnhancer();
    }

    @Bean
    @ConditionalOnMissingBean
    public ExcelExportEngine excelExportEngine(ObjectProvider<I18nHeaderCellWriteHandler> i18nProvider) {
        ExcelExportEngine engine = new ExcelExportEngine(
                configProperties,
                converterProvider.getIfAvailable(Collections::emptyList),
                writerBuilderEnhancer());
        i18nProvider.ifAvailable(engine::setI18nHeaderCellWriteHandler);
        FastExcelPlus.setDefaultEngine(engine);
        return engine;
    }

    @Bean
    @ConditionalOnMissingBean
    public ExcelImportEngine excelImportEngine() {
        ExcelImportEngine engine = new ExcelImportEngine(
                converterProvider.getIfAvailable(Collections::emptyList));
        FastExcelPlus.setDefaultImportEngine(engine);
        return engine;
    }

    @Bean
    @ConditionalOnBean(MessageSource.class)
    @ConditionalOnMissingBean
    public I18nHeaderCellWriteHandler i18nHeaderCellWriteHandler(MessageSource messageSource) {
        return new I18nHeaderCellWriteHandler(messageSource);
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean
    @Order(1)
    public ManySheetWriteHandler manySheetWriteHandler() {
        return new ManySheetWriteHandler(configProperties, converterProvider, writerBuilderEnhancer());
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean
    @Order(2)
    public SingleSheetWriteHandler singleSheetWriteHandler() {
        return new SingleSheetWriteHandler(configProperties, converterProvider, writerBuilderEnhancer());
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean
    public ExportExcelReturnValueHandler responseExcelReturnValueHandler(List<SheetWriteHandler> sheetWriteHandlerList) {
        return new ExportExcelReturnValueHandler(sheetWriteHandlerList);
    }
}
