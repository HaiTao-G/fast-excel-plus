package io.gitee.aop;

import io.gitee.annotation.ImportExcel;
import io.gitee.annotation.ImportProgress;
import io.gitee.kit.ServletBridge;
import io.gitee.listener.ImportProgressListener;
import io.gitee.programmatic.ExcelImportEngine;
import io.gitee.programmatic.FastExcelPlus;
import io.gitee.programmatic.ImportConfig;
import io.gitee.programmatic.ImportResult;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartRequest;

import java.io.InputStream;
import java.util.List;

/**
 * Spring MVC @ImportExcel 参数解析器
 * <p>
 * 内部统一委托给 {@link ExcelImportEngine} 执行解析，与编程式导入共用一套核心引擎。
 * </p>
 *
 * @author HaiTao_G
 */
@Slf4j
public class ImportExcelArgumentResolver implements HandlerMethodArgumentResolver, ApplicationContextAware {

    private ApplicationContext applicationContext;

    @Autowired(required = false)
    private ExcelImportEngine excelImportEngine;

    /**
     * 仅支持标注了 {@link ImportExcel} 注解的控制器方法参数
     */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(ImportExcel.class);
    }

    /**
     * 从上传请求（MultipartFile 或原始请求体流）中读取并解析 Excel 为目标 {@code List<T>}，
     * 同时将行级校验错误绑定至 {@link BindingResult} 及请求属性 {@code excelErrors}
     */
    @Override
    @SneakyThrows(Exception.class)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer modelAndViewContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory webDataBinderFactory) {
        Class<?> parameterType = parameter.getParameterType();
        if (!parameterType.isAssignableFrom(List.class)) {
            throw new IllegalArgumentException(
                    "Excel upload request resolver error, @RequestExcel parameter is not List " + parameterType);
        }

        ImportExcel importExcel = parameter.getParameterAnnotation(ImportExcel.class);
        if (importExcel == null) {
            throw new IllegalStateException("Missing @ImportExcel annotation on parameter: " + parameter.getParameterName());
        }

        Class<?> excelModelClass = ResolvableType.forMethodParameter(parameter).getGeneric(0).resolve();
        if (excelModelClass == null) {
            throw new IllegalArgumentException(
                    "@ImportExcel List parameter must declare a concrete generic element type: " + parameter);
        }

        MultipartRequest multipartRequest = webRequest.getNativeRequest(MultipartRequest.class);
        InputStream inputStream;
        if (multipartRequest != null) {
            MultipartFile file = multipartRequest.getFile(importExcel.fileName());
            if (file == null) {
                throw new IllegalArgumentException("Missing multipart file parameter: " + importExcel.fileName());
            }
            inputStream = file.getInputStream();
        } else {
            Object rawRequest = webRequest.getNativeRequest();
            if (rawRequest == null) {
                throw new IllegalStateException("No native HttpServletRequest available");
            }
            inputStream = ServletBridge.getInputStream(rawRequest);
        }

        ImportConfig config = new ImportConfig()
                .setDataClass(excelModelClass)
                .setIgnoreEmptyRow(importExcel.ignoreEmptyRow())
                .setImageReadMode(importExcel.imageReadMode())
                .setReadListenerClass(importExcel.readListener());

        // 处理 @ImportProgress 注解
        ImportProgress importProgress = parameter.getMethodAnnotation(ImportProgress.class);
        if (importProgress != null && importProgress.enabled()) {
            log.debug("检测到 @ImportProgress 注解，启用导入进度回调");
            ImportProgressListener progressListener = resolveProgressListener(importProgress);
            config.setProgressListener(progressListener);
            config.setProgressInterval(importProgress.interval());
        }

        ExcelImportEngine engine = excelImportEngine != null
                ? excelImportEngine : FastExcelPlus.getDefaultImportEngine();
        ImportResult<?> result;
        try (InputStream in = inputStream) {
            result = engine.importExcel(in, config);
        }

        // 校验失败的数据处理 交给 BindingResult
        WebDataBinder dataBinder = webDataBinderFactory.createBinder(webRequest, result.getErrors(), "excel");
        ModelMap model = modelAndViewContainer.getModel();
        model.put(BindingResult.MODEL_KEY_PREFIX + "excel", dataBinder.getBindingResult());

        // 将错误信息放入 request attribute，方便控制器获取
        if (result.hasErrors()) {
            webRequest.setAttribute("excelErrors", result.getErrors(), RequestAttributes.SCOPE_REQUEST);
            log.debug("Excel导入发现{}个错误行", result.getErrorCount());
        }

        return result.getData();
    }

    private ImportProgressListener resolveProgressListener(ImportProgress importProgress) {
        if (applicationContext != null) {
            try {
                return applicationContext.getBean(importProgress.listener());
            } catch (Exception e) {
                log.warn("无法从Spring容器获取进度监听器，尝试手动实例化: {}", importProgress.listener().getSimpleName());
            }
        }
        return BeanUtils.instantiateClass(importProgress.listener());
    }

    /**
     * 注入 Spring 应用上下文，用于按类型获取进度监听器 Bean
     */
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }
}
