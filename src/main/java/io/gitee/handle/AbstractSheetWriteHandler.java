package io.gitee.handle;

import cn.idev.excel.converters.Converter;
import io.gitee.annotation.ExportExcel;
import io.gitee.annotation.ExportProgress;
import io.gitee.annotation.Sheet;
import io.gitee.aop.DynamicNameAspect;
import io.gitee.aop.ExportExcelReturnValueHandler;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.head.I18nHeaderCellWriteHandler;
import io.gitee.kit.ExcelException;
import io.gitee.kit.ServletBridge;
import io.gitee.listener.ExportProgressListener;
import io.gitee.programmatic.ExcelExportEngine;
import io.gitee.programmatic.ExportConfig;
import io.gitee.programmatic.SheetConfig;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * 注解模式 Sheet 写入处理器基类
 * <p>
 * 负责解析 HTTP 下载响应头与 {@link ExportExcel} 注解配置，并统一委托给 {@link ExcelExportEngine} 执行导出。
 * </p>
 *
 * @author HaiTao_G
 * @version 2.1.0
 * @since 2021/3/29
 */
@Slf4j
@RequiredArgsConstructor
public abstract class AbstractSheetWriteHandler implements SheetWriteHandler, ApplicationContextAware {

    private final ExcelConfigProperties configProperties;

    private final ObjectProvider<List<Converter<?>>> converterProvider;

    private final WriterBuilderEnhancer excelWriterBuilderEnhance;

    private ApplicationContext applicationContext;

    @Getter
    @Setter
    @Autowired(required = false)
    private I18nHeaderCellWriteHandler i18nHeaderCellWriteHandler;

    @Getter
    @Setter
    @Autowired(required = false)
    private ExcelExportEngine excelExportEngine;

    /**
     * 校验 @ExportExcel 注解的 Sheet 配置是否合法
     */
    @Override
    public void check(ExportExcel responseExcel) {
        if (responseExcel.sheets().length == 0) {
            throw new ExcelException("@ResponseExcel sheet 配置不合法");
        }
    }

    /**
     * 解析下载文件名、设置 HTTP 下载响应头并触发 Excel 数据写出
     */
    @Override
    @SneakyThrows(UnsupportedEncodingException.class)
    public void export(Object o, Object response, ExportExcel responseExcel) {
        check(responseExcel);
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        String name = requestAttributes != null
                ? (String) requestAttributes.getAttribute(DynamicNameAspect.EXCEL_NAME_KEY, RequestAttributes.SCOPE_REQUEST)
                : null;
        if (name == null || name.isEmpty()) {
            name = !responseExcel.name().isEmpty() ? responseExcel.name() : UUID.randomUUID().toString();
        }
        String fileName = String.format("%s%s", URLEncoder.encode(name, "UTF-8").replaceAll("\\+", "%20"),
                responseExcel.suffix().getValue());
        String contentType = MediaTypeFactory.getMediaType(fileName).map(MediaType::toString)
                .orElse("application/vnd.ms-excel");
        ServletBridge.setContentType(response, contentType);
        ServletBridge.setCharacterEncoding(response, "utf-8");
        ServletBridge.setHeader(response, HttpHeaders.CONTENT_DISPOSITION, "attachment;filename*=utf-8''" + fileName);
        ServletBridge.setHeader(response, HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION);
        write(o, response, responseExcel);
    }

    /**
     * 统一委托给 {@link ExcelExportEngine} 执行导出，消除注解模式与编程式模式的重复逻辑
     *
     * @param sheetDataList 每个 Sheet 对应的数据列表
     * @param response      HttpServletResponse (javax.servlet 或 jakarta.servlet)
     * @param responseExcel @ExportExcel 注解
     */
    @SneakyThrows(IOException.class)
    protected void exportWithEngine(List<List<?>> sheetDataList, Object response, ExportExcel responseExcel) {
        ExportConfig config = ExportConfig.fromAnnotation(responseExcel);
        Sheet[] sheets = responseExcel.sheets();
        for (int i = 0; i < sheets.length; i++) {
            List<?> data = (sheetDataList != null && i < sheetDataList.size()) ? sheetDataList.get(i) : Collections.emptyList();
            config.getSheets().add(SheetConfig.fromAnnotation(sheets[i], data));
        }

        // 组装 @ExportProgress 配置
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (requestAttributes != null) {
            ExportProgress exportProgress = (ExportProgress) requestAttributes.getAttribute(
                    ExportExcelReturnValueHandler.EXPORT_PROGRESS_KEY, RequestAttributes.SCOPE_REQUEST);
            if (exportProgress != null && exportProgress.enabled()) {
                try {
                    ExportProgressListener listener = applicationContext != null
                            ? applicationContext.getBean(exportProgress.listener())
                            : BeanUtils.instantiateClass(exportProgress.listener());
                    config.setProgressListener(listener);
                    config.setProgressInterval(exportProgress.interval());
                } catch (Exception e) {
                    throw new ExcelException("Failed to create progress listener: " + e.getMessage());
                }
            }
        }

        // 兼容旧版 WriterBuilderEnhancer.enhanceExcel(builder, response, responseExcel, templatePath)
        String templatePath = configProperties.getTemplatePath();
        config.setWriterBuilderCustomizer(builder ->
                excelWriterBuilderEnhance.enhanceExcel(builder, response, responseExcel, templatePath));

        resolveEngine().export(config, ServletBridge.getOutputStream(response));
    }

    private ExcelExportEngine resolveEngine() {
        if (excelExportEngine != null) {
            return excelExportEngine;
        }
        ExcelExportEngine engine = new ExcelExportEngine(
                configProperties,
                converterProvider.getIfAvailable(Collections::emptyList),
                excelWriterBuilderEnhance);
        if (applicationContext != null) {
            engine.setApplicationContext(applicationContext);
        }
        engine.setI18nHeaderCellWriteHandler(i18nHeaderCellWriteHandler);
        return engine;
    }

    /**
     * 注入 Spring 应用上下文（用于获取进度监听器等容器 Bean）
     */
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }
}
