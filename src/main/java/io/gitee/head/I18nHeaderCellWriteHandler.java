package io.gitee.head;

import cn.idev.excel.metadata.Head;
import cn.idev.excel.write.handler.CellWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteTableHolder;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.util.PropertyPlaceholderHelper;

import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * 对表头进行国际化处理
 *
 * @author HaiTao_G
 */
@RequiredArgsConstructor
public class I18nHeaderCellWriteHandler implements CellWriteHandler {

    /**
     * 国际化消息源（使用自定义解析器时可为 null）
     */
    private final MessageSource messageSource;

    /**
     * 国际化翻译
     */
    private final PropertyPlaceholderHelper.PlaceholderResolver placeholderResolver;

    /**
     * 使用 Spring {@link MessageSource} 构造国际化表头处理器（按当前请求的 Locale 解析 {@code {key}} 占位符）
     */
    public I18nHeaderCellWriteHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
        this.placeholderResolver = placeholderName -> this.messageSource.getMessage(
                placeholderName, null, null, LocaleContextHolder.getLocale());
    }

    /**
     * 使用自定义函数式解析器构造国际化表头处理器（支持显式 Locale 或非 Spring 纯 Java 环境）
     */
    public I18nHeaderCellWriteHandler(UnaryOperator<String> i18nResolver) {
        this.messageSource = null;
        this.placeholderResolver = i18nResolver::apply;
    }

    /**
     * 占位符处理（未匹配到 key 时保留原文）
     */
    private final PropertyPlaceholderHelper propertyPlaceholderHelper =
            new PropertyPlaceholderHelper("{", "}", null, true);

    /**
     * 在创建表头单元格前将表头文本中的 {@code {messageKey}} 占位符替换为当前语种对应的文案
     */
    @Override
    public void beforeCellCreate(WriteSheetHolder writeSheetHolder, WriteTableHolder writeTableHolder, Row row,
                                 Head head, Integer columnIndex, Integer relativeRowIndex, Boolean isHead) {
        if (isHead != null && isHead) {
            List<String> originHeadNameList = head.getHeadNameList();
            if (CollectionUtils.isNotEmpty(originHeadNameList)) {
                // 国际化处理
                List<String> i18nHeadNames = originHeadNameList.stream()
                        .map(headName -> propertyPlaceholderHelper.replacePlaceholders(headName, placeholderResolver))
                        .collect(Collectors.toList());
                head.setHeadNameList(i18nHeadNames);
            }
        }
    }
}
