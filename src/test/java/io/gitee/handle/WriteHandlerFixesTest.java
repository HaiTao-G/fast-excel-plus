package io.gitee.handle;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import io.gitee.annotation.*;
import io.gitee.convert.ImageStringConverter;
import io.gitee.listener.ExportProgressListener;
import io.gitee.programmatic.FastExcelPlus;
import io.gitee.util.ImageUtils;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.*;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 独立 POI WriteHandler 修复回归测试
 */
class WriteHandlerFixesTest {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MergeRow {
        @ExcelProperty("部门")
        private String dept; // 无 @ExcelMerge，作为 dependOn 目标

        @ExcelProperty("小组")
        @ExcelMerge(dependOn = {"dept"})
        private String group; // 无显式 index
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LineRow {
        private static final long serialVersionUID = 1L;

        @ExcelIgnore
        private String hidden;

        @ExcelProperty("序号")
        @ExcelLine
        private Integer lineNo;

        @ExcelProperty("名称")
        private String name;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CfRow {
        @ExcelProperty("数据条")
        @ConditionalFormat(type = ConditionalFormat.FormatType.DATA_BAR, color = "#336699")
        private Integer barVal;

        @ExcelProperty("色阶")
        @ConditionalFormat(type = ConditionalFormat.FormatType.COLOR_SCALE, minColor = "#FF0000", midColor = "#FFFF00", maxColor = "#00FF00")
        private Integer scaleVal;

        @ExcelProperty("公式")
        @ConditionalFormat(type = ConditionalFormat.FormatType.FORMULA, formula = "C2>50", fillColor = "#FFEEAA", fontColor = "#CC0000")
        private Integer formulaVal;

        @ExcelProperty("重复")
        @ConditionalFormat(type = ConditionalFormat.FormatType.DUPLICATE_VALUES, fillColor = "#FFCCCC")
        private Integer dupVal;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StyleRow {
        @ExcelProperty("分数")
        @ConditionalStyle(conditions = {
                @Condition(value = ">= 90", style = @CellStyleDef(foregroundColor = "#00FF00", bold = true))
        })
        private Integer score;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @ExcelSheetStyle(autoFilter = true, freezeRow = 1)
    public static class SheetStyleRow {
        @ExcelProperty("A")
        private String a;
        @ExcelProperty("B")
        private String b;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidationRow {
        @ExcelProperty("年龄")
        @ExcelValidation(type = ValidationType.FORMULA, formula = "{current_cell}>=18", showErrorBox = false, errorMessage = "建议满18岁")
        private Integer age;

        @ExcelProperty("时间")
        @ExcelValidation(type = ValidationType.TIME)
        private String time;
    }

    @Test
    void testMergeCellWithoutExplicitIndexAndNonMergedDependOn() throws Exception {
        List<MergeRow> rows = Arrays.asList(
                new MergeRow("研发", "后端"),
                new MergeRow("研发", "后端"),
                new MergeRow("市场", "后端") // 部门变了，不能和上一行合并
        );
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(rows)
                .dataClass(MergeRow.class)
                .autoMerge(true)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            assertEquals(1, sheet.getNumMergedRegions());
            assertEquals("B2:B3", sheet.getMergedRegion(0).formatAsString());
        }
    }

    @Test
    void testExcelLineWithSerialVersionUidAndIgnoredField() throws Exception {
        List<LineRow> rows = Arrays.asList(
                new LineRow("x", null, "Alice"),
                new LineRow("y", null, "Bob")
        );
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(rows)
                .dataClass(LineRow.class)
                .writeTo(bos);

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bos.toByteArray()))) {
            org.apache.poi.ss.usermodel.Sheet sheet = wb.getSheetAt(0);
            assertEquals(1.0, sheet.getRow(1).getCell(0).getNumericCellValue());
            assertEquals("Alice", sheet.getRow(1).getCell(1).getStringCellValue());
            assertEquals(2.0, sheet.getRow(2).getCell(0).getNumericCellValue());
        }
    }

    @Test
    void testConditionalFormatRealRulesAndSingleRow() throws Exception {
        List<CfRow> rows = Collections.singletonList(new CfRow(80, 50, 90, 10));
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(rows)
                .dataClass(CfRow.class)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            XSSFSheetConditionalFormatting cf = sheet.getSheetConditionalFormatting();
            assertEquals(4, cf.getNumConditionalFormattings(), "单行数据也不应跳过条件格式");

            // 验证 DATA_BAR 真的是 DataBar 而非 IconSet
            XSSFConditionalFormattingRule barRule = cf.getConditionalFormattingAt(0).getRule(0);
            assertNotNull(barRule.getDataBarFormatting());
            assertNull(barRule.getMultiStateFormatting());

            // 验证 COLOR_SCALE 真的是 ColorScale
            XSSFConditionalFormattingRule scaleRule = cf.getConditionalFormattingAt(1).getRule(0);
            assertNotNull(scaleRule.getColorScaleFormatting());

            // 验证 FORMULA 应用了填充色与字体色
            XSSFConditionalFormattingRule formulaRule = cf.getConditionalFormattingAt(2).getRule(0);
            assertNotNull(formulaRule.getPatternFormatting());
            assertNotNull(formulaRule.getFontFormatting());
        }
    }

    @Test
    void testConditionalStyleWorksInSxssfBeyond100Rows() throws Exception {
        List<StyleRow> rows = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            rows.add(new StyleRow(i == 0 ? 95 : 50));
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(rows)
                .dataClass(StyleRow.class)
                .inMemory(false) // SXSSF 默认 100 行窗口，第 1 行会被刷盘
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            XSSFCell firstDataCell = sheet.getRow(1).getCell(0);
            assertEquals(FillPatternType.SOLID_FOREGROUND, firstDataCell.getCellStyle().getFillPattern(),
                    "SXSSF 刷盘前的早期行也应保留条件样式");
        }
    }

    @Test
    void testSheetStyleAutoFilterUsesActualColumnCount() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(new SheetStyleRow("1", "2")))
                .dataClass(SheetStyleRow.class)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            assertNotNull(sheet.getCTWorksheet().getAutoFilter());
            assertEquals("A1:B1", sheet.getCTWorksheet().getAutoFilter().getRef());
        }
    }

    @Test
    void testValidationFormulaPlaceholderAndTimeConstraint() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(new ValidationRow(20, "10:00:00")))
                .dataClass(ValidationRow.class)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            List<XSSFDataValidation> validations = wb.getSheetAt(0).getDataValidations();
            assertEquals(2, validations.size());
            assertEquals("A2>=18", validations.get(0).getValidationConstraint().getFormula1());
            assertEquals(DataValidation.ErrorStyle.WARNING, validations.get(0).getErrorStyle());
            assertEquals(DataValidationConstraint.ValidationType.TIME,
                    validations.get(1).getValidationConstraint().getValidationType());
        }
    }

    @Test
    void testWatermarkDeduplicatesPngAcrossSheets() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export()
                .sheet("S1", SheetStyleRow.class, Collections.singletonList(new SheetStyleRow("1", "2")))
                .sheet("S2", SheetStyleRow.class, Collections.singletonList(new SheetStyleRow("3", "4")))
                .watermark(new io.gitee.programmatic.WatermarkConfig().setText("CONFIDENTIAL"))
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            assertEquals(1, wb.getAllPictures().size(), "多 Sheet 水印应复用同一份 PNG");
        }
    }

    @Test
    void testImageUtilsBlocksSsrfWhenDisabledAndAlwaysBlocksNonHttpProtocol() {
        assertTrue(ImageUtils.isAllowPrivateNetwork(), "默认应允许内网图片地址");
        assertThrows(IOException.class, () ->
                ImageUtils.downloadImageBytes("file:///etc/passwd", false, 1000, 1000));

        boolean original = ImageUtils.isAllowPrivateNetwork();
        try {
            ImageUtils.setAllowPrivateNetwork(false);
            IOException ex = assertThrows(IOException.class, () ->
                    ImageUtils.downloadImageBytes("http://127.0.0.1:8080/secret.png", false, 1000, 1000));
            assertTrue(ex.getMessage().contains("Blocked private/internal image URL host"));
        } finally {
            ImageUtils.setAllowPrivateNetwork(original);
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImageRow {
        @ExcelProperty(value = "名称", index = 0)
        private String name;

        @ExcelProperty(value = "图片", index = 1, converter = ImageStringConverter.class)
        @ExcelImage(width = 60, height = 60)
        private String imageUrl;
    }

    @Test
    void testMultiSheetExcelImageRendersOnFirstSheet() throws Exception {
        String tinyPngBase64 = "data:image/png;base64,"
                + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export()
                .sheet("主表", ImageRow.class, Collections.singletonList(new ImageRow("ModelA", tinyPngBase64)))
                .sheet("工具参数", SheetStyleRow.class, Collections.singletonList(new SheetStyleRow("1", "2")))
                .sheet("画布参数", SheetStyleRow.class, Collections.singletonList(new SheetStyleRow("3", "4")))
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            assertEquals(1, wb.getAllPictures().size(), "多 Sheet 导出时第 1 个 Sheet 的 @ExcelImage 应正常写入工作簿");
            XSSFSheet firstSheet = wb.getSheetAt(0);
            XSSFDrawing drawing = firstSheet.getDrawingPatriarch();
            assertNotNull(drawing, "第 1 个 Sheet 应包含绘图对象");
            assertEquals(1, drawing.getShapes().size(), "第 1 个 Sheet 应渲染 1 张图片");
        }
    }

    @Test
    void testProgressWriteHandlerCompletesOnce() throws Exception {
        AtomicInteger completeCount = new AtomicInteger();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Arrays.asList(new SheetStyleRow("1", "2"), new SheetStyleRow("3", "4")))
                .dataClass(SheetStyleRow.class)
                .progressListener(new ExportProgressListener() {
                    @Override
                    public void onStart(int totalRows, String sheetName) {
                    }

                    @Override
                    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
                    }

                    @Override
                    public void onComplete(int totalRows, String sheetName) {
                        completeCount.incrementAndGet();
                    }

                    @Override
                    public void onError(Exception e, String sheetName) {
                    }
                })
                .writeTo(bos);

        assertEquals(1, completeCount.get());
    }
}
