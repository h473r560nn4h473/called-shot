package com.calledshot.global.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** 정수 값이 정해진 목록 중 하나인지 검사한다. null은 통과시킨다(필수 여부는 @NotNull이 담당). */
@Documented
@Constraint(validatedBy = AllowedValuesValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface AllowedValues {

	int[] value();

	String message() default "허용되지 않은 값입니다.";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
