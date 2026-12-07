package com.dailyschedule.infrastructure.wechat;

import com.dailyschedule.domain.user.WechatAuthPort;
import com.dailyschedule.infrastructure.config.WechatConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestClient;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@RestClientTest(WechatClient.class)
class WechatClientTest {

    @Autowired
    private WechatClient wechatClient;

    @Autowired
    private MockRestServiceServer server;

    @AfterEach
    void resetTxFlag() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    @DisplayName("实现 domain.user.WechatAuthPort 且 WechatConfig 装配 2s/3s 超时请求工厂")
    void client_implementsDomainPortWithTimeouts() throws Exception {
        assertThat(wechatClient).isInstanceOf(WechatAuthPort.class);
        assertThat(WechatConfig.CONNECT_TIMEOUT.toSeconds()).isEqualTo(2);
        assertThat(WechatConfig.READ_TIMEOUT.toSeconds()).isEqualTo(3);

        RestClient.Builder builder = RestClient.builder();
        new WechatConfig().wechatRestClientCustomizer().customize(builder);
        Field rfField = builder.getClass().getDeclaredField("requestFactory");
        rfField.setAccessible(true);
        assertThat(rfField.get(builder)).isInstanceOf(JdkClientHttpRequestFactory.class);
    }

    @Test
    @DisplayName("活跃事务内误调 WechatClient.resolveOpenId 抛出 IllegalStateException")
    void resolveOpenId_insideActiveTransaction_throwsIllegalState() {
        TransactionSynchronizationManager.setActualTransactionActive(true);

        assertThatThrownBy(() -> wechatClient.resolveOpenId("any-code"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("事务");
    }

    @Test
    @DisplayName("text/plain JSON 解析与 40029 / 5xx / 缺 openid 错误码映射")
    void resolveOpenId_parsesTextPlainAndMapsErrorCodes() {
        server.expect(requestTo(containsString("js_code=test-code")))
            .andRespond(withSuccess(
                "{\"session_key\":\"sk\",\"openid\":\"oX1xK4testopenid\"}",
                MediaType.TEXT_PLAIN));
        assertThat(wechatClient.resolveOpenId("test-code")).isEqualTo("oX1xK4testopenid");
        server.verify();
        server.reset();

        server.expect(requestTo(containsString("jscode2session")))
            .andRespond(withSuccess(
                "{\"openid\":\"oX1xK4zero\",\"errcode\":0,\"errmsg\":\"ok\"}",
                MediaType.TEXT_PLAIN));
        assertThat(wechatClient.resolveOpenId("any-code")).isEqualTo("oX1xK4zero");
        server.verify();
        server.reset();

        server.expect(requestTo(containsString("jscode2session")))
            .andRespond(withSuccess(
                "{\"errcode\":40029,\"errmsg\":\"invalid code\"}",
                MediaType.TEXT_PLAIN));
        assertThatThrownBy(() -> wechatClient.resolveOpenId("expired-code"))
            .isInstanceOf(WechatApiException.class)
            .satisfies(e -> {
                WechatApiException ex = (WechatApiException) e;
                assertThat(ex.isInvalidCode()).isTrue();
                assertThat(ex.getErrcode()).isEqualTo(40029);
            });
        server.verify();
        server.reset();

        server.expect(requestTo(containsString("jscode2session")))
            .andRespond(withSuccess(
                "{\"errcode\":40125,\"errmsg\":\"invalid appsecret\"}",
                MediaType.TEXT_PLAIN));
        assertThatThrownBy(() -> wechatClient.resolveOpenId("any-code"))
            .isInstanceOf(WechatApiException.class)
            .satisfies(e -> {
                WechatApiException ex = (WechatApiException) e;
                assertThat(ex.isInvalidCode()).isFalse();
                assertThat(ex.getErrcode()).isEqualTo(40125);
            });
        server.verify();
        server.reset();

        server.expect(requestTo(containsString("jscode2session")))
            .andRespond(withServerError());
        assertThatThrownBy(() -> wechatClient.resolveOpenId("any-code"))
            .isInstanceOf(WechatApiException.class)
            .satisfies(e -> assertThat(((WechatApiException) e).getErrcode())
                .isEqualTo(WechatApiException.ERR_NETWORK));
        server.verify();
        server.reset();

        server.expect(requestTo(containsString("jscode2session")))
            .andRespond(withSuccess("{\"session_key\":\"sk\"}", MediaType.TEXT_PLAIN));
        assertThatThrownBy(() -> wechatClient.resolveOpenId("any-code"))
            .isInstanceOf(WechatApiException.class)
            .satisfies(e -> assertThat(((WechatApiException) e).getErrcode())
                .isEqualTo(WechatApiException.ERR_NETWORK));
        server.verify();
        server.reset();

        server.expect(requestTo(containsString("jscode2session")))
            .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> wechatClient.resolveOpenId("any-code"))
            .isInstanceOf(WechatApiException.class)
            .satisfies(e -> assertThat(((WechatApiException) e).getErrcode())
                .isEqualTo(WechatApiException.ERR_NETWORK));
    }
}
