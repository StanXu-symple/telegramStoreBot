package com.tgstore.constant;

/**
 * 数据卷与本地目录约定常量类。
 * <p>集中维护应用数据根目录配置键、默认路径以及 SQLite/日志子目录名称。</p>
 */
public final class DataDirConstants {

    private DataDirConstants() {
    }

    /** 应用数据目录配置属性键 */
    public static final String PROP_DATA_DIR = "app.data-dir";

    /** 本地默认数据目录路径 */
    public static final String DEFAULT_DATA_DIR = "./data";

    /** SQLite 数据库子目录名 */
    public static final String SUBDIR_SQLITE = "sqlite";

    /** 应用滚动日志子目录名 */
    public static final String SUBDIR_LOGS = "logs";

    /** SQLite 数据库文件名 */
    public static final String SQLITE_DB_FILENAME = "store.db";

    /** 持久化上传资源子目录名 */
    public static final String SUBDIR_UPLOADS = "uploads";

    /** 售后客服二维码图片存储子目录名 */
    public static final String SUBDIR_SUPPORT_QRCODES = "support-qrcodes";

    /** 单张客服二维码图片允许上传的最大字节数（2MB） */
    public static final long MAX_SUPPORT_QRCODE_BYTES = 2L * 1024L * 1024L;

    /** 校验图片二进制魔数所需的最小文件头字节数 */
    public static final int MIN_IMAGE_HEADER_BYTES = 12;

    /** 二维码存储文件名随机后缀字节数 */
    public static final int QRCODE_RANDOM_BYTES = 4;

    /** 二维码存储文件名分段连接符 */
    public static final String QRCODE_FILENAME_SEP = "-";

    /** 安全二维码存储文件名白名单正则（防路径穿越） */
    public static final String SAFE_QRCODE_FILENAME_REGEX = "^[a-z]+-[0-9]+-[0-9a-f]+\\.(png|jpg|webp|gif)$";

    /** PNG 图片扩展名 */
    public static final String EXT_PNG = ".png";

    /** JPG 图片扩展名 */
    public static final String EXT_JPG = ".jpg";

    /** GIF 图片扩展名 */
    public static final String EXT_GIF = ".gif";

    /** WEBP 图片扩展名 */
    public static final String EXT_WEBP = ".webp";

    /** PNG MIME 类型 */
    public static final String MIME_IMAGE_PNG = "image/png";

    /** JPEG MIME 类型 */
    public static final String MIME_IMAGE_JPEG = "image/jpeg";

    /** GIF MIME 类型 */
    public static final String MIME_IMAGE_GIF = "image/gif";

    /** WEBP MIME 类型 */
    public static final String MIME_IMAGE_WEBP = "image/webp";

    /** WEBP 容器头标识 RIFF */
    public static final String RIFF_HEADER_ASCII = "RIFF";

    /** WEBP 格式签名标识 WEBP */
    public static final String WEBP_SIGNATURE_ASCII = "WEBP";

    /** GIF87a 文件头标识 */
    public static final String GIF87A_HEADER_ASCII = "GIF87a";

    /** GIF89a 文件头标识 */
    public static final String GIF89A_HEADER_ASCII = "GIF89a";
}
