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
}
