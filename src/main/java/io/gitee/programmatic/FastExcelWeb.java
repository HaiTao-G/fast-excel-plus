package io.gitee.programmatic;

import io.gitee.kit.ServletBridge;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.Objects;
import java.util.UUID;

/**
 * 编程式 Excel Web 适配工具
 * <p>
 * 通过 {@link ServletBridge} 反射桥接 Servlet 响应对象，避免核心类 {@link FastExcelPlus} 与 {@link ExcelExportEngine}
 * 在 Spring Boot 3.x / 4.x (jakarta.servlet) 环境下产生类加载兼容问题。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
public final class FastExcelWeb {

    private FastExcelWeb() {
    }

    /**
     * 使用编程式 Builder 导出到 HttpServletResponse（兼容 javax.servlet 与 jakarta.servlet），自动设置下载响应头
     */
    public static void writeTo(FastExcelPlus.FastExcelPlusBuilder builder, Object response) throws IOException {
        Objects.requireNonNull(builder, "FastExcelPlusBuilder must not be null");
        Objects.requireNonNull(response, "HttpServletResponse must not be null");

        ExportConfig config = builder.buildExportConfig();
        ExcelExportEngine engine = builder.resolveExportEngine();
        export(engine, config, response);
    }

    /**
     * 使用默认引擎导出到 HttpServletResponse（兼容 javax.servlet 与 jakarta.servlet），自动设置下载响应头
     */
    public static void export(ExportConfig config, Object response) throws IOException {
        export(FastExcelPlus.getDefaultExportEngine(), config, response);
    }

    /**
     * 使用指定引擎导出到 HttpServletResponse（兼容 javax.servlet 与 jakarta.servlet），自动设置下载响应头
     */
    public static void export(ExcelExportEngine engine, ExportConfig config, Object response) throws IOException {
        Objects.requireNonNull(engine, "ExcelExportEngine must not be null");
        Objects.requireNonNull(config, "ExportConfig must not be null");
        Objects.requireNonNull(response, "HttpServletResponse must not be null");

        String fileName = config.getFileName() != null ? config.getFileName() : UUID.randomUUID().toString();
        String fullFileName = URLEncoder.encode(fileName, "UTF-8").replaceAll("\\+", "%20") + config.getSuffix().getValue();
        String contentType = MediaTypeFactory.getMediaType(fullFileName)
                .map(MediaType::toString)
                .orElse("application/vnd.ms-excel");
        ServletBridge.setContentType(response, contentType);
        ServletBridge.setCharacterEncoding(response, "utf-8");
        ServletBridge.setHeader(response, HttpHeaders.CONTENT_DISPOSITION, "attachment;filename*=utf-8''" + fullFileName);
        ServletBridge.setHeader(response, HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION);

        engine.export(config, ServletBridge.getOutputStream(response));
    }
}
