package io.gitee.aop;

import io.gitee.annotation.ExportExcel;
import io.gitee.annotation.ExportProgress;
import io.gitee.handle.SheetWriteHandler;
import io.gitee.mapping.ExcelMappingContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.MethodParameter;
import org.springframework.util.Assert;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.method.support.HandlerMethodReturnValueHandler;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

/**
 * Spring MVC {@link ExportExcel} 返回值处理器
 * <p>
 * 拦截带有 {@link ExportExcel} 注解的 Controller 方法返回值，匹配对应的 {@link SheetWriteHandler}
 * 将返回数据流式写入 HTTP 响应，并在导出结束后自动清理当前线程的 {@link ExcelMappingContext}。
 * </p>
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
@Slf4j
@RequiredArgsConstructor
public class ExportExcelReturnValueHandler implements HandlerMethodReturnValueHandler {
    private final List<SheetWriteHandler> sheetWriteHandlerList;

    /**
     * 导出进度注解的请求属性 Key
     */
    public static final String EXPORT_PROGRESS_KEY = "EXPORT_PROGRESS";


    /**
     * 只处理@ExportExcel 声明的方法
     *
     * @param parameter 方法签名
     * @return 是否处理
     */
    @Override
    public boolean supportsReturnType(MethodParameter parameter) {
        return parameter.getMethodAnnotation(ExportExcel.class) != null;
    }

    /**
     * 处理逻辑
     *
     * @param o                返回参数
     * @param parameter        方法签名
     * @param mavContainer     上下文容器
     * @param nativeWebRequest 上下文
     * @throws Exception 处理异常
     */
    @Override
    public void handleReturnValue(Object o, MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest nativeWebRequest) {
        /* check */
        Object response = nativeWebRequest.getNativeResponse();
        Assert.state(response != null, "No HttpServletResponse");
        ExportExcel responseExcel = parameter.getMethodAnnotation(ExportExcel.class);
        Assert.state(responseExcel != null, "No @ResponseExcel");
        mavContainer.setRequestHandled(true);

        // 获取 @ExportProgress 注解并保存到请求属性中
        ExportProgress exportProgress = parameter.getMethodAnnotation(ExportProgress.class);
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (exportProgress != null && exportProgress.enabled() && requestAttributes != null) {
            requestAttributes.setAttribute(EXPORT_PROGRESS_KEY, exportProgress, RequestAttributes.SCOPE_REQUEST);
        }

        try {
            sheetWriteHandlerList.stream().filter(handler -> handler.support(o)).findFirst()
                    .ifPresent(handler -> handler.export(o, response, responseExcel));
        } finally {
            ExcelMappingContext.clear();
        }
    }
}
