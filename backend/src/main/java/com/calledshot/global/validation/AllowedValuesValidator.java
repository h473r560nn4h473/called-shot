package com.calledshot.global.validation;

import java.util.Arrays;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class AllowedValuesValidator implements ConstraintValidator<AllowedValues, Integer> {

	private int[] allowed;

	@Override
	public void initialize(AllowedValues annotation) {
		allowed = annotation.value();
	}

	@Override
	public boolean isValid(Integer value, ConstraintValidatorContext context) {
		return value == null || Arrays.stream(allowed).anyMatch(candidate -> candidate == value);
	}

}
