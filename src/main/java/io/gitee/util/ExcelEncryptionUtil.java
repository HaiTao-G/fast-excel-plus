package io.gitee.util;

import io.gitee.kit.ExcelException;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.poifs.crypt.Decryptor;
import org.apache.poi.poifs.crypt.EncryptionInfo;
import org.apache.poi.poifs.crypt.EncryptionMode;
import org.apache.poi.poifs.crypt.Encryptor;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;

/**
 * Excel 文件与流加解密工具类
 * <p>
 * 支持对已生成的 {@code .xlsx} 文件或输入输出流执行 {@link EncryptionAlgorithm#STANDARD} / {@link EncryptionAlgorithm#AGILE} 加解密与加密状态检测。
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Slf4j
public class ExcelEncryptionUtil {

    /**
     * Excel 加密算法类型
     */
    public enum EncryptionAlgorithm {
        /**
         * 标准加密（兼容全部 Excel 版本）
         */
        STANDARD,

        /**
         * 敏捷加密（AES 加密，Excel 2010+，安全性更高）
         */
        AGILE
    }

    private ExcelEncryptionUtil() {
    }

    /**
     * 加密源文件并返回生成的临时加密文件
     */
    public static File encryptFile(File sourceFile, String password, EncryptionAlgorithm algorithm) {
        File encryptedFile = null;
        try {
            encryptedFile = File.createTempFile("encrypted_", ".xlsx");
            encryptedFile.deleteOnExit();
            encryptFile(sourceFile, encryptedFile, password, algorithm);
            return encryptedFile;
        } catch (Exception e) {
            deleteQuietly(encryptedFile);
            if (e instanceof ExcelException) {
                throw (ExcelException) e;
            }
            log.error("Failed to encrypt Excel file: {}", sourceFile != null ? sourceFile.getAbsolutePath() : null, e);
            throw new ExcelException("Excel file encryption failed: " + e.getMessage(), e);
        }
    }

    /**
     * 加密源文件并写入指定目标文件
     */
    public static void encryptFile(File sourceFile, File targetFile, String password, EncryptionAlgorithm algorithm) {
        try (FileInputStream fis = new FileInputStream(sourceFile);
             FileOutputStream fos = new FileOutputStream(targetFile)) {
            encryptStream(fis, fos, password, algorithm);
            log.info("Successfully encrypted Excel file: {} -> {}", sourceFile.getName(), targetFile.getName());
        } catch (Exception e) {
            if (e instanceof ExcelException) {
                throw (ExcelException) e;
            }
            log.error("Failed to encrypt Excel file: {} -> {}",
                    sourceFile != null ? sourceFile.getAbsolutePath() : null,
                    targetFile != null ? targetFile.getAbsolutePath() : null, e);
            throw new ExcelException("Excel file encryption failed: " + e.getMessage(), e);
        }
    }

    /**
     * 读取输入流并将加密后的内容写入输出流
     */
    public static void encryptStream(InputStream inputStream, OutputStream outputStream,
                                     String password, EncryptionAlgorithm algorithm) {
        EncryptionMode mode = algorithm == EncryptionAlgorithm.AGILE
                ? EncryptionMode.agile
                : EncryptionMode.standard;
        try (POIFSFileSystem fs = new POIFSFileSystem()) {
            EncryptionInfo info = new EncryptionInfo(mode);
            Encryptor enc = info.getEncryptor();
            enc.confirmPassword(password);

            try (OPCPackage opc = OPCPackage.open(inputStream);
                 OutputStream os = enc.getDataStream(fs)) {
                opc.save(os);
            }

            fs.writeFilesystem(outputStream);
            log.debug("Successfully encrypted Excel stream using {} algorithm", mode);
        } catch (Exception e) {
            log.error("Failed to encrypt Excel stream", e);
            throw new ExcelException("Excel stream encryption failed: " + e.getMessage(), e);
        }
    }

    /**
     * 解密文件并返回生成的临时明文文件
     */
    public static File decryptFile(File encryptedFile, String password) {
        File decryptedFile = null;
        try {
            decryptedFile = File.createTempFile("decrypted_", ".xlsx");
            decryptedFile.deleteOnExit();
            decryptFile(encryptedFile, decryptedFile, password);
            return decryptedFile;
        } catch (Exception e) {
            deleteQuietly(decryptedFile);
            if (e instanceof ExcelException) {
                throw (ExcelException) e;
            }
            log.error("Failed to decrypt Excel file: {}", encryptedFile != null ? encryptedFile.getAbsolutePath() : null, e);
            throw new ExcelException("Excel file decryption failed: " + e.getMessage(), e);
        }
    }

    /**
     * 解密文件并写入指定目标文件（密码错误抛出异常）
     */
    public static void decryptFile(File encryptedFile, File targetFile, String password) {
        try (POIFSFileSystem fs = new POIFSFileSystem(encryptedFile, true)) {
            EncryptionInfo info = new EncryptionInfo(fs);
            Decryptor decryptor = Decryptor.getInstance(info);

            if (!decryptor.verifyPassword(password)) {
                throw new IllegalArgumentException("Invalid password");
            }

            try (InputStream dataStream = decryptor.getDataStream(fs);
                 OPCPackage opc = OPCPackage.open(dataStream);
                 FileOutputStream fos = new FileOutputStream(targetFile)) {
                opc.save(fos);
            }

            log.info("Successfully decrypted Excel file: {} -> {}", encryptedFile.getName(), targetFile.getName());
        } catch (Exception e) {
            log.error("Failed to decrypt Excel file: {} -> {}",
                    encryptedFile != null ? encryptedFile.getAbsolutePath() : null,
                    targetFile != null ? targetFile.getAbsolutePath() : null, e);
            throw new ExcelException("Excel file decryption failed: " + e.getMessage(), e);
        }
    }

    /**
     * 检测指定 Excel 文件是否已加密
     */
    public static boolean isEncrypted(File file) {
        if (file == null || !file.isFile()) {
            return false;
        }
        try (POIFSFileSystem fs = new POIFSFileSystem(file, true)) {
            return fs.getRoot().hasEntry(Decryptor.DEFAULT_POIFS_ENTRY);
        } catch (Exception e) {
            return false;
        }
    }

    private static void deleteQuietly(File file) {
        if (file != null) {
            try {
                Files.deleteIfExists(file.toPath());
            } catch (Exception ignored) {
            }
        }
    }
}
