package sn.isep.tprest.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.math.BigDecimal;

public class MaxScaleValidator implements ConstraintValidator<MaxScale, BigDecimal> {

    private int maxScale;

    @Override
    public void initialize(MaxScale annotation) {
        this.maxScale = annotation.value();
    }

    @Override
    public boolean isValid(BigDecimal value, ConstraintValidatorContext context) {
        return value == null || value.scale() <= maxScale;
    }
}
