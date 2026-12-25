package io.gitee.kit;


import io.gitee.constant.FastExcelPlusCoreConstants;

/**
 * FastExcelPlus 统一运行时异常
 * <p>
 * 封装 Excel 导入、导出、模板读取、加解密及数据转换过程中产生的受检或非受检异常，自动附带框架统一提示前缀。
 * </p>
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
public class ExcelException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * 使用错误描述消息构造异常
     *
     * @param message 错误原因描述
     */
    public ExcelException(String message) {
        super(FastExcelPlusCoreConstants.FAST_EXCEL_PLUS_TIP + message);
    }

    /**
     * 使用错误描述消息与原始异常构造异常（保留完整异常因果链）
     *
     * @param message 错误原因描述
     * @param cause   底层原始异常
     */
    public ExcelException(String message, Throwable cause) {
        super(FastExcelPlusCoreConstants.FAST_EXCEL_PLUS_TIP + message, cause);
    }
}
