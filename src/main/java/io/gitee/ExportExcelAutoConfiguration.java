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

    /**
     * Servlet Web 环境专属 MVC 配置（仅在存在 Spring MVC 时生效）
     */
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

        /**
         * 注册默认 SpEL 动态文件名解析器
         */
        @Bean
        @ConditionalOnMissingBean
        public NameProcessor nameProcessor() {
            return new NameSpelExpressionProcessor();
        }

        /**
         * 注册 @ExportExcel 动态文件名解析切面（仅在宿主引入 AspectJ 时启用：
         * Spring Boot 2.x/3.x 为 spring-boot-starter-aop，Spring Boot 4.x 为 spring-boot-starter-aspectj）
         */
        @Configuration(proxyBeanMethods = false)
        @ConditionalOnClass(name = "org.aspectj.lang.annotation.Aspect")
        static class DynamicNameAspectConfiguration {

            @Bean
            @ConditionalOnMissingBean
            public DynamicNameAspect dynamicNameAspect(NameProcessor nameProcessor) {
                return new DynamicNameAspect(nameProcessor);
            }
        }

        /**
         * 注册多 Sheet（嵌套 List 返回值）写入处理器
         */
        @Bean
        @ConditionalOnMissingBean
        @Order(1)
        public ManySheetWriteHandler manySheetWriteHandler(ExcelConfigProperties configProperties,
                                                           ObjectProvider<List<Converter<?>>> converterProvider,
                                                           WriterBuilderEnhancer writerBuilderEnhancer) {
            return new ManySheetWriteHandler(configProperties, converterProvider, writerBuilderEnhancer);
        }

        /**
         * 注册单 Sheet（普通 List 返回值）写入处理器
         */
        @Bean
        @ConditionalOnMissingBean
        @Order(2)
        public SingleSheetWriteHandler singleSheetWriteHandler(ExcelConfigProperties configProperties,
                                                               ObjectProvider<List<Converter<?>>> converterProvider,
                                                               WriterBuilderEnhancer writerBuilderEnhancer) {
            return new SingleSheetWriteHandler(configProperties, converterProvider, writerBuilderEnhancer);
        }

        /**
         * 注册 @ExportExcel 控制器返回值处理器
         */
        @Bean
        @ConditionalOnMissingBean
        public ExportExcelReturnValueHandler responseExcelReturnValueHandler(List<SheetWriteHandler> sheetWriteHandlerList) {
            return new ExportExcelReturnValueHandler(sheetWriteHandlerList);
        }

        /**
         * 注册 @ImportExcel 控制器方法参数解析器
         */
        @Bean
        @ConditionalOnMissingBean
        public ImportExcelArgumentResolver importExcelArgumentResolver() {
            return new ImportExcelArgumentResolver();
        }

        /**
         * 请求结束时兜底清理 ExcelMappingContext，防止 Controller 抛异常未走到 ReturnValueHandler 时泄漏 ThreadLocal。
         * 使用 WebRequestInterceptor 避免直接引用 javax.servlet / jakarta.servlet，同时兼容 Spring Boot 2.x / 3.x / 4.x。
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
