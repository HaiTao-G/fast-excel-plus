package io.gitee.listener;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.context.AnalysisContext;
import cn.idev.excel.event.AnalysisEventListener;
import cn.idev.excel.exception.ExcelDataConvertException;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;
import io.gitee.mapping.MappingTypeConverter;
import io.gitee.model.ExcelReadError;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 独立容错读取监听器
 * <p>
 * 在直调 {@code FastExcel.read(...)} 时捕获类型转换等行级解析异常而不中断整体读取，
 * 支持错误上限熔断与每 500 行分批消费合法数据。
 * </p>
 *
 * @param <T> 实体数据类型
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Slf4j
public class ErrorCollectingReadListener<T> extends AnalysisEventListener<T> {

    private static final int BATCH_SIZE = 500;

    @Getter
    private final List<T> validData = new ArrayList<>();

    @Getter
    private final List<ExcelReadError> errors = new ArrayList<>();

    private final List<T> batchData = new ArrayList<>();

    private Consumer<List<T>> dataConsumer;

    private boolean continueOnError = true;

    private int maxErrors = Integer.MAX_VALUE;

    private String currentSheetName;

    private Integer currentSheetIndex;

    private Map<Integer, String> currentHeadMap;

    /** 构造默认容错读取监听器 */
    public ErrorCollectingReadListener() {
    }

    /** 构造指定合法数据分批消费回调（每 500 条触发一次）的容错读取监听器 */
    public ErrorCollectingReadListener(Consumer<List<T>> dataConsumer) {
        this.dataConsumer = dataConsumer;
    }

    /** 设置合法数据分批消费回调（每满 500 行及读取结束时触发） */
    public ErrorCollectingReadListener<T> setDataConsumer(Consumer<List<T>> dataConsumer) {
        this.dataConsumer = dataConsumer;
        return this;
    }

    /** 设置遇到单行解析/类型转换异常时是否继续读取后续行（默认 true） */
    public ErrorCollectingReadListener<T> setContinueOnError(boolean continueOnError) {
        this.continueOnError = continueOnError;
        return this;
    }

    /** 设置允许收集的最大错误条数，达到该阈值后立即抛出异常终止读取 */
    public ErrorCollectingReadListener<T> setMaxErrors(int maxErrors) {
        this.maxErrors = maxErrors;
        return this;
    }

    /** 接收单行解析成功的有效数据并按批次触发消费回调 */
    @Override
    public void invoke(T data, AnalysisContext context) {
        validData.add(data);
        batchData.add(data);
        if (batchData.size() >= BATCH_SIZE) {
            processBatch();
        }
    }

    /** 记录当前 Sheet 的表头列名映射与页签信息（用于拼装可读错误位置） */
    @Override
    public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
        currentHeadMap = headMap;
        currentSheetName = context.readSheetHolder().getSheetName();
        currentSheetIndex = context.readSheetHolder().getSheetNo();
        log.debug("Reading sheet: {} (index: {})", currentSheetName, currentSheetIndex);
    }

    /** 捕获行级解析或类型转换异常，封装为 {@link ExcelReadError} 并按阈值决定继续或熔断 */
    @Override
    public void onException(Exception exception, AnalysisContext context) throws Exception {
        Integer rowIndex = context.readRowHolder() != null ? context.readRowHolder().getRowIndex() : null;
        log.error("Error reading Excel at row {}", rowIndex, exception);

        ExcelReadError error = buildErrorFromException(exception, context, rowIndex);
        errors.add(error);

        if (!continueOnError || errors.size() >= maxErrors) {
            log.error("Stopping Excel read due to error threshold. Total errors: {}", errors.size());
            throw exception;
        }
    }

    /** 所有行读取结束后刷出尾批合法数据并输出汇总日志 */
    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        processBatch();
        log.info("Excel read completed. Valid rows: {}, Errors: {}", validData.size(), errors.size());
        if (!errors.isEmpty()) {
            log.warn("Excel read completed with {} errors:", errors.size());
            errors.forEach(error -> log.warn("  - {}", error.getFormattedMessage()));
        }
    }

    private void processBatch() {
        if (batchData.isEmpty()) {
            return;
        }
        if (dataConsumer != null) {
            try {
                dataConsumer.accept(new ArrayList<>(batchData));
            } catch (Exception e) {
                log.error("Error processing batch data", e);
            }
        }
        batchData.clear();
    }

    private ExcelReadError buildErrorFromException(Exception exception, AnalysisContext context, Integer rowIndex) {
        String sheetName = currentSheetName != null
                ? currentSheetName
                : (context.readSheetHolder() != null ? context.readSheetHolder().getSheetName() : null);
        Integer sheetIdx = currentSheetIndex != null
                ? currentSheetIndex
                : (context.readSheetHolder() != null ? context.readSheetHolder().getSheetNo() : null);

        ExcelReadError.ExcelReadErrorBuilder builder = ExcelReadError.builder()
                .sheetName(sheetName)
                .sheetIndex(sheetIdx)
                .rowIndex(rowIndex)
                .excelRowNumber(rowIndex != null ? rowIndex + 1 : null)
                .exception(exception);

        if (exception instanceof ExcelDataConvertException) {
            ExcelDataConvertException convertException = (ExcelDataConvertException) exception;
            Integer colIdx = convertException.getColumnIndex();
            builder.columnIndex(colIdx)
                    .errorType(ExcelReadError.ErrorType.TYPE_CONVERSION)
                    .errorMessage("Data type conversion failed: " + exception.getMessage());

            String colName = (currentHeadMap != null && colIdx != null) ? currentHeadMap.get(colIdx) : null;
            ExcelContentProperty prop = convertException.getExcelContentProperty();
            if (prop != null && prop.getField() != null) {
                Field field = prop.getField();
                builder.fieldName(field.getName()).expectedType(field.getType());
                if (colName == null || colName.isEmpty()) {
                    ExcelProperty ep = field.getAnnotation(ExcelProperty.class);
                    colName = (ep != null && ep.value().length > 0 && !ep.value()[0].isEmpty())
                            ? ep.value()[0] : field.getName();
                }
            }
            if (colName != null && !colName.isEmpty()) {
                builder.columnName(colName);
            }

            Object cellData = convertException.getCellData();
            if (cellData instanceof ReadCellData<?>) {
                String text = MappingTypeConverter.extractCellText((ReadCellData<?>) cellData);
                builder.cellValue(text != null ? text : cellData.toString());
            } else if (cellData != null) {
                builder.cellValue(cellData.toString());
            }
        } else {
            builder.errorType(ExcelReadError.ErrorType.UNKNOWN)
                    .errorMessage(exception.getMessage());
        }

        return builder.build();
    }

    /** 手动追加一条自定义读取错误 */
    public void addError(ExcelReadError error) {
        errors.add(error);
    }

    /** 判断读取过程中是否收集到了错误 */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /** 获取已收集到的错误总条数 */
    public int getErrorCount() {
        return errors.size();
    }

    /** 获取已成功解析的有效数据总行数 */
    public int getValidDataCount() {
        return validData.size();
    }

    /** 清空已收集的数据与错误状态（便于复用监听器实例） */
    public void clear() {
        validData.clear();
        errors.clear();
        batchData.clear();
    }
}
