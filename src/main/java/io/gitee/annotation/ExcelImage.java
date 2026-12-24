package io.gitee.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Excel 图片注解
 * <p>
 * 用于标记需要导出为图片的字段，支持单张图片或图片列表
 * </p>
 *
 * <p>使用示例：</p>
 * <pre>
 * // 单张图片
 * &#64;ExcelProperty("商品图片")
 * &#64;ExcelImage
 * private String imageUrl; // 可以是 URL 或本地路径
 *
 * // 单张图片（字节数组）
 * &#64;ExcelProperty("头像")
 * &#64;ExcelImage
 * private byte[] avatar;
 *
 * // 多张图片
 * &#64;ExcelProperty("商品图片集")
 * &#64;ExcelImage
 * private List&lt;String&gt; imageUrls;
 *
 * // 自定义图片大小
 * &#64;ExcelProperty("缩略图")
 * &#64;ExcelImage(width = 100, height = 100)
 * private String thumbnail;
 * </pre>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ExcelImage {

	/**
	 * 图片宽度（像素）
	 * <p>
	 * 默认为 100 像素
	 * </p>
	 *
	 * @return 图片宽度
	 */
	int width() default 100;

	/**
	 * 图片高度（像素）
	 * <p>
	 * 默认为 100 像素
	 * </p>
	 *
	 * @return 图片高度
	 */
	int height() default 100;

	/**
	 * 图片类型
	 * <p>
	 * 支持的类型：
	 * </p>
	 * <ul>
	 *   <li>URL - 网络图片URL</li>
	 *   <li>FILE - 本地文件路径</li>
	 *   <li>BYTES - 字节数组</li>
	 *   <li>BASE64 - Base64编码的图片</li>
	 * </ul>
	 *
	 * @return 图片类型
	 */
	ImageType type() default ImageType.AUTO;

	/**
	 * 当图片加载失败时是否显示占位符
	 * <p>
	 * 如果为 true，当图片加载失败时会显示 "图片加载失败" 文本
	 * </p>
	 *
	 * @return 是否显示占位符
	 */
	boolean showPlaceholderOnError() default true;

	/**
	 * 图片在单元格中的位置
	 * <p>
	 * 当一个单元格有多张图片时，可以指定排列方式
	 * </p>
	 *
	 * @return 图片位置
	 */
	ImagePosition position() default ImagePosition.CENTER;

	/**
	 * 下载 HTTPS 网络图片时是否跳过 SSL 证书校验
	 * <p>
	 * 适用于企业内网或测试环境使用自签名证书的对象存储（如 MinIO / 私有 OSS）地址。
	 * 仅对当前图片下载连接生效，不会修改 JVM 全局 SSL 配置。
	 * </p>
	 *
	 * @return true 表示忽略 SSL 证书与主机名校验，默认 false
	 */
	boolean ignoreSsl() default false;

	/**
	 * 下载网络图片时的连接超时时间（毫秒）
	 *
	 * @return 连接超时毫秒数，默认 5000ms
	 */
	int connectTimeout() default 5000;

	/**
	 * 下载网络图片时的读取超时时间（毫秒）
	 *
	 * @return 读取超时毫秒数，默认 10000ms
	 */
	int readTimeout() default 10000;

	/**
	 * 图片随单元格移动/缩放的锚点模式
	 * <p>
	 * 默认为 {@link AnchorType#MOVE_DONT_RESIZE}（随单元格改变位置，但保持设定宽高不变形）。
	 * </p>
	 *
	 * @return 锚点模式
	 */
	AnchorType anchorType() default AnchorType.MOVE_DONT_RESIZE;

	/**
	 * 图片锚点模式枚举（对应 Excel 图片属性中的位置与大小随单元格变化选项）
	 */
	enum AnchorType {
		/**
		 * 随单元格改变位置，但不改变大小（默认推荐：调整其他行列宽高或排序/筛选时图片跟随单元格移动，且保持原比例不变形）
		 */
		MOVE_DONT_RESIZE,
		/**
		 * 随单元格改变位置和大小（拖拽放大/缩小图片所在单元格时，图片随之同步缩放）
		 */
		MOVE_AND_RESIZE,
		/**
		 * 大小和位置均固定（相对于工作表左上角绝对定位，不随行列宽高变化移动）
		 */
		DONT_MOVE_AND_RESIZE
	}

	/**
	 * 图片类型枚举
	 */
	enum ImageType {
		/**
		 * 自动检测（根据字段值判断）
		 */
		AUTO,
		/**
		 * 网络URL
		 */
		URL,
		/**
		 * 本地文件路径
		 */
		FILE,
		/**
		 * 字节数组
		 */
		BYTES,
		/**
		 * Base64编码
		 */
		BASE64
	}

	/**
	 * 图片位置枚举
	 */
	enum ImagePosition {
		/**
		 * 居中
		 */
		CENTER,
		/**
		 * 左对齐
		 */
		LEFT,
		/**
		 * 右对齐
		 */
		RIGHT,
		/**
		 * 顶部对齐
		 */
		TOP,
		/**
		 * 底部对齐
		 */
		BOTTOM
	}

}
