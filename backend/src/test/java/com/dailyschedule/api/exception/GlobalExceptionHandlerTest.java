package com.dailyschedule.api.exception;

import com.dailyschedule.api.generated.dto.ModelApiResponse;
import com.dailyschedule.domain.exception.BusinessException;
import com.dailyschedule.domain.exception.DuplicateAccountException;
import com.dailyschedule.domain.exception.InvalidCredentialsException;
import com.dailyschedule.domain.exception.ResourceNotFoundException;
import com.dailyschedule.domain.pet.PetDomainException;
import com.dailyschedule.infrastructure.wechat.WechatApiException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    @DisplayName("domain/exception 与 PetDomainException 精确映射 HTTP 400/401/404/409")
    void domainExceptions_mapToExpectedHttpStatus() {
        assertThat(handler.handleNotFound(new ResourceNotFoundException("分类不存在: 1")).getCode()).isEqualTo(404);
        assertThat(handler.handleBusinessConflict(new BusinessException("分类已存在")).getCode()).isEqualTo(409);
        assertThat(handler.handleConflict(new DuplicateAccountException("用户名已被使用")).getCode()).isEqualTo(409);
        assertThat(handler.handleInvalidCredentials(new InvalidCredentialsException()).getCode()).isEqualTo(401);

        assertThat(handler.handlePetDomain(new PetDomainException.NotFound("请先创建宠物")).getStatusCode().value()).isEqualTo(404);
        assertThat(handler.handlePetDomain(new PetDomainException.ItemNotFound("物品不存在")).getStatusCode().value()).isEqualTo(404);
        assertThat(handler.handlePetDomain(new PetDomainException.AlreadyExists("已有宠物")).getStatusCode().value()).isEqualTo(409);
        assertThat(handler.handlePetDomain(new PetDomainException.NoFoodAvailable("无食物")).getStatusCode().value()).isEqualTo(409);
        assertThat(handler.handlePetDomain(new PetDomainException.RuleViolation("专注币不足")).getStatusCode().value()).isEqualTo(400);
    }

    @Test
    @DisplayName("DuplicateKeyException / IllegalArgumentException / WechatApiException 映射")
    void infraAndValidationExceptions_mapCorrectly() {
        ModelApiResponse dup = handler.handleConflict(new DuplicateKeyException("dup"));
        assertThat(dup.getCode()).isEqualTo(409);
        assertThat(dup.getMessage()).isEqualTo("资源已存在");

        ModelApiResponse badArg = handler.handleIllegalArgument(new IllegalArgumentException("名称不能为空"));
        assertThat(badArg.getCode()).isEqualTo(400);

        var wx400 = handler.handleWechat(new WechatApiException(WechatApiException.ERR_INVALID_CODE, "登录凭证无效"));
        assertThat(wx400.getStatusCode().value()).isEqualTo(400);

        var wx502 = handler.handleWechat(new WechatApiException(40125, "微信登录服务错误"));
        assertThat(wx502.getStatusCode().value()).isEqualTo(502);

        var wxNet = handler.handleWechat(new WechatApiException(WechatApiException.ERR_NETWORK, "微信服务暂不可用"));
        assertThat(wxNet.getStatusCode().value()).isEqualTo(502);
    }

    @Test
    @DisplayName("兜底异常 → 500 且 MDC requestId 附加后缀")
    void unexpectedAndMdcRequestId() {
        ModelApiResponse resp = handler.handleUnexpected(new RuntimeException("boom"));
        assertThat(resp.getCode()).isEqualTo(500);
        assertThat(resp.getMessage()).isEqualTo("服务器内部错误");

        MDC.put("requestId", "trace-42");
        ModelApiResponse withTrace = handler.handleNotFound(new ResourceNotFoundException("日程不存在: 1"));
        assertThat(withTrace.getMessage()).isEqualTo("日程不存在: 1（requestId: trace-42）");
    }
}
