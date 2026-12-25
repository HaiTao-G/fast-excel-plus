package io.gitee.handle;

import io.gitee.annotation.ExcelLine;
import io.gitee.kit.Validators;
import io.gitee.vo.ErrorMessage;
import io.gitee.vo.FieldError;
import cn.idev.excel.context.AnalysisContext;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Field;
import java.util.*;

/**
 * 默认的 AnalysisEventListener
 *
 * @author HaiTao_G
 */
@Slf4j
public class DefaultAnalysisEventListener extends ListAnalysisEventListener<Object> {

    private final List<Object> list = new ArrayList<>();

    private final List<ErrorMessage> errorMessageList = new ArrayList<>();

    private Long lineNum = 1L;

    /**
     * 逐行接收解析后的实体对象，执行 Bean Validation 校验；通过则填充 {@link ExcelLine} 行号并加入有效列表，失败则记录行级错误
     */
    @Override
    public void invoke(Object o, AnalysisContext analysisContext) {
        lineNum++;

        Set<FieldError> fieldErrorSet = Validators.validateToFieldErrors(o);
        if (!fieldErrorSet.isEmpty()) {
            errorMessageList.add(new ErrorMessage(lineNum, fieldErrorSet));
        } else {
            Field[] fields = o.getClass().getDeclaredFields();
            for (Field field : fields) {
                if (field.isAnnotationPresent(ExcelLine.class) && field.getType() == Long.class) {
                    try {
                        field.setAccessible(true);
                        field.set(o, lineNum);
                    } catch (IllegalAccessException e) {
                        log.error("设置行号失败: {}", e.getMessage(), e);
                    }
                }
            }
            list.add(o);
        }
    }

    /**
     * 当前 Sheet 所有数据行解析完成后的收尾回调
     */
    @Override
    public void doAfterAllAnalysed(AnalysisContext analysisContext) {
        log.debug("Excel read analysed");
    }

    /**
     * 获取所有校验通过的有效数据行列表
     */
    @Override
    public List<Object> getList() {
        return list;
    }

    /**
     * 获取所有校验未通过的行级错误消息列表
     */
    @Override
    public List<ErrorMessage> getErrors() {
        return errorMessageList;
    }

}
