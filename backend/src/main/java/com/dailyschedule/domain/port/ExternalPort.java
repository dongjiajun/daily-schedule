package com.dailyschedule.domain.port;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记跨越进程边界的真实外部端口（例如微信开放平台 HTTP 接口）。
 * <p>配合架构守卫规则，禁止任何 {@code @Transactional} 边界直接或间接调用标注此注解的端口。</p>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ExternalPort {
}
