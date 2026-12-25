package io.gitee.handle;

import cn.idev.excel.write.handler.RowWriteHandler;
import cn.idev.excel.write.handler.WorkbookWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteTableHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.listener.ExportProgressListener;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Row;

/**
 * Excel 导出进度监听处理器
 * <p>
 * 保证 {@code onStart} 与 {@code onComplete} 最多各触发一次，百分比上限 100%，
 * 并在实际行数少于预期或为 0 时通过 {@code afterWorkbookDispose} 兜底收尾。
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-15
 */
@Slf4j
public class ProgressWriteHandler implements RowWriteHandler, WorkbookWriteHandler {

    private final ExportProgressListener listener;
    private final int totalRows;
    private final int interval;
    private final String sheetName;

    private int currentRow = 0;
    private boolean started = false;
    private boolean completed = false;

    /**
     * 构造导出进度写入处理器
     *
     * @param listener  导出进度回调接口
     * @param totalRows 预期总数据行数
     * @param interval  触发 onProgress 的行数间隔
     * @param sheetName 当前 Sheet 名称
     */
    public ProgressWriteHandler(ExportProgressListener listener, int totalRows, int interval, String sheetName) {
        this.listener = listener;
        this.totalRows = Math.max(0, totalRows);
        this.interval = interval;
        this.sheetName = sheetName;
    }

    /**
     * 每行数据写出后更新已处理行数并按间隔触发 {@code onStart} / {@code onProgress} / {@code onComplete}
     */
    @Override
    public void afterRowDispose(WriteSheetHolder writeSheetHolder, WriteTableHolder writeTableHolder,
                                Row row, Integer relativeRowIndex, Boolean isHead) {
        if (listener == null || Boolean.TRUE.equals(isHead) || completed) {
            return;
        }
        try {
            if (!started) {
                started = true;
                listener.onStart(totalRows, sheetName);
            }

            currentRow++;

            if (interval > 0 && currentRow % interval == 0) {
                double percentage = totalRows > 0 ? Math.min(100.0, currentRow * 100.0 / totalRows) : 100.0;
                listener.onProgress(currentRow, totalRows, percentage, sheetName);
            }

            if (totalRows > 0 && currentRow >= totalRows) {
                completed = true;
                listener.onComplete(totalRows, sheetName);
            }
        } catch (Exception e) {
            notifyError(e);
        }
    }

    /**
     * 工作簿关闭时兜底触发 {@code onComplete}（防止空数据或实际写出行数少于预期时遗漏完成通知）
     */
    @Override
    public void afterWorkbookDispose(WriteWorkbookHolder writeWorkbookHolder) {
        if (listener == null || completed) {
            return;
        }
        try {
            if (!started) {
                started = true;
                listener.onStart(totalRows, sheetName);
            }
            completed = true;
            listener.onComplete(currentRow, sheetName);
        } catch (Exception e) {
            notifyError(e);
        }
    }

    private void notifyError(Exception e) {
        log.error("Error in progress callback", e);
        try {
            listener.onError(e, sheetName);
        } catch (Exception ex) {
            log.error("Error in error callback", ex);
        }
    }
}
