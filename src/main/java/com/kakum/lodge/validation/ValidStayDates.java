package com.kakum.lodge.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level check that {@code checkOut} is after {@code checkIn}. Reported on the
 * {@code checkOut} field so clients get field-level detail in the 400 response.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = StayDatesValidator.class)
public @interface ValidStayDates {
    String message() default "must be after checkIn";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
