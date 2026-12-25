package io.gitee.processor;

import java.lang.reflect.Method;

/**
 * 导出 Excel 动态文件名解析器接口
 * <p>
 * 用于根据控制器方法签名与实参动态计算 {@code @ExportExcel(name = "...")} 中的文件名表达式。
 * </p>
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
public interface NameProcessor {

    /**
     * 解析最终导出的 Excel 文件名称（不含扩展名）
     *
     * @param args   控制器方法运行期实参数组
     * @param method 被拦截的控制器方法
     * @param key    原始文件名或表达式文本
     * @return 解析后的文件名称
     */
    String doDetermineName(Object[] args, Method method, String key);
}
