package com.enterprisesupport.knowledge.security;
import java.lang.annotation.*;
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission { String value() default ""; String[] anyOf() default {}; }
