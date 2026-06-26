package io.gitee.programmatic;

import io.gitee.annotation.ExcelChart.ChartType;
import io.gitee.annotation.ExcelChart.LegendPosition;
import lombok.Data;

/**
 * 图表配置 - 对标 @ExcelChart 注解
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
@Data
public class ChartConfig {

    private String title = "";
    private boolean enabled = true;
    private ChartType type = ChartType.LINE;
    private String xAxisField = "";
    private String[] yAxisFields = {};
    private int startRow = 0;
    private int startColumn = 0;
    private int endRow = 15;
    private int endColumn = 10;
    private String xAxisTitle = "";
    private String yAxisTitle = "";
    private boolean showLegend = true;
    private LegendPosition legendPosition = LegendPosition.BOTTOM;
}
