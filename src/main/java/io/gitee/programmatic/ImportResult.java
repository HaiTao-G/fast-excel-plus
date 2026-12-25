package io.gitee.programmatic;

import io.gitee.vo.ErrorMessage;
import lombok.Getter;

import java.util.Collections;
import java.util.List;

/**
 * 编程式 Excel 导入结果，同时包含校验通过的数据列表和校验失败的错误信息列表
 *
 * @param <T> 目标数据类型
 * @author HaiTao_G
 * @since 2.1.0
 */
@Getter
public class ImportResult<T> {

    /** 校验通过的有效数据行列表 */
    private final List<T> data;
    /** 校验未通过的行级错误明细列表 */
    private final List<ErrorMessage> errors;

    /**
     * 构造导入解析结果对象
     *
     * @param data   校验通过的数据集合
     * @param errors 校验错误集合
     */
    public ImportResult(List<T> data, List<ErrorMessage> errors) {
        this.data = data != null ? data : Collections.emptyList();
        this.errors = errors != null ? errors : Collections.emptyList();
    }

    /**
     * 是否存在校验错误
     */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /**
     * 校验通过的数据条数
     */
    public int getSuccessCount() {
        return data.size();
    }

    /**
     * 校验失败的行数
     */
    public int getErrorCount() {
        return errors.size();
    }
}
