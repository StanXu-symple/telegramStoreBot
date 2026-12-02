package com.tgstore;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductRepository;
import com.tgstore.service.SecretCrypto;
import com.tgstore.telegram.TelegramApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 「一键导入测试数据」管理端接口测试：仅管理员可调用；首次导入新建全部
 * 57 个演示商品，重复导入零新建、零重复（按商品名幂等）。
 */
@SpringBootTest
@AutoConfigureMockMvc
class DemoImportEndpointTest {

    private static Path tempDataDir;

    /** Test-only random encryption key (regenerated per run; never a real key). */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-demo-import-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @Test
    void anonymousCannotImportDemoCatalogue() throws Exception {
        // 顺序无关：匿名请求前后商品数必须不变（无论其他测试是否已导入）
        long before = productRepository.count();
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_IMPORT_DEMO_SUB)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**" + SecurityConstants.LOGIN_PATH));
        assertThat(productRepository.count()).isEqualTo(before);
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void adminImportCreatesFullDemoCatalogue() throws Exception {
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_IMPORT_DEMO_SUB)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB));

        assertThat(categoryRepository.count()).isEqualTo(27);
        assertThat(productRepository.count()).isEqualTo(57);
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void adminReimportIsIdempotent() throws Exception {
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_IMPORT_DEMO_SUB)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_IMPORT_DEMO_SUB)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("successMessage", containsString("新建 0 个商品，跳过 57 个")));

        assertThat(productRepository.count()).isEqualTo(57);
    }
}
