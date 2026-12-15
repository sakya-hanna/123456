package com.bank.crm;

import com.bank.crm.module.auth.dto.LoginRequest;
import com.bank.crm.module.auth.dto.LoginResponse;
import com.bank.crm.module.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("h2")
class AuthSmokeTest {

    @Autowired
    private AuthService authService;

    @Test
    void loginWithSeededAdminShouldSucceed() {
        LoginRequest req = new LoginRequest();
        req.setUsername("admin");
        req.setPassword("123456");

        LoginResponse resp = authService.login(req);
        assertThat(resp.getToken()).isNotBlank();
        assertThat(resp.getUser().getRoleCode()).isEqualTo("ADMIN");
        assertThat(resp.getUser().isAllDataScope()).isTrue();
        assertThat(resp.getUser().getPermissions()).contains("marketing:chance:assign", "system:role");
    }
}
