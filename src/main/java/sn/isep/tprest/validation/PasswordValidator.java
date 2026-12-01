package sn.isep.tprest.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

public class PasswordValidator implements ConstraintValidator<ValidPassword, String> {

    public static final int MIN_CHARS = 8;
    public static final int MAX_CHARS = 72;
    public static final int MAX_BYTES = 72;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        int chars = value.codePointCount(0, value.length());
        if (chars < MIN_CHARS) {
            return violation(context, "Le mot de passe doit contenir au moins 8 caractères");
        }
        if (chars > MAX_CHARS) {
            return violation(context, "Le mot de passe doit contenir au plus 72 caractères");
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return violation(context, "Le mot de passe ne doit pas dépasser 72 octets UTF-8 (limite de BCrypt)");
        }
        return true;
    }

    private boolean violation(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }
}
