package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.WebEmailCode;
import com.tgstore.model.enums.EmailCodePurpose;
import com.tgstore.repository.WebAccountRepository;
import com.tgstore.repository.WebEmailCodeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * Web 前台商城可选 SMTP 邮件投递与邮箱验证码服务。
 * <p>采用运行时从 {@link SystemSettingService} 热加载的动态 {@link JavaMailSenderImpl}，
 * 未启用 SMTP 时不建立任何外部连接；后台开启并配置 SMTP 后立即生效无需重启。</p>
 */
@Service
public class WebMailService {

    private static final Logger log = LoggerFactory.getLogger(WebMailService.class);
    private static final Pattern EMAIL_PATTERN = Pattern.compile(OrderConstants.EMAIL_SIMPLE_REGEX);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SystemSettingService settingService;
    private final WebEmailCodeRepository emailCodeRepository;
    private final WebAccountRepository webAccountRepository;
    private final PasswordEncoder passwordEncoder;

    public WebMailService(SystemSettingService settingService,
                          WebEmailCodeRepository emailCodeRepository,
                          WebAccountRepository webAccountRepository,
                          PasswordEncoder passwordEncoder) {
        this.settingService = settingService;
        this.emailCodeRepository = emailCodeRepository;
        this.webAccountRepository = webAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 判断当前商城是否已启用并配齐 SMTP 邮箱验证码能力。
     *
     * @return 开启且主机、账号与授权码非空时返回 true
     */
    public boolean isEmailVerificationEnabled() {
        if (!settingService.getBoolean(SettingKeyConstants.SMTP_ENABLED, false)) {
            return false;
        }
        String host = settingService.getRaw(SettingKeyConstants.SMTP_HOST).trim();
        String user = settingService.getRaw(SettingKeyConstants.SMTP_USERNAME).trim();
        String pass = settingService.getSecret(SettingKeyConstants.SMTP_PASSWORD);
        return !host.isEmpty() && !user.isEmpty() && !pass.isBlank();
    }

    /**
     * 生成并发送 6 位数字邮箱验证码（支持注册验证与找回密码）。
     *
     * @param rawEmail 接收邮箱
     * @param purpose  验证码用途
     * @param clientIp 请求端 IP
     */
    @Transactional
    public void sendVerificationCode(String rawEmail, EmailCodePurpose purpose, String clientIp) {
        if (!isEmailVerificationEnabled()) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_SMTP_NOT_ENABLED);
        }
        String email = normalizeAndValidateEmail(rawEmail);
        if (purpose == EmailCodePurpose.REGISTER && webAccountRepository.existsByEmail(email)) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_EMAIL_ALREADY_REGISTERED);
        }
        if (purpose == EmailCodePurpose.RESET_PASSWORD && !webAccountRepository.existsByEmail(email)) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_ACCOUNT_NOT_FOUND);
        }

        LocalDateTime now = LocalDateTime.now();
        Optional<WebEmailCode> latest = emailCodeRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, purpose);
        if (latest.isPresent()) {
            long elapsedSec = Duration.between(latest.get().getCreatedAt(), now).getSeconds();
            if (elapsedSec >= 0 && elapsedSec < OrderConstants.WEB_EMAIL_CODE_COOLDOWN_SECONDS) {
                throw new IllegalStateException(MessageConstants.ERR_WEB_EMAIL_CODE_COOLDOWN);
            }
        }

        String rawCode = generateNumericCode();
        WebEmailCode record = new WebEmailCode();
        record.setEmail(email);
        record.setPurpose(purpose);
        // 验证码同样经 BCrypt 单向哈希后存储，防止数据库泄露导致验证码被直接读取
        record.setCodeHash(passwordEncoder.encode(rawCode));
        record.setUsed(false);
        record.setClientIp(clientIp);
        record.setCreatedAt(now);
        record.setExpiresAt(now.plusMinutes(OrderConstants.WEB_EMAIL_CODE_EXPIRE_MINUTES));
        emailCodeRepository.save(record);

        String storeName = settingService.get(SettingKeyConstants.WEB_STORE_NAME, SettingKeyConstants.DEFAULT_WEB_STORE_NAME);
        String subjectFmt = purpose == EmailCodePurpose.REGISTER
                ? MessageConstants.MAIL_SUBJECT_REGISTER_FMT
                : MessageConstants.MAIL_SUBJECT_RESET_FMT;
        String subject = String.format(subjectFmt, storeName);
        String body = String.format(
                MessageConstants.MAIL_BODY_CODE_FMT,
                storeName,
                purpose.getLabel(),
                rawCode,
                OrderConstants.WEB_EMAIL_CODE_EXPIRE_MINUTES
        );
        sendPlainMail(email, subject, body);
    }

    /**
     * 校验并一次性核销邮箱验证码。
     *
     * @param normalizedEmail 小写规范化邮箱
     * @param purpose         验证码用途
     * @param rawCode         用户输入的 6 位验证码
     */
    @Transactional
    public void verifyAndConsumeCode(String normalizedEmail, EmailCodePurpose purpose, String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_CODE_INVALID);
        }
        WebEmailCode latest = emailCodeRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(normalizedEmail, purpose)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_CODE_INVALID));

        if (latest.isUsed() || latest.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_CODE_INVALID);
        }
        if (!passwordEncoder.matches(rawCode.trim(), latest.getCodeHash())) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_CODE_INVALID);
        }
        latest.setUsed(true);
        emailCodeRepository.save(latest);
    }

    /**
     * 供管理后台测试当前已保存的 SMTP 通道是否可正常发信。
     *
     * @param targetEmail 测试收件邮箱
     */
    public void sendTestMail(String targetEmail) {
        String email = normalizeAndValidateEmail(targetEmail);
        String storeName = settingService.get(SettingKeyConstants.WEB_STORE_NAME, SettingKeyConstants.DEFAULT_WEB_STORE_NAME);
        sendPlainMail(email, String.format(MessageConstants.MAIL_SUBJECT_TEST_FMT, storeName), MessageConstants.MAIL_BODY_TEST);
    }

    /**
     * 规范化并校验邮箱地址格式。
     *
     * @param rawEmail 原始输入邮箱
     * @return 去空白并转小写的合法邮箱
     */
    public String normalizeAndValidateEmail(String rawEmail) {
        if (rawEmail == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_INVALID);
        }
        String normalized = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()
                || normalized.length() > OrderConstants.WEB_EMAIL_MAX_LENGTH
                || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_INVALID);
        }
        return normalized;
    }

    private void sendPlainMail(String to, String subject, String text) {
        String host = settingService.getRaw(SettingKeyConstants.SMTP_HOST).trim();
        int port = settingService.getInt(SettingKeyConstants.SMTP_PORT, Integer.parseInt(SettingKeyConstants.DEFAULT_SMTP_PORT_STR));
        String username = settingService.getRaw(SettingKeyConstants.SMTP_USERNAME).trim();
        String password = settingService.getSecret(SettingKeyConstants.SMTP_PASSWORD);
        String from = settingService.getRaw(SettingKeyConstants.SMTP_FROM).trim();
        if (from.isEmpty()) {
            from = username;
        }
        if (host.isEmpty() || username.isEmpty() || password.isBlank()) {
            throw new IllegalStateException(MessageConstants.ERR_SMTP_CONFIG_INCOMPLETE);
        }

        boolean sslEnabled = settingService.getBoolean(SettingKeyConstants.SMTP_SSL_ENABLED, true);
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setUsername(username);
        sender.setPassword(password);
        sender.setDefaultEncoding(SettingKeyConstants.MAIL_CHARSET_UTF8);

        Properties props = sender.getJavaMailProperties();
        props.put(SettingKeyConstants.MAIL_PROP_AUTH, SettingKeyConstants.VALUE_TRUE);
        props.put(SettingKeyConstants.MAIL_PROP_SSL_ENABLE, String.valueOf(sslEnabled));
        props.put(SettingKeyConstants.MAIL_PROP_STARTTLS_ENABLE, String.valueOf(!sslEnabled));
        String timeoutStr = String.valueOf(OrderConstants.SMTP_TIMEOUT_MS);
        props.put(SettingKeyConstants.MAIL_PROP_CONN_TIMEOUT, timeoutStr);
        props.put(SettingKeyConstants.MAIL_PROP_READ_TIMEOUT, timeoutStr);
        props.put(SettingKeyConstants.MAIL_PROP_WRITE_TIMEOUT, timeoutStr);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);

        try {
            sender.send(message);
        } catch (Exception e) {
            // 日志仅输出目标邮箱与异常摘要，绝不打印 SMTP 授权码
            log.error("SMTP 发信至 {} 失败: {}", to, e.getMessage());
            throw new IllegalStateException(MessageConstants.ERR_WEB_SMTP_SEND_FAILED_PREFIX + e.getMessage());
        }
    }

    private String generateNumericCode() {
        StringBuilder sb = new StringBuilder(OrderConstants.WEB_EMAIL_CODE_LENGTH);
        for (int i = 0; i < OrderConstants.WEB_EMAIL_CODE_LENGTH; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }
}
