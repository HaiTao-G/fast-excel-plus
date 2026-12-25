package io.gitee.handle;

import io.gitee.annotation.ExcelLine;
import io.gitee.kit.Validators;
import io.gitee.validation.CrossFieldValidators;
import io.gitee.validation.CrossFieldValidators.UniqueValidator;
import io.gitee.vo.ErrorMessage;
import io.gitee.vo.FieldError;
import cn.idev.excel.context.AnalysisContext;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Field;
import java.util.*;

/**
 * 支持跨字段校验的 AnalysisEventListener
 * <p>
 * 在 {@link DefaultAnalysisEventListener} 基础上，增加了跨字段校验功能
 * </p>
 *
 * @author HaiTao_G
 * @since 2026-01-09
 */
@Slf4j
public class CrossFieldValidationListener extends ListAnalysisEventListener<Object> {

    private final List<Object> list = new ArrayList<>();
    private final List<ErrorMessage> errorMessageList = new ArrayList<>();
    private Long lineNum = 1L;

    /**
     * 校验分组
     */
    private final Class<?>[] validationGroups;

    /**
     * 是否启用跨字段校验
     */
    private final boolean enableCrossValidation;

    /**
     * 唯一性校验器（懒加载）
     */
    private UniqueValidator uniqueValidator;
    private Class<?> dataClass;

    /**
     * 构造默认开启跨字段校验（无分组限制）的读取监听器
     */
    public CrossFieldValidationListener() {
        this(true);
    }

    /**
     * 构造指定是否开启跨字段校验的读取监听器
     */
    public CrossFieldValidationListener(boolean enableCrossValidation) {
        this(enableCrossValidation, (Class<?>[]) null);
    }

    /**
     * 构造指定跨字段校验开关与校验分组的读取监听器
     */
    public CrossFieldValidationListener(boolean enableCrossValidation, Class<?>... validationGroups) {
        this.enableCrossValidation = enableCrossValidation;
        this.validationGroups = validationGroups;
    }

    /**
     * 逐行执行单字段 Bean Validation、行内跨字段规则校验及跨行 {@code @UniqueCombination} 唯一性校验
     */
    @Override
    public void invoke(Object o, AnalysisContext analysisContext) {
        lineNum++;

        // 初始化唯一性校验器
        if (enableCrossValidation && dataClass == null) {
            dataClass = o.getClass();
            uniqueValidator = CrossFieldValidators.createUniqueValidator(dataClass);
        }

        Set<FieldError> fieldErrorSet = new HashSet<>();

        // 1. 单字段 JSR-380 / Jakarta 校验
        fieldErrorSet.addAll(Validators.validateToFieldErrors(o));

        // 2. 跨字段校验（新增）
        if (enableCrossValidation) {
            // 行内校验
            List<FieldError> crossErrors = CrossFieldValidators.validate(o, validationGroups);
            fieldErrorSet.addAll(crossErrors);

            // 跨行唯一性校验
            if (uniqueValidator != null && uniqueValidator.hasRules()) {
                List<FieldError> uniqueErrors = uniqueValidator.validate(o, lineNum.intValue(), validationGroups);
                fieldErrorSet.addAll(uniqueErrors);
            }
        }

        if (!fieldErrorSet.isEmpty()) {
            errorMessageList.add(new ErrorMessage(lineNum, fieldErrorSet));
        } else {
            // 设置行号
            setLineNumber(o);
            list.add(o);
        }
    }

    /**
     * 设置行号
     */
    private void setLineNumber(Object o) {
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
    }

    /**
     * 当前 Sheet 所有数据行读取与跨字段校验完成后的回调
     */
    @Override
    public void doAfterAllAnalysed(AnalysisContext analysisContext) {
        log.debug("Excel read analysed with cross-field validation");
    }

    /**
     * 获取所有校验通过的有效数据行列表
     */
    @Override
    public List<Object> getList() {
        return list;
    }

    /**
     * 获取所有校验未通过的行级错误明细列表
     */
    @Override
    public List<ErrorMessage> getErrors() {
        return errorMessageList;
    }

    /**
     * 重置校验器状态（用于多次导入同一文件或测试）
     */
    public void reset() {
        list.clear();
        errorMessageList.clear();
        lineNum = 1L;
        if (uniqueValidator != null) {
            uniqueValidator.reset();
        }
    }
}
