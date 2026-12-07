package com.dailyschedule.integration;

import com.dailyschedule.application.auth.AuthApplicationService;
import com.dailyschedule.application.auth.RegisterCommand;
import com.dailyschedule.application.auth.Tokens;
import com.dailyschedule.application.auth.WechatLoginCommand;
import com.dailyschedule.domain.category.CategoryRepository;
import com.dailyschedule.domain.user.User;
import com.dailyschedule.infrastructure.security.JwtAuthFilter;
import com.dailyschedule.infrastructure.wechat.WechatApiException;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthWechatIntegrationTest extends BackendIntegrationTestSupport {

    @Autowired
    private AuthApplicationService authApplicationService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void wechatLogin_firstLogin_resolvesOutsideTxThenCreatesUserAndCategories() {
        AtomicBoolean txActiveDuringWechatCall = new AtomicBoolean(true);
        when(wechatAuthPort.resolveOpenId("wx-code-001")).thenAnswer(inv -> {
            txActiveDuringWechatCall.set(TransactionSynchronizationManager.isActualTransactionActive());
            return "openid-abcdef123456";
        });

        Tokens tokens = authApplicationService.wechatLogin(new WechatLoginCommand("wx-code-001"));

        assertThat(txActiveDuringWechatCall.get()).isFalse();
        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(tokens.refreshToken()).isNotBlank();
        assertThat(tokens.expiresIn()).isEqualTo(jwtUtil.getAccessTtlSeconds());

        User persisted = userRepository.findByOpenid("openid-abcdef123456").orElseThrow();
        assertThat(persisted.getUsername()).isEqualTo("wx_openidabcdef");
        assertThat(categoryRepository.findAll(persisted.getId())).hasSize(6);
    }

    @Test
    void wechatLogin_existingOpenid_returnsSameUser() {
        when(wechatAuthPort.resolveOpenId("wx-code-a")).thenReturn("openid-repeat-9999");
        when(wechatAuthPort.resolveOpenId("wx-code-b")).thenReturn("openid-repeat-9999");

        Tokens first = authApplicationService.wechatLogin(new WechatLoginCommand("wx-code-a"));
        Tokens second = authApplicationService.wechatLogin(new WechatLoginCommand("wx-code-b"));

        assertThat(second.user().getId()).isEqualTo(first.user().getId());
        Integer userCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `user`", Integer.class);
        assertThat(userCount).isEqualTo(1);
    }

    @Test
    void webLogin_unaffectedAndSetsSseCookie() throws Exception {
        authApplicationService.register(new RegisterCommand("webuser", "web@example.com", "Passw0rd!", "Web User"));

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"usernameOrEmail":"webuser","password":"Passw0rd!"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.user.username").value("webuser"))
            .andReturn();

        String setCookie = loginResult.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).contains(JwtAuthFilter.SSE_COOKIE + "=").contains("HttpOnly");

        // 微信小程序登录不下发 Cookie
        when(wechatAuthPort.resolveOpenId("wx-no-cookie")).thenReturn("openid-nocookie-1234");
        MvcResult wxResult = mockMvc.perform(post("/api/v1/auth/wechat-login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"code":"wx-no-cookie"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andReturn();
        assertThat(wxResult.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void wechatLogin_upstreamFails_propagatesWithoutDbWrite() throws Exception {
        when(wechatAuthPort.resolveOpenId("bad-code"))
            .thenThrow(new WechatApiException(WechatApiException.ERR_INVALID_CODE, "invalid code"));
        when(wechatAuthPort.resolveOpenId("upstream-down"))
            .thenThrow(new WechatApiException(-1, "network error"));

        mockMvc.perform(post("/api/v1/auth/wechat-login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"code":"bad-code"}
                    """))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/auth/wechat-login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"code":"upstream-down"}
                    """))
            .andExpect(status().isBadGateway());

        Integer userCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `user`", Integer.class);
        assertThat(userCount).isZero();
    }

    @Test
    void sseCookieMaxAge_matchesAccessTtl() throws Exception {
        authApplicationService.register(new RegisterCommand("cookieuser", "cookie@example.com", "Passw0rd!", null));

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"usernameOrEmail":"cookieuser","password":"Passw0rd!"}
                    """))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginJson.get("accessToken").asText();
        String refreshToken = loginJson.get("refreshToken").asText();
        String expectedMaxAge = "Max-Age=" + jwtUtil.getAccessTtlSeconds();

        assertThat(loginResult.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains(expectedMaxAge);

        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(refreshResult.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains(expectedMaxAge);

        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                .header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isNoContent())
            .andReturn();
        assertThat(logoutResult.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
    }
}
