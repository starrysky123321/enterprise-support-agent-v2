package com.enterprisesupport.knowledge.infrastructure.idempotency;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {
    String prefix();
    long ttlSeconds() default 30;
    String keyHeader() default "X-Idempotency-Key";
}
