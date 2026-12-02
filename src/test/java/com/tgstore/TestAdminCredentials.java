package com.tgstore;

import java.security.SecureRandom;

/**
 * 测试专用管理员凭据：每次 JVM 启动时随机生成一个强密码，绝不使用任何真实凭据，
 * 也不在代码或文件中出现任何写死的密码字面量。仅供 @SpringBootTest 启动时通过
 * DynamicPropertyRegistry 注入 app.default-admin.* 使用。
 */
final class TestAdminCredentials {

    static final String USERNAME = "test-admin";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET =
            "abcdefghjkmnpqrstuvwxyzABCDEFGHJKMNPQRSTUVWXYZ23456789!@#$%^&*";

    /** 随机生成的 24 位强密码（字母数字 + 符号），满足不少于 12 位的要求。 */
    static final String PASSWORD = generateStrongPassword();

    private TestAdminCredentials() {
    }

    static String generateStrongPassword() {
        StringBuilder sb = new StringBuilder(24);
        for (int i = 0; i < 24; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
