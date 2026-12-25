package io.gitee;

import io.gitee.aop.DynamicNameAspect;
import io.gitee.aop.ExportExcelReturnValueHandler;
import io.gitee.aop.ImportExcelArgumentResolver;
import io.gitee.config.DictServiceConfiguration;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.processor.NameProcessor;
import io.gitee.processor.NameSpelExpressionProcessor;
import org.springframework.beans.factory.InitializingBean;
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
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.HandlerMethodReturnValueHandler;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

import java.util.ArrayList;
import java.util.List;

/**
 * 配置初始化
 * <p>
 * 核心引擎与字典配置在 Web 和非 Web Spring Boot 应用中均自动生效；
 * Spring MVC 注解解析器与返回值处理器仅在 Servlet Web 环境下启用。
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
    static class WebMvcConfiguration implements InitializingBean, SmartInitializingSingleton {

        private final RequestMappingHandlerAdapter requestMappingHandlerAdapter;

        private final ExportExcelReturnValueHandler exportExcelReturnValueHandler;

        private final ObjectProvider<ImportExcelArgumentResolver> importExcelArgumentResolverProvider;

        WebMvcConfiguration(RequestMappingHandlerAdapter requestMappingHandlerAdapter,
                            ExportExcelReturnValueHandler exportExcelReturnValueHandler,
                            ObjectProvider<ImportExcelArgumentResolver> importExcelArgumentResolverProvider) {
            this.requestMappingHandlerAdapter = requestMappingHandlerAdapter;
            this.exportExcelReturnValueHandler = exportExcelReturnValueHandler;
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
        public ImportExcelArgumentResolver importExcelArgumentResolver() {
            return new ImportExcelArgumentResolver();
        }

        @Override
        public void afterPropertiesSet() {
            List<HandlerMethodReturnValueHandler> returnValueHandlers = requestMappingHandlerAdapter
                    .getReturnValueHandlers();
            List<HandlerMethodReturnValueHandler> newHandlers = new ArrayList<>();
            newHandlers.add(exportExcelReturnValueHandler);
            if (returnValueHandlers != null) {
                newHandlers.addAll(returnValueHandlers);
            }
            requestMappingHandlerAdapter.setReturnValueHandlers(newHandlers);
        }

        @Override
        public void afterSingletonsInstantiated() {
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
