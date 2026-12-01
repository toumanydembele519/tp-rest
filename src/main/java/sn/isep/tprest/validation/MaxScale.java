package sn.isep.tprest.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Nombre maximal de chiffres apres la virgule TELS QU'ECRITS par le client : 1.230 a 3 decimales et est refuse,
 * sans arrondi ni suppression des zeros.
 */
@Documented
@Constraint(validatedBy = MaxScaleValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxScale {

    int value();

    String message() default "Le prix doit avoir au plus {value} chiffres après la virgule";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
