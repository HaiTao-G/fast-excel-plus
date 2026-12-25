package io.gitee.handle;


import io.gitee.annotation.ExportExcel;

/**
 * 声明式导出（{@link ExportExcel}）工作表写入处理器顶层接口
 * <p>
 * 根据 Controller 方法返回值结构（单列表或嵌套多列表）路由并执行 HTTP 响应头设置与 Excel 写出。
 * </p>
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
public interface SheetWriteHandler {

    /**
     * 是否支持
     *
     * @param obj 返回对象
     * @return boolean
     */
    boolean support(Object obj);

    /**
     * 校验
     *
     * @param responseExcel 注解
     */
    void check(ExportExcel responseExcel);

    /**
     * 返回的对象
     *
     * @param o             obj
     * @param response      输出对象
     * @param responseExcel 注解
     */
    void export(Object o, Object response, ExportExcel responseExcel);

    /**
     * 写成对象
     *
     * @param o             obj
     * @param response      输出对象 (HttpServletResponse)
     * @param responseExcel 注解
     */
    void write(Object o, Object response, ExportExcel responseExcel);
}
