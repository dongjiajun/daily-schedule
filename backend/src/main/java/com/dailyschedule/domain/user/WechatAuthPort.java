package com.dailyschedule.domain.user;

import com.dailyschedule.domain.port.ExternalPort;

/**
 * 微信登录认证外部端口：以临时登录凭证 {@code code} 换取用户唯一标识 {@code openid}。
 */
@ExternalPort
public interface WechatAuthPort {
    String resolveOpenId(String code);
}
