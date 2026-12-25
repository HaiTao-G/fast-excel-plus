package io.gitee.config;

import io.gitee.convert.DictConverter;
import io.gitee.mapping.ExcelMappingContext;
import io.gitee.service.DictService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.Configuration;

/**
 * 字典服务配置类
 * <p>
 * 用于自动注入字典服务到字典转换器中
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-15
 */
@Slf4j
@Configuration
public class DictServiceConfiguration implements InitializingBean, ApplicationContextAware {

    /**
     * 用户实现的字典服务 Bean（可选）
     */
    @Autowired(required = false)
    private DictService dictService;

    /**
     * 注入 Spring 应用上下文至 {@link ExcelMappingContext}，支持从容器获取 {@code ExcelMappingProvider}
     */
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        ExcelMappingContext.setApplicationContext(applicationContext);
    }

    /**
     * 单例属性注入完成后初始化全局字典服务
     */
    @Override
    public void afterPropertiesSet() {
        init();
    }

    /**
     * 将容器中的 {@link DictService} 绑定至 {@link DictConverter}
     */
    public void init() {
        if (dictService != null) {
            DictConverter.setDictService(dictService);
            log.info("DictService 已注入到 DictConverter，字典转换功能已启用");
        } else {
            log.warn("未找到 DictService 实现，字典转换功能不可用。如需使用字典转换功能，请实现 DictService 接口并注册为 Spring Bean");
        }
    }
}

