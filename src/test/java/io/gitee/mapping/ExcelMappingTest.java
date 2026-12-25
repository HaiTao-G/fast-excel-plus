package io.gitee.mapping;

import cn.idev.excel.FastExcel;
import cn.idev.excel.annotation.ExcelProperty;
import io.gitee.annotation.ExcelDict;
import io.gitee.annotation.ExcelEnum;
import io.gitee.annotation.ExcelMap;
import io.gitee.convert.DictConverter;
import io.gitee.convert.ExcelMappingConverter;
import io.gitee.enums.UnmatchedStrategy;
import io.gitee.programmatic.FastExcelPlus;
import io.gitee.service.DictService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 枚举、Map（静态/动态/Provider）、字典统一双向映射单元测试
 */
class ExcelMappingTest {

    // ========== 测试用枚举 ==========

    public enum OrderStatusEnum implements ExcelEnumValue<Integer> {
        PENDING(0, "待支付"),
        PAID(1, "已支付"),
        CANCELLED(2, "已取消");

        private final Integer code;
        private final String desc;

        OrderStatusEnum(Integer code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        @Override
        public Integer getExcelValue() {
            return code;
        }

        @Override
        public String getExcelLabel() {
            return desc;
        }
    }

    public enum PayTypeEnum implements ExcelEnumValue<String> {
        WECHAT("WX", "微信支付"),
        ALIPAY("ALI", "支付宝");

        private final String code;
        private final String label;

        PayTypeEnum(String code, String label) {
            this.code = code;
            this.label = label;
        }

        @Override
        public String getExcelValue() {
            return code;
        }

        @Override
        public String getExcelLabel() {
            return label;
        }
    }

    /**
     * 模拟无法修改的第三方/历史枚举（未实现 ExcelEnum 接口）
     */
    public enum LegacyPriorityEnum {
        LOW(10, "低"),
        HIGH(20, "高");

        private final int code;
        private final String desc;

        LegacyPriorityEnum(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public int getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }
    }

    public static class TestRegionProvider implements ExcelMappingProvider {
        static final java.util.concurrent.atomic.AtomicInteger CALL_COUNT = new java.util.concurrent.atomic.AtomicInteger();

        @Override
        public Map<?, String> getMapping(String key) {
            CALL_COUNT.incrementAndGet();
            Map<String, String> map = new LinkedHashMap<>();
            map.put("CN", "中国");
            map.put("US", "美国");
            return map;
        }
    }

    // ========== 测试模型 ==========

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FullMappingOrder {
        // 普通 String/Integer 字段（无映射注解，验证原生 Converter 透传不受影响）
        @ExcelProperty("订单号")
        private String orderNo;

        @ExcelProperty("数量")
        private Integer quantity;

        // 1. 实现 ExcelEnum 接口的枚举 + Integer 码值字段（免写 converter）
        @ExcelProperty("订单状态")
        @ExcelEnum(OrderStatusEnum.class)
        private Integer status;

        // 2. 实现 ExcelEnum 接口的枚举 + 枚举类型本身（零注解、免写 converter）
        @ExcelProperty("支付方式")
        private PayTypeEnum payType;

        // 3. 未实现接口的历史枚举（反射解析 + 缓存）
        @ExcelProperty("优先级")
        @ExcelEnum(value = LegacyPriorityEnum.class, valueField = "code", labelField = "desc")
        private Integer priority;

        // 4. 静态内联 Map（Integer 字段）
        @ExcelProperty("是否加急")
        @ExcelMap({"1=是", "0=否"})
        private Integer urgent;

        // 5. 运行时动态 Map（Long 字段）
        @ExcelProperty("所属部门")
        @ExcelMap(key = "deptMap")
        private Long deptId;

        // 6. 自定义 Provider（String 字段）
        @ExcelProperty("国家")
        @ExcelMap(key = "region", provider = TestRegionProvider.class)
        private String region;

        // 7. 兼容 @ExcelDict（免写 converter，支持 Integer/String 及特殊分隔符）
        @ExcelProperty("标签")
        @ExcelDict(dictType = "order_tag", separator = "|")
        private String tags;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StringDtoOrder {
        // 导入 DTO 字段定义为 String，枚举码值为 Integer，验证跨类型双向兼容
        @ExcelProperty("订单状态")
        @ExcelEnum(OrderStatusEnum.class)
        private String status;

        @ExcelProperty("是否启用")
        @ExcelMap(value = {"1:启用", "0:禁用"}, kvSeparator = ":")
        private Boolean enabled;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UnmatchedPolicyRow {
        @ExcelProperty("默认策略")
        @ExcelEnum(value = OrderStatusEnum.class, onUnmatched = UnmatchedStrategy.DEFAULT_VALUE, defaultValue = "99")
        private Integer statusDefault;

        @ExcelProperty("置空策略")
        @ExcelEnum(value = OrderStatusEnum.class, onUnmatched = UnmatchedStrategy.NULL)
        private Integer statusNull;

        @ExcelProperty("严格策略")
        @ExcelEnum(value = OrderStatusEnum.class, onUnmatched = UnmatchedStrategy.THROW_EXCEPTION)
        private Integer statusStrict;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NativeFastExcelRow {
        // 脱离本库引擎，直接调用原生 FastExcel 时显式指定 converter
        @ExcelProperty(value = "订单状态", converter = ExcelMappingConverter.class)
        @ExcelEnum(OrderStatusEnum.class)
        private Integer status;
    }

    @AfterEach
    void tearDown() {
        ExcelMappingContext.clear();
        DictConverter.setDictService(null);
        TestRegionProvider.CALL_COUNT.set(0);
    }

    @Test
    void testFullAutoMappingRoundTrip() throws Exception {
        // 配置模拟 DictService
        DictConverter.setDictService(new DictService() {
            private final Map<String, String> map = Map.of("A", "加急单", "B", "大客户");

            @Override
            public String getLabel(String dictType, String dictValue) {
                return "order_tag".equals(dictType) ? map.get(dictValue) : null;
            }

            @Override
            public String getValue(String dictType, String dictLabel) {
                if (!"order_tag".equals(dictType)) return null;
                return map.entrySet().stream()
                        .filter(e -> e.getValue().equals(dictLabel))
                        .map(Map.Entry::getKey)
                        .findFirst().orElse(null);
            }
        });

        Map<Long, String> deptMap = new LinkedHashMap<>();
        deptMap.put(100L, "研发部");
        deptMap.put(200L, "市场部");

        List<FullMappingOrder> source = Arrays.asList(
                new FullMappingOrder("ORD-001", 5, 1, PayTypeEnum.WECHAT, 20, 1, 100L, "CN", "A|B"),
                new FullMappingOrder("ORD-002", 12, 0, PayTypeEnum.ALIPAY, 10, 0, 200L, "US", "A")
        );

        // 1. 导出（通过编程式 .mapping(...) 传入动态 Map）
        TestRegionProvider.CALL_COUNT.set(0);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(source)
                .dataClass(FullMappingOrder.class)
                .mapping("deptMap", deptMap)
                .writeTo(bos);
        assertEquals(1, TestRegionProvider.CALL_COUNT.get(), "同一导出作用域内 Provider 应仅调用一次");

        byte[] bytes = bos.toByteArray();

        // 2. 用 POI 校验导出单元格文本完全正确
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            Row row1 = sheet.getRow(1);
            assertEquals("ORD-001", row1.getCell(0).getStringCellValue());
            assertEquals(5.0, row1.getCell(1).getNumericCellValue());
            assertEquals("已支付", row1.getCell(2).getStringCellValue());
            assertEquals("微信支付", row1.getCell(3).getStringCellValue());
            assertEquals("高", row1.getCell(4).getStringCellValue());
            assertEquals("是", row1.getCell(5).getStringCellValue());
            assertEquals("研发部", row1.getCell(6).getStringCellValue());
            assertEquals("中国", row1.getCell(7).getStringCellValue());
            assertEquals("加急单|大客户", row1.getCell(8).getStringCellValue());
        }

        // 3. 导入回读，验证所有字段还原为目标类型（Integer / Long / Enum / String）
        TestRegionProvider.CALL_COUNT.set(0);
        List<FullMappingOrder> imported = FastExcelPlus.read(bytes, FullMappingOrder.class)
                .mapping("deptMap", deptMap)
                .doRead();
        assertEquals(1, TestRegionProvider.CALL_COUNT.get(), "同一导入作用域内 Provider 应仅调用一次");

        assertEquals(2, imported.size());
        assertEquals(source.get(0), imported.get(0));
        assertEquals(source.get(1), imported.get(1));
    }

    @Test
    void testStringDtoAndBooleanMapping() throws Exception {
        List<StringDtoOrder> source = Arrays.asList(
                new StringDtoOrder("1", true),
                new StringDtoOrder("2", false)
        );

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(source)
                .dataClass(StringDtoOrder.class)
                .writeTo(bos);

        byte[] bytes = bos.toByteArray();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("已支付", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("启用", sheet.getRow(1).getCell(1).getStringCellValue());
            assertEquals("已取消", sheet.getRow(2).getCell(0).getStringCellValue());
            assertEquals("禁用", sheet.getRow(2).getCell(1).getStringCellValue());
        }

        List<StringDtoOrder> imported = FastExcelPlus.read(bytes, StringDtoOrder.class).doRead();
        assertEquals(source, imported);
    }

    @Test
    void testUnmatchedStrategies() {
        // 导出时触发 DEFAULT_VALUE 与 NULL
        UnmatchedPolicyRow row = new UnmatchedPolicyRow(888, 888, 1);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(row))
                .dataClass(UnmatchedPolicyRow.class)
                .writeTo(bos);

        List<UnmatchedPolicyRow> imported = FastExcelPlus.read(bos.toByteArray(), UnmatchedPolicyRow.class).doRead();
        assertEquals(1, imported.size());
        // 导出时 888 未匹配 -> 写出 "99"；导入时 "99" 仍未匹配 -> DEFAULT_VALUE 转为 Integer(99)
        assertEquals(99, imported.get(0).getStatusDefault());
        assertNull(imported.get(0).getStatusNull());
        assertEquals(1, imported.get(0).getStatusStrict());

        // THROW_EXCEPTION 导出未匹配时应抛出异常
        UnmatchedPolicyRow invalidRow = new UnmatchedPolicyRow(1, 1, 999);
        assertThrows(Exception.class, () ->
                FastExcelPlus.export(Collections.singletonList(invalidRow))
                        .dataClass(UnmatchedPolicyRow.class)
                        .writeTo(new ByteArrayOutputStream())
        );

        // THROW_EXCEPTION 导入未匹配时应抛出异常
        ByteArrayOutputStream invalidExcel = new ByteArrayOutputStream();
        FastExcel.write(invalidExcel)
                .head(Arrays.asList(
                        Collections.singletonList("默认策略"),
                        Collections.singletonList("置空策略"),
                        Collections.singletonList("严格策略")))
                .sheet("s1")
                .doWrite(Collections.singletonList(Arrays.asList("已支付", "已支付", "非法状态")));
        assertThrows(Exception.class, () ->
                FastExcelPlus.read(invalidExcel.toByteArray(), UnmatchedPolicyRow.class).doRead()
        );
    }

    @Test
    void testNativeFastExcelWithExplicitConverter() {
        List<NativeFastExcelRow> source = Arrays.asList(
                new NativeFastExcelRow(0),
                new NativeFastExcelRow(1)
        );
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcel.write(bos, NativeFastExcelRow.class).sheet("s1").doWrite(source);

        List<NativeFastExcelRow> imported = FastExcel.read(new ByteArrayInputStream(bos.toByteArray()))
                .head(NativeFastExcelRow.class)
                .sheet()
                .doReadSync();

        assertEquals(source, imported);
    }

    @Test
    void testExcelMappingContextThreadLocal() {
        ExcelMappingContext.put("deptMap", Map.of(100L, "架构组"));
        assertNotNull(ExcelMappingContext.get("deptMap"));
        assertEquals("架构组", ExcelMappingContext.get("deptMap").getLabel(100L));
        assertEquals(100L, ExcelMappingContext.get("deptMap").getValue("架构组"));

        ExcelMappingContext.clear();
        assertNull(ExcelMappingContext.get("deptMap"));
    }
}
