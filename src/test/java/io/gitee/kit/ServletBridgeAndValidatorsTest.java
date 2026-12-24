package io.gitee.kit;

import cn.idev.excel.annotation.ExcelProperty;
import io.gitee.programmatic.FastExcelPlus;
import io.gitee.programmatic.FastExcelWeb;
import io.gitee.vo.FieldError;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import javax.validation.constraints.NotBlank;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ServletBridge 与 Validators 双版本兼容层单元测试
 */
class ServletBridgeAndValidatorsTest {

    /**
     * 模拟任意命名空间（javax.servlet 或 jakarta.servlet）下的 public Servlet Response 接口
     */
    public interface MockServletResponse {
        void setContentType(String type);

        void setCharacterEncoding(String charset);

        void setHeader(String name, String value);

        OutputStream getOutputStream() throws IOException;
    }

    /**
     * 模拟任意命名空间下的 public Servlet Request 接口
     */
    public interface MockServletRequest {
        InputStream getInputStream() throws IOException;
    }

    /**
     * 模拟容器内部的包级私有实现类（验证 JDK 17+ 模块封装下优先解析 public 接口方法）
     */
    static class PackagePrivateResponseImpl implements MockServletResponse {
        String contentType;
        String characterEncoding;
        final Map<String, String> headers = new HashMap<>();
        final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        @Override
        public void setContentType(String type) {
            this.contentType = type;
        }

        @Override
        public void setCharacterEncoding(String charset) {
            this.characterEncoding = charset;
        }

        @Override
        public void setHeader(String name, String value) {
            this.headers.put(name, value);
        }

        @Override
        public OutputStream getOutputStream() {
            return this.outputStream;
        }
    }

    static class PackagePrivateRequestImpl implements MockServletRequest {
        private final byte[] payload;

        PackagePrivateRequestImpl(byte[] payload) {
            this.payload = payload;
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(payload);
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ParentRow {
        @ExcelProperty("父级编码")
        @NotBlank(message = "不能为空")
        private String parentCode;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    public static class SubRow extends ParentRow {
        @ExcelProperty("子项名称")
        @NotBlank(message = "子项名称必填")
        private String subName;

        public SubRow(String parentCode, String subName) {
            super(parentCode);
            this.subName = subName;
        }
    }

    @Test
    void testFastExcelWebExportViaServletBridgeOnPackagePrivateImpl() throws Exception {
        PackagePrivateResponseImpl response = new PackagePrivateResponseImpl();
        FastExcelWeb.writeTo(
                FastExcelPlus.export(Collections.singletonList(new SubRow("P-01", "子项A")))
                        .fileName("用户名单 2026")
                        .sheetName("列表"),
                response
        );

        assertNotNull(response.contentType);
        assertEquals("utf-8", response.characterEncoding);
        String disposition = response.headers.get(HttpHeaders.CONTENT_DISPOSITION);
        assertNotNull(disposition);
        assertTrue(disposition.contains("%20"), "文件名中的空格应编码为 %20 而非 +");
        assertFalse(disposition.contains("+"), "文件名编码不应残留 +");
        assertEquals(HttpHeaders.CONTENT_DISPOSITION, response.headers.get(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS));

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(response.outputStream.toByteArray()))) {
            assertEquals(1, wb.getNumberOfSheets());
            assertEquals("列表", wb.getSheetName(0));
            assertEquals("子项A", wb.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
            assertEquals("P-01", wb.getSheetAt(0).getRow(1).getCell(1).getStringCellValue());
        }
    }

    @Test
    void testServletBridgeGetInputStreamOnPackagePrivateRequest() throws Exception {
        byte[] expected = new byte[]{1, 2, 3, 4};
        PackagePrivateRequestImpl request = new PackagePrivateRequestImpl(expected);
        try (InputStream is = ServletBridge.getInputStream(request)) {
            assertArrayEquals(expected, is.readAllBytes());
        }
    }

    @Test
    void testValidatorsResolvesSuperclassFieldsAndExcelProperty() {
        SubRow invalid = new SubRow("", "");
        Set<FieldError> errors = Validators.validateToFieldErrors(invalid);
        assertEquals(2, errors.size());

        FieldError parentError = errors.stream()
                .filter(e -> "parentCode".equals(e.getPropertyName()))
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals("父级编码", parentError.getFieldName(), "应能识别父类字段上的 @ExcelProperty 列名");
        assertEquals("NotBlank", parentError.getErrorType());
        assertEquals("【父级编码】不能为空", parentError.getFullMessage());

        FieldError subError = errors.stream()
                .filter(e -> "subName".equals(e.getPropertyName()))
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals("子项名称", subError.getFieldName());
        assertEquals("子项名称必填", subError.getFullMessage(), "错误消息已包含列名时不应重复拼接前缀");
    }
}
