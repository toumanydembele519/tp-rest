package sn.isep.tprest.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Mot de passe : 8 a 72 caracteres Unicode (points de code), et au plus 72 octets UTF-8
 * (limite technique de BCrypt). La valeur null est acceptee ici : l'obligation est portee par @NotNull.
 */
@Documented
@Constraint(validatedBy = PasswordValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword {

    String message() default "Le mot de passe doit contenir entre 8 et 72 caractères";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
