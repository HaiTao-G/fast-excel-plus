package io.gitee.util;

import lombok.extern.slf4j.Slf4j;

import javax.imageio.ImageIO;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.UUID;

/**
 * 图片工具类
 * <p>
 * 提供图片的加载、保存、转换等功能，支持图片导入导出
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-21
 */
@Slf4j
public class ImageUtils {

	private static final int MAX_REDIRECTS = 5;
	private static final int MAX_DOWNLOAD_BYTES = 20 * 1024 * 1024; // 20MB 上限，防内存打爆
	private static final String DEFAULT_USER_AGENT = "Mozilla/5.0 (compatible; FastExcelPlus/2.2)";
	private static volatile boolean allowPrivateNetwork =
			Boolean.parseBoolean(System.getProperty("fastexcel.image.allowPrivateNetwork", "true"));
	private static volatile SSLSocketFactory trustAllSslSocketFactory;

	/**
	 * 设置是否允许下载内网/私网地址图片（默认 true 兼容内网 MinIO/OSS；公网开放 URL 场景防 SSRF 可设为 false）
	 */
	public static void setAllowPrivateNetwork(boolean allow) {
		allowPrivateNetwork = allow;
	}

	/**
	 * 判断当前是否允许下载内网/私网地址图片
	 */
	public static boolean isAllowPrivateNetwork() {
		return allowPrivateNetwork;
	}

	/**
	 * 从网络 URL 下载图片字节数组（支持超时控制、跨协议重定向、防 SSRF 校验与大小上限控制）
	 *
	 * @param imageUrl       图片 URL
	 * @param ignoreSsl      是否忽略 HTTPS SSL 证书校验（仅作用于当前连接）
	 * @param connectTimeout 连接超时（毫秒）
	 * @param readTimeout    读取超时（毫秒）
	 * @return 图片字节数组
	 * @throws Exception 下载失败时抛出异常
	 */
	public static byte[] downloadImageBytes(String imageUrl, boolean ignoreSsl, int connectTimeout, int readTimeout)
			throws Exception {
		String currentUrl = imageUrl;
		for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
			URL target = new URL(currentUrl);
			validateHttpTarget(target);
			HttpURLConnection conn = (HttpURLConnection) target.openConnection();
			try {
				conn.setInstanceFollowRedirects(false);
				conn.setConnectTimeout(connectTimeout);
				conn.setReadTimeout(readTimeout);
				conn.setRequestMethod("GET");
				conn.setRequestProperty("User-Agent", DEFAULT_USER_AGENT);

				if (ignoreSsl && conn instanceof HttpsURLConnection) {
					HttpsURLConnection httpsConn = (HttpsURLConnection) conn;
					httpsConn.setSSLSocketFactory(getTrustAllSslSocketFactory());
					httpsConn.setHostnameVerifier((hostname, session) -> true);
				}

				int status = conn.getResponseCode();
				if (status == HttpURLConnection.HTTP_MOVED_PERM
						|| status == HttpURLConnection.HTTP_MOVED_TEMP
						|| status == HttpURLConnection.HTTP_SEE_OTHER
						|| status == 307 || status == 308) {
					String location = conn.getHeaderField("Location");
					if (location == null || location.trim().isEmpty()) {
						throw new IOException("Redirect response missing Location header for URL: " + currentUrl);
					}
					currentUrl = new URL(target, location).toString();
					continue;
				}

				if (status < 200 || status >= 300) {
					throw new IOException("HTTP " + status + " when loading image from URL: " + currentUrl);
				}

				long contentLength = conn.getContentLengthLong();
				if (contentLength > MAX_DOWNLOAD_BYTES) {
					throw new IOException("Image exceeds max allowed size (" + MAX_DOWNLOAD_BYTES + " bytes): " + currentUrl);
				}

				try (InputStream is = conn.getInputStream();
					 ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
					byte[] buffer = new byte[4096];
					int bytesRead;
					int total = 0;
					while ((bytesRead = is.read(buffer)) != -1) {
						total += bytesRead;
						if (total > MAX_DOWNLOAD_BYTES) {
							throw new IOException("Image exceeds max allowed size (" + MAX_DOWNLOAD_BYTES + " bytes): " + currentUrl);
						}
						baos.write(buffer, 0, bytesRead);
					}
					return baos.toByteArray();
				}
			}
			finally {
				conn.disconnect();
			}
		}
		throw new IOException("Too many redirects when loading image from URL: " + imageUrl);
	}

	private static void validateHttpTarget(URL target) throws IOException {
		String protocol = target.getProtocol();
		if (!"http".equalsIgnoreCase(protocol) && !"https".equalsIgnoreCase(protocol)) {
			throw new IOException("Unsupported image URL protocol: " + protocol);
		}
		String host = target.getHost();
		if (host == null || host.isEmpty()) {
			throw new IOException("Invalid image URL host: " + target);
		}
		if (!allowPrivateNetwork) {
			for (InetAddress addr : InetAddress.getAllByName(host)) {
				if (addr.isLoopbackAddress() || addr.isLinkLocalAddress()
						|| addr.isSiteLocalAddress() || addr.isAnyLocalAddress()) {
					throw new IOException("Blocked private/internal image URL host: " + host);
				}
			}
		}
	}

	private static SSLSocketFactory getTrustAllSslSocketFactory() throws Exception {
		if (trustAllSslSocketFactory == null) {
			synchronized (ImageUtils.class) {
				if (trustAllSslSocketFactory == null) {
					TrustManager[] trustAllCerts = new TrustManager[] {
							new X509TrustManager() {
								@Override
								public void checkClientTrusted(X509Certificate[] chain, String authType) {
								}

								@Override
								public void checkServerTrusted(X509Certificate[] chain, String authType) {
								}

								@Override
								public X509Certificate[] getAcceptedIssuers() {
									return new X509Certificate[0];
								}
							}
					};
					SSLContext sslContext = SSLContext.getInstance("TLS");
					sslContext.init(null, trustAllCerts, new SecureRandom());
					trustAllSslSocketFactory = sslContext.getSocketFactory();
				}
			}
		}
		return trustAllSslSocketFactory;
	}

	/**
	 * 将图片URL转换为Base64字符串
	 *
	 * @param imageUrl 图片URL
	 * @return Base64字符串（带data:image/xxx;base64,前缀）
	 */
	public static String urlToBase64(String imageUrl) {
		return urlToBase64(imageUrl, false);
	}

	/**
	 * 将图片URL转换为Base64字符串（可选忽略 HTTPS SSL 证书校验）
	 *
	 * @param imageUrl  图片URL
	 * @param ignoreSsl 是否忽略 SSL 证书校验
	 * @return Base64字符串（带data:image/xxx;base64,前缀）
	 */
	public static String urlToBase64(String imageUrl, boolean ignoreSsl) {
		try {
			byte[] imageBytes = downloadImageBytes(imageUrl, ignoreSsl, 5000, 10000);
			String base64 = Base64.getEncoder().encodeToString(imageBytes);
			String format = detectImageFormat(imageBytes);

			return String.format("data:image/%s;base64,%s", format, base64);
		}
		catch (Exception e) {
			log.error("Failed to load image from URL: {}", imageUrl, e);
			return null;
		}
	}

	/**
	 * 将本地图片文件转换为Base64字符串
	 *
	 * @param filePath 本地文件路径
	 * @return Base64字符串（带data:image/xxx;base64,前缀）
	 */
	public static String fileToBase64(String filePath) {
		try {
			Path path = Paths.get(filePath);
			byte[] imageBytes = Files.readAllBytes(path);
			String base64 = Base64.getEncoder().encodeToString(imageBytes);
			String format = detectImageFormat(imageBytes);

			return String.format("data:image/%s;base64,%s", format, base64);
		}
		catch (Exception e) {
			log.error("Failed to load image from file: {}", filePath, e);
			return null;
		}
	}

	/**
	 * 将字节数组转换为Base64字符串
	 *
	 * @param imageBytes 图片字节数组
	 * @return Base64字符串（带data:image/xxx;base64,前缀）
	 */
	public static String bytesToBase64(byte[] imageBytes) {
		if (imageBytes == null || imageBytes.length == 0) {
			return null;
		}

		String base64 = Base64.getEncoder().encodeToString(imageBytes);
		String format = detectImageFormat(imageBytes);

		return String.format("data:image/%s;base64,%s", format, base64);
	}

	/**
	 * 将Base64字符串转换为字节数组
	 *
	 * @param base64Str Base64字符串（可以带或不带data:image/xxx;base64,前缀）
	 * @return 图片字节数组
	 */
	public static byte[] base64ToBytes(String base64Str) {
		if (base64Str == null || base64Str.isEmpty()) {
			return null;
		}

		// 移除前缀
		String base64Data = base64Str;
		if (base64Str.contains(",")) {
			base64Data = base64Str.substring(base64Str.indexOf(",") + 1);
		}

		try {
			return Base64.getDecoder().decode(base64Data);
		}
		catch (Exception e) {
			log.error("Failed to decode base64 string", e);
			return null;
		}
	}

	/**
	 * 将Base64字符串保存为本地文件
	 *
	 * @param base64Str  Base64字符串
	 * @param outputPath 输出文件路径
	 * @return 是否保存成功
	 */
	public static boolean base64ToFile(String base64Str, String outputPath) {
		byte[] imageBytes = base64ToBytes(base64Str);
		if (imageBytes == null) {
			return false;
		}

		try {
			Path path = Paths.get(outputPath);
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Files.write(path, imageBytes);
			log.debug("Saved image to: {}", outputPath);
			return true;
		}
		catch (Exception e) {
			log.error("Failed to save image to file: {}", outputPath, e);
			return false;
		}
	}

	/**
	 * 检测图片格式
	 *
	 * @param imageBytes 图片字节数组
	 * @return 图片格式（png、jpg、gif等）
	 */
	public static String detectImageFormat(byte[] imageBytes) {
		if (imageBytes == null || imageBytes.length < 4) {
			return "png";
		}

		// PNG: 89 50 4E 47
		if (imageBytes[0] == (byte) 0x89 && imageBytes[1] == 0x50 && imageBytes[2] == 0x4E && imageBytes[3] == 0x47) {
			return "png";
		}

		// JPEG: FF D8 FF
		if (imageBytes[0] == (byte) 0xFF && imageBytes[1] == (byte) 0xD8 && imageBytes[2] == (byte) 0xFF) {
			return "jpeg";
		}

		// GIF: 47 49 46 38
		if (imageBytes[0] == 0x47 && imageBytes[1] == 0x49 && imageBytes[2] == 0x46 && imageBytes[3] == 0x38) {
			return "gif";
		}

		// BMP: 42 4D
		if (imageBytes[0] == 0x42 && imageBytes[1] == 0x4D) {
			return "bmp";
		}

		// WebP: 52 49 46 46 ... 57 45 42 50
		if (imageBytes.length >= 12 && imageBytes[0] == 0x52 && imageBytes[1] == 0x49 && imageBytes[2] == 0x46
				&& imageBytes[3] == 0x46 && imageBytes[8] == 0x57 && imageBytes[9] == 0x45 && imageBytes[10] == 0x42
				&& imageBytes[11] == 0x50) {
			return "webp";
		}

		// 默认返回png
		return "png";
	}

	/**
	 * 获取图片的实际尺寸
	 *
	 * @param imageBytes 图片字节数组
	 * @return 图片尺寸数组 [width, height]，如果获取失败返回 null
	 */
	public static int[] getImageSize(byte[] imageBytes) {
		if (imageBytes == null || imageBytes.length == 0) {
			return null;
		}

		try (ByteArrayInputStream bais = new ByteArrayInputStream(imageBytes)) {
			BufferedImage image = ImageIO.read(bais);
			if (image != null) {
				return new int[] { image.getWidth(), image.getHeight() };
			}
		}
		catch (Exception e) {
			log.debug("Failed to get image size", e);
		}

		return null;
	}

	/**
	 * 生成随机文件名
	 *
	 * @param extension 文件扩展名（如 "png", "jpg"）
	 * @return 随机文件名
	 */
	public static String generateRandomFilename(String extension) {
		return UUID.randomUUID().toString().replace("-", "") + "." + extension;
	}

	/**
	 * 保存图片到临时目录
	 *
	 * @param base64Str Base64字符串
	 * @return 保存后的文件路径，失败返回null
	 */
	public static String saveToTempDirectory(String base64Str) {
		byte[] imageBytes = base64ToBytes(base64Str);
		if (imageBytes == null) {
			return null;
		}

		String format = detectImageFormat(imageBytes);
		String filename = generateRandomFilename(format);

		try {
			Path tempDir = Paths.get(System.getProperty("java.io.tmpdir"), "excel-images");
			Files.createDirectories(tempDir);

			Path tempFile = tempDir.resolve(filename);
			Files.write(tempFile, imageBytes);

			log.debug("Saved image to temp directory: {}", tempFile);
			return tempFile.toString();
		}
		catch (Exception e) {
			log.error("Failed to save image to temp directory", e);
			return null;
		}
	}

}
