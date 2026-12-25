package io.gitee;

import cn.idev.excel.converters.Converter;
import io.gitee.aop.DynamicNameAspect;
import io.gitee.aop.ExportExcelReturnValueHandler;
import io.gitee.aop.ImportExcelArgumentResolver;
import io.gitee.config.DictServiceConfiguration;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.handle.ManySheetWriteHandler;
import io.gitee.handle.SheetWriteHandler;
import io.gitee.handle.SingleSheetWriteHandler;
import io.gitee.mapping.ExcelMappingContext;
import io.gitee.processor.NameProcessor;
import io.gitee.processor.NameSpelExpressionProcessor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.ui.ModelMap;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.context.request.WebRequestInterceptor;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.HandlerMethodReturnValueHandler;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

import java.util.ArrayList;
import java.util.List;

/**
 * 配置初始化
 * <p>
 * 核心引擎与字典配置在 Web 和非 Web Spring Boot 应用中均自动生效；
 * Spring MVC 注解解析器、返回值处理器与清理拦截器仅在 Servlet Web 环境下启用。
 * </p>
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29 16:03
 */
@AutoConfiguration
@Import({ExcelHandlerConfiguration.class, DictServiceConfiguration.class})
@EnableConfigurationProperties(ExcelConfigProperties.class)
public class ExportExcelAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(RequestMappingHandlerAdapter.class)
    static class WebMvcConfiguration implements SmartInitializingSingleton, WebMvcConfigurer {

        private final ObjectProvider<RequestMappingHandlerAdapter> requestMappingHandlerAdapterProvider;

        private final ObjectProvider<ExportExcelReturnValueHandler> exportExcelReturnValueHandlerProvider;

        private final ObjectProvider<ImportExcelArgumentResolver> importExcelArgumentResolverProvider;

        WebMvcConfiguration(ObjectProvider<RequestMappingHandlerAdapter> requestMappingHandlerAdapterProvider,
                            ObjectProvider<ExportExcelReturnValueHandler> exportExcelReturnValueHandlerProvider,
                            ObjectProvider<ImportExcelArgumentResolver> importExcelArgumentResolverProvider) {
            this.requestMappingHandlerAdapterProvider = requestMappingHandlerAdapterProvider;
            this.exportExcelReturnValueHandlerProvider = exportExcelReturnValueHandlerProvider;
            this.importExcelArgumentResolverProvider = importExcelArgumentResolverProvider;
        }

        @Bean
        @ConditionalOnMissingBean
        public NameProcessor nameProcessor() {
            return new NameSpelExpressionProcessor();
        }

        @Bean
        @ConditionalOnMissingBean
        public DynamicNameAspect dynamicNameAspect(NameProcessor nameProcessor) {
            return new DynamicNameAspect(nameProcessor);
        }

        @Bean
        @ConditionalOnMissingBean
        @Order(1)
        public ManySheetWriteHandler manySheetWriteHandler(ExcelConfigProperties configProperties,
                                                           ObjectProvider<List<Converter<?>>> converterProvider,
                                                           WriterBuilderEnhancer writerBuilderEnhancer) {
            return new ManySheetWriteHandler(configProperties, converterProvider, writerBuilderEnhancer);
        }

        @Bean
        @ConditionalOnMissingBean
        @Order(2)
        public SingleSheetWriteHandler singleSheetWriteHandler(ExcelConfigProperties configProperties,
                                                               ObjectProvider<List<Converter<?>>> converterProvider,
                                                               WriterBuilderEnhancer writerBuilderEnhancer) {
            return new SingleSheetWriteHandler(configProperties, converterProvider, writerBuilderEnhancer);
        }

        @Bean
        @ConditionalOnMissingBean
        public ExportExcelReturnValueHandler responseExcelReturnValueHandler(List<SheetWriteHandler> sheetWriteHandlerList) {
            return new ExportExcelReturnValueHandler(sheetWriteHandlerList);
        }

        @Bean
        @ConditionalOnMissingBean
        public ImportExcelArgumentResolver importExcelArgumentResolver() {
            return new ImportExcelArgumentResolver();
        }

        /**
         * 请求结束时兜底清理 ExcelMappingContext，防止 Controller 抛异常未走到 ReturnValueHandler 时泄漏 ThreadLocal。
         * 使用 WebRequestInterceptor 避免直接引用 javax.servlet / jakarta.servlet，同时兼容 Spring Boot 2.x 与 3.x。
         */
        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addWebRequestInterceptor(new WebRequestInterceptor() {
                @Override
                public void preHandle(WebRequest request) {
                }

                @Override
                public void postHandle(WebRequest request, ModelMap model) {
                }

                @Override
                public void afterCompletion(WebRequest request, Exception ex) {
                    ExcelMappingContext.clear();
                }
            });
        }

        @Override
        public void afterSingletonsInstantiated() {
            RequestMappingHandlerAdapter requestMappingHandlerAdapter = requestMappingHandlerAdapterProvider.getIfAvailable();
            if (requestMappingHandlerAdapter == null) {
                return;
            }
            ExportExcelReturnValueHandler returnValueHandler = exportExcelReturnValueHandlerProvider.getIfAvailable();
            if (returnValueHandler != null) {
                List<HandlerMethodReturnValueHandler> returnValueHandlers = requestMappingHandlerAdapter
                        .getReturnValueHandlers();
                List<HandlerMethodReturnValueHandler> newHandlers = new ArrayList<>();
                newHandlers.add(returnValueHandler);
                if (returnValueHandlers != null) {
                    newHandlers.addAll(returnValueHandlers);
                }
                requestMappingHandlerAdapter.setReturnValueHandlers(newHandlers);
            }

            List<HandlerMethodArgumentResolver> argumentResolvers = requestMappingHandlerAdapter.getArgumentResolvers();
            List<HandlerMethodArgumentResolver> resolverList = new ArrayList<>();
            ImportExcelArgumentResolver resolver = importExcelArgumentResolverProvider.getIfAvailable();
            resolverList.add(resolver != null ? resolver : new ImportExcelArgumentResolver());
            if (argumentResolvers != null) {
                resolverList.addAll(argumentResolvers);
            }
            requestMappingHandlerAdapter.setArgumentResolvers(resolverList);
        }
    }
}
