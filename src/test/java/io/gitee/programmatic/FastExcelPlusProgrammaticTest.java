package io.gitee.programmatic;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.context.AnalysisContext;
import io.gitee.annotation.ConditionalFormat;
import io.gitee.annotation.ExcelComment;
import io.gitee.annotation.ExcelSheetStyle;
import io.gitee.annotation.FlattenList;
import io.gitee.annotation.FlattenProperty;
import io.gitee.handle.ListAnalysisEventListener;
import io.gitee.listener.ExportProgressListener;
import io.gitee.listener.ImportProgressListener;
import io.gitee.vo.ErrorMessage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.apache.poi.ss.usermodel.Comment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import javax.validation.constraints.NotBlank;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 编程式导出与导入核心引擎单元测试
 */
class FastExcelPlusProgrammaticTest {

    // ========== 测试模型 ==========

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserRow {
        @ExcelProperty("姓名")
        @NotBlank(message = "姓名不能为空")
        private String name;

        @ExcelProperty("邮箱")
        private String email;

        private String secretToken;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderRow {
        @ExcelProperty("订单号")
        private String orderNo;

        @ExcelProperty("金额")
        private Integer amount;

        @ExcelProperty("内部备注")
        private String internalNote;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @ExcelSheetStyle(freezeRow = 1)
    public static class BaseRow {
        @ExcelProperty("ID")
        private Long id;

        private String baseInternal;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    public static class ChildRow extends BaseRow {
        @ExcelProperty("名称")
        private String title;

        public ChildRow(Long id, String baseInternal, String title) {
            super(id, baseInternal);
            this.title = title;
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CommentAndFormatRow {
        @ExcelProperty("姓名")
        @ExcelComment(headerComment = "必填姓名")
        private String name;

        @ExcelProperty("分数")
        @ConditionalFormat(type = ConditionalFormat.FormatType.ICON_SET)
        private Integer score;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItem {
        @ExcelProperty("商品")
        private String product;

        @ExcelProperty("数量")
        private Integer qty;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderWithItems {
        @ExcelProperty("订单号")
        private String orderNo;

        @FlattenList(prefix = "明细-")
        private List<OrderItem> items;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Address {
        @ExcelProperty("城市")
        private String city;

        @ExcelProperty("街道")
        private String street;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PersonWithAddress {
        @ExcelProperty("姓名")
        private String name;

        @FlattenProperty(prefix = "地址-")
        private Address address;
    }

    // ========== 导出测试 ==========

    @Test
    void testMultiSheetBuilderChainingDoesNotCreatePhantomSheet() throws Exception {
        List<UserRow> users = Collections.singletonList(new UserRow("张三", "zs@example.com", "tok"));
        List<OrderRow> orders = Collections.singletonList(new OrderRow("ORD-001", 100, "secret"));

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export()
                .sheet("用户", UserRow.class, users).sheetAutoMerge(true)
                .sheet("订单", OrderRow.class, orders, s -> s.getExcludes().add("internalNote"))
                .writeTo(bos);

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bos.toByteArray()))) {
            assertEquals(2, wb.getNumberOfSheets(), "不应额外生成空的默认 Sheet1");
            assertEquals("用户", wb.getSheetName(0));
            assertEquals("订单", wb.getSheetName(1));

            Row orderHeader = wb.getSheetAt(1).getRow(0);
            assertEquals(2, orderHeader.getPhysicalNumberOfCells());
            assertEquals("订单号", orderHeader.getCell(0).getStringCellValue());
            assertEquals("金额", orderHeader.getCell(1).getStringCellValue());
        }
    }

    @Test
    void testOnlyExcelPropertyCombinedWithSheetExcludes() throws Exception {
        List<UserRow> users = Collections.singletonList(new UserRow("李四", "ls@example.com", "secret"));

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(users)
                .sheetName("精简用户")
                .onlyExcelProperty(true)
                .sheetExcludes("email")
                .writeTo(bos);

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bos.toByteArray()))) {
            Row header = wb.getSheetAt(0).getRow(0);
            assertEquals(1, header.getPhysicalNumberOfCells(), "onlyExcelProperty 与 sheetExcludes 应同时生效而非互相覆盖");
            assertEquals("姓名", header.getCell(0).getStringCellValue());
        }
    }

    @Test
    void testSuperclassFieldAnnotationsAndSheetStyleRecognized() throws Exception {
        List<ChildRow> rows = Collections.singletonList(new ChildRow(1L, "hidden", "测试标题"));

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(rows)
                .sheetName("继承测试")
                .onlyExcelProperty(true)
                .writeTo(bos);

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bos.toByteArray()))) {
            Sheet sheet = wb.getSheetAt(0);
            Row header = sheet.getRow(0);
            assertEquals(2, header.getPhysicalNumberOfCells(), "应排除父类无 @ExcelProperty 的字段");
            List<String> headers = Arrays.asList(
                    header.getCell(0).getStringCellValue(),
                    header.getCell(1).getStringCellValue()
            );
            assertTrue(headers.contains("ID"));
            assertTrue(headers.contains("名称"));
            assertNotNull(sheet.getPaneInformation(), "应识别父类上的 @ExcelSheetStyle 冻结窗格");
            assertEquals(1, sheet.getPaneInformation().getHorizontalSplitPosition());
        }
    }

    @Test
    void testCommentAndConditionalFormatAutoRegistered() throws Exception {
        List<CommentAndFormatRow> rows = Arrays.asList(
                new CommentAndFormatRow("王五", 95),
                new CommentAndFormatRow("赵六", 60)
        );

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(rows)
                .sheetName("批注与条件格式")
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            Comment headerComment = sheet.getRow(0).getCell(0).getCellComment();
            assertNotNull(headerComment, "@ExcelComment 应自动注册并生成表头批注");
            assertEquals("必填姓名", headerComment.getString().getString());

            assertTrue(sheet.getSheetConditionalFormatting().getNumConditionalFormattings() > 0,
                    "@ConditionalFormat 应自动注册并生成条件格式规则");
        }
    }

    @Test
    void testSpecialWritePathTriggersExportProgressListener() {
        List<PersonWithAddress> rows = Arrays.asList(
                new PersonWithAddress("张三", new Address("北京", "长安街")),
                new PersonWithAddress("李四", new Address("上海", "南京路"))
        );

        AtomicBoolean started = new AtomicBoolean(false);
        AtomicBoolean completed = new AtomicBoolean(false);
        ExportProgressListener listener = new ExportProgressListener() {
            @Override
            public void onStart(int totalRows, String sheetName) {
                started.set(true);
            }

            @Override
            public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
            }

            @Override
            public void onComplete(int totalRows, String sheetName) {
                completed.set(true);
            }

            @Override
            public void onError(Exception exception, String sheetName) {
                fail("Unexpected export error: " + exception.getMessage());
            }
        };

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(rows)
                .sheetName("地址展开")
                .progressListener(listener, 1)
                .writeTo(bos);

        assertTrue(started.get(), "特殊写入路径（@FlattenProperty）也应触发导出进度 onStart");
        assertTrue(completed.get(), "特殊写入路径（@FlattenProperty）也应触发导出进度 onComplete");
    }

    // ========== 导入测试 ==========

    @Test
    void testFlattenListImportWithProgressDoesNotDuplicateRows() {
        List<OrderWithItems> orders = Arrays.asList(
                new OrderWithItems("ORD-1", Arrays.asList(
                        new OrderItem("苹果", 2),
                        new OrderItem("香蕉", 3)
                )),
                new OrderWithItems("ORD-2", Collections.singletonList(
                        new OrderItem("橙子", 5)
                ))
        );

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(orders)
                .sheetName("订单明细")
                .writeTo(bos);

        AtomicBoolean started = new AtomicBoolean(false);
        AtomicBoolean completed = new AtomicBoolean(false);
        ImportProgressListener progressListener = new ImportProgressListener() {
            @Override
            public void onStart(int totalRows, String sheetName) {
                started.set(true);
            }

            @Override
            public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
            }

            @Override
            public void onComplete(int totalRows, String sheetName) {
                completed.set(true);
            }

            @Override
            public void onError(Exception exception, String sheetName) {
                fail("Unexpected import error: " + exception.getMessage());
            }
        };

        List<OrderWithItems> imported = FastExcelPlus.read(bos.toByteArray(), OrderWithItems.class)
                .progressListener(progressListener, 1)
                .doRead();

        assertTrue(started.get());
        assertTrue(completed.get());
        assertEquals(2, imported.size(), "末条聚合对象不应被重复输出");
        assertEquals("ORD-1", imported.get(0).getOrderNo());
        assertEquals(2, imported.get(0).getItems().size(), "ORD-1 的子项不应被重复聚合");
        assertEquals("ORD-2", imported.get(1).getOrderNo());
        assertEquals(1, imported.get(1).getItems().size(), "ORD-2 的子项不应被重复聚合");
    }

    @Test
    void testProgressReadListenerWrapperDelegatesHasNext() {
        List<OrderRow> orders = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            orders.add(new OrderRow("ORD-" + i, i * 10, "note"));
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(orders).sheetName("订单").writeTo(bos);

        ListAnalysisEventListener<OrderRow> stopAfterThree = new ListAnalysisEventListener<OrderRow>() {
            private final List<OrderRow> list = new ArrayList<>();

            @Override
            public void invoke(OrderRow data, AnalysisContext context) {
                list.add(data);
            }

            @Override
            public void doAfterAllAnalysed(AnalysisContext context) {
            }

            @Override
            public boolean hasNext(AnalysisContext context) {
                return list.size() < 3;
            }

            @Override
            public List<OrderRow> getList() {
                return list;
            }

            @Override
            public List<ErrorMessage> getErrors() {
                return Collections.emptyList();
            }
        };

        ImportProgressListener noopProgress = new ImportProgressListener() {
            @Override
            public void onStart(int totalRows, String sheetName) {
            }

            @Override
            public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
            }

            @Override
            public void onComplete(int totalRows, String sheetName) {
            }

            @Override
            public void onError(Exception exception, String sheetName) {
            }
        };

        List<OrderRow> imported = FastExcelPlus.read(bos.toByteArray(), OrderRow.class)
                .readListener(stopAfterThree)
                .progressListener(noopProgress, 1)
                .doRead();

        assertEquals(3, imported.size(), "ProgressReadListenerWrapper 应正确转发 hasNext 以支持提前终止读取");
    }

    @Test
    void testPasswordProtectedExportAndImportRoundTrip() {
        List<OrderRow> orders = Arrays.asList(
                new OrderRow("SEC-1", 88, "ok"),
                new OrderRow("SEC-2", 99, "ok")
        );

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(orders)
                .sheetName("加密数据")
                .password("pass1234")
                .writeTo(bos);

        byte[] encryptedBytes = bos.toByteArray();

        assertThrows(Exception.class, () ->
                FastExcelPlus.read(encryptedBytes, OrderRow.class).doRead(),
                "未提供密码读取加密文件应抛出异常");

        List<OrderRow> imported = FastExcelPlus.read(encryptedBytes, OrderRow.class)
                .password("pass1234")
                .doRead();

        assertEquals(2, imported.size());
        assertEquals("SEC-1", imported.get(0).getOrderNo());
        assertEquals(99, imported.get(1).getAmount());
    }

    @Test
    void testStreamingBatchImport() {
        List<OrderRow> orders = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            orders.add(new OrderRow("B-" + i, i, "n"));
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(orders).sheetName("批次").writeTo(bos);

        List<Integer> batchSizes = new ArrayList<>();
        long total = FastExcelPlus.read(bos.toByteArray(), OrderRow.class)
                .doReadBatch(3, batch -> batchSizes.add(batch.size()));

        assertEquals(7L, total);
        assertEquals(Arrays.asList(3, 3, 1), batchSizes);
    }

    @Test
    void testMultiSheetImportWithPassword() {
        List<UserRow> users = Arrays.asList(
                new UserRow("用户A", "a@test.com", null),
                new UserRow("用户B", "b@test.com", null)
        );
        List<OrderRow> orders = Collections.singletonList(new OrderRow("MS-1", 500, "ok"));

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export()
                .password("multi123")
                .sheet("用户列表", UserRow.class, users)
                .sheet("订单列表", OrderRow.class, orders)
                .writeTo(bos);

        List<UserRow> readUsers = new ArrayList<>();
        List<OrderRow> readOrders = new ArrayList<>();
        AtomicInteger callbackCount = new AtomicInteger();

        FastExcelPlus.readSheets(bos.toByteArray())
                .password("multi123")
                .sheet(0, UserRow.class, res -> {
                    readUsers.addAll(res.getData());
                    callbackCount.incrementAndGet();
                })
                .sheet("订单列表", OrderRow.class, res -> {
                    readOrders.addAll(res.getData());
                    callbackCount.incrementAndGet();
                })
                .doRead();

        assertEquals(2, callbackCount.get());
        assertEquals(2, readUsers.size());
        assertEquals("用户A", readUsers.get(0).getName());
        assertEquals(1, readOrders.size());
        assertEquals("MS-1", readOrders.get(0).getOrderNo());
    }

    @Test
    void testImportResultCollectsValidationErrors() {
        List<UserRow> users = Arrays.asList(
                new UserRow("合法用户", "valid@test.com", null),
                new UserRow("", "invalid@test.com", null)
        );

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(users).sheetName("校验测试").writeTo(bos);

        ImportResult<UserRow> result = FastExcelPlus.read(bos.toByteArray(), UserRow.class)
                .doReadWithResult();

        assertEquals(1, result.getSuccessCount());
        assertTrue(result.hasErrors());
        assertEquals(1, result.getErrorCount());
        assertEquals("合法用户", result.getData().get(0).getName());
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImageAnchorRow {
        @ExcelProperty(value = "默认锚点图", index = 0, converter = io.gitee.convert.ImageStringConverter.class)
        @io.gitee.annotation.ExcelImage(width = 80, height = 60)
        private String defaultImg;

        @ExcelProperty(value = "跟随缩放图", index = 1, converter = io.gitee.convert.ImageStringConverter.class)
        @io.gitee.annotation.ExcelImage(width = 80, height = 60, anchorType = io.gitee.annotation.ExcelImage.AnchorType.MOVE_AND_RESIZE)
        private String resizeImg;
    }

    @Test
    void testImageAnchorTypesDefaultAndResize() throws Exception {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream imgBos = new ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "png", imgBos);
        String dataUri = "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(imgBos.toByteArray());

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(new ImageAnchorRow(dataUri, dataUri)))
                .sheetName("图片锚点")
                .dataClass(ImageAnchorRow.class)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFSheet sheet = wb.getSheet("图片锚点");
            assertNotNull(sheet.getDrawingPatriarch());
            org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.CTDrawing ctDrawing =
                    sheet.getDrawingPatriarch().getCTDrawing();
            assertEquals(2, ctDrawing.sizeOfTwoCellAnchorArray());

            // 默认 MOVE_DONT_RESIZE -> editAs="oneCell"，起止均在当前单元格内
            org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.CTTwoCellAnchor a0 =
                    ctDrawing.getTwoCellAnchorArray(0);
            assertEquals(org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.STEditAs.ONE_CELL, a0.getEditAs());
            assertEquals(0, a0.getFrom().getCol());
            assertEquals(0, a0.getTo().getCol());
            assertEquals(1, a0.getFrom().getRow());
            assertEquals(1, a0.getTo().getRow());

            // MOVE_AND_RESIZE -> editAs="twoCell"，右下角锚定到下一个单元格边界
            org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.CTTwoCellAnchor a1 =
                    ctDrawing.getTwoCellAnchorArray(1);
            assertEquals(org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.STEditAs.TWO_CELL, a1.getEditAs());
            assertEquals(1, a1.getFrom().getCol());
            assertEquals(2, a1.getTo().getCol());
            assertEquals(1, a1.getFrom().getRow());
            assertEquals(2, a1.getTo().getRow());
        }
    }
}
