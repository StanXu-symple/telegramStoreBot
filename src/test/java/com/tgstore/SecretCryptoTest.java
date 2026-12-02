package com.tgstore;

import com.tgstore.service.SecretCrypto;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * SecretCrypto 单元测试：不启动 Spring 容器，直接构造服务实例。
 * 测试密钥为随机生成的 32 字节，仅供本次运行使用。
 */
class SecretCryptoTest {

    private static final String TEST_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    private final SecretCrypto crypto = new SecretCrypto(TEST_KEY);

    @Test
    void roundTripEncryptDecrypt() {
        String plaintext = "123456789:AAE-test-token-value";
        String stored = crypto.encrypt(plaintext);
        assertThat(stored).startsWith(SecretCrypto.ENVELOPE_PREFIX);
        assertThat(stored).doesNotContain(plaintext);
        assertThat(crypto.decrypt(stored)).isEqualTo(plaintext);
    }

    @Test
    void eachEncryptionUsesFreshIv() {
        String stored1 = crypto.encrypt("same-value");
        String stored2 = crypto.encrypt("same-value");
        assertThat(stored1).isNotEqualTo(stored2);
        assertThat(crypto.decrypt(stored1)).isEqualTo("same-value");
        assertThat(crypto.decrypt(stored2)).isEqualTo("same-value");
    }

    @Test
    void blankValuesStayBlank() {
        assertThat(crypto.encrypt("")).isEmpty();
        assertThat(crypto.encrypt(null)).isEmpty();
        assertThat(crypto.decrypt("")).isEmpty();
        assertThat(crypto.decrypt(null)).isEmpty();
    }

    @Test
    void legacyPlaintextPassesThroughForMigration() {
        assertThat(SecretCrypto.isEncrypted("plain-old-secret")).isFalse();
        assertThat(crypto.decrypt("plain-old-secret")).isEqualTo("plain-old-secret");
        assertThat(SecretCrypto.isEncrypted(crypto.encrypt("x"))).isTrue();
    }

    @Test
    void tamperedCiphertextFailsDecryption() {
        String stored = crypto.encrypt("some-secret");
        String tampered = stored.substring(0, stored.length() - 2) + "AA";
        assertThatThrownBy(() -> crypto.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void malformedEnvelopeFailsDecryption() {
        assertThatThrownBy(() -> crypto.decrypt("v1:only-one-part"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> crypto.decrypt("v1:not-base64!!!:also-not-base64!!!"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void wrongKeyFailsDecryption() {
        String stored = crypto.encrypt("some-secret");
        SecretCrypto otherKey = new SecretCrypto(
                Base64.getEncoder().encodeToString(new SecureRandom().generateSeed(32)));
        assertThatThrownBy(() -> otherKey.decrypt(stored)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void missingOrInvalidKeyFailsFast() {
        assertThatThrownBy(() -> new SecretCrypto(""))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SecretCrypto(null))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SecretCrypto("   "))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SecretCrypto("not-base64!!!"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SecretCrypto(Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SecretCrypto(Base64.getEncoder().encodeToString(new byte[64])))
                .isInstanceOf(IllegalStateException.class);
    }
}
