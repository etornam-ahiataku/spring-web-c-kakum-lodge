package com.kakum.lodge.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class StayDatesValidator implements ConstraintValidator<ValidStayDates, StayDates> {

    @Override
    public boolean isValid(StayDates value, ConstraintValidatorContext context) {
        if (value == null || value.checkIn() == null || value.checkOut() == null) {
            return true; // @NotNull on the fields reports missing dates
        }
        if (value.checkOut().isAfter(value.checkIn())) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("checkOut").addConstraintViolation();
        return false;
    }
}
