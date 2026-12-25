package io.gitee.aop;

import io.gitee.annotation.ExportExcel;
import io.gitee.processor.NameProcessor;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 导出 Excel 动态文件名解析切面
 * <p>
 * 在执行标注了 {@link ExportExcel} 的控制器方法前拦截，通过 {@link NameProcessor} 解析 SpEL 文件名表达式，
 * 并将最终文件名存入当前请求属性供 {@link io.gitee.handle.AbstractSheetWriteHandler} 读取。
 * </p>
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
@Aspect
@RequiredArgsConstructor
public class DynamicNameAspect {
    /**
     * 请求属性中保存已解析 Excel 文件名的 Key
     */
    public static final String EXCEL_NAME_KEY = "__EXCEL_NAME_KEY__";

    private final NameProcessor processor;

    /**
     * 前置拦截 @ExportExcel 方法，解析动态文件名并写入 RequestAttributes
     */
    @Before("@annotation(excel)")
    public void around(JoinPoint point, ExportExcel excel) {
        MethodSignature ms = (MethodSignature) point.getSignature();

        String name = excel.name();
        // 当配置的 excel 名称为空时，取当前时间
        if (!StringUtils.hasText(name)) {
            name = LocalDateTime.now().toString();
        } else {
            name = processor.doDetermineName(point.getArgs(), ms.getMethod(), excel.name());
        }

        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (requestAttributes != null) {
            requestAttributes.setAttribute(EXCEL_NAME_KEY, name, RequestAttributes.SCOPE_REQUEST);
        }
    }
}
