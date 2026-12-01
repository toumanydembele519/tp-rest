package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.validation.Normalizer;
import sn.isep.tprest.validation.ValidPassword;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Modification d'un utilisateur par un ADMIN.
 * Classe (et non record) pour distinguer "password" ABSENT (hachage conserve) de "password": null (400).
 */
@Schema(description = "Modification d'un utilisateur par un ADMIN. password est facultatif : omis, le hachage existant est conservé",
        requiredProperties = {"name", "email", "role"})
@UserUpdateRequest.PasswordNotNullIfProvided
public class UserUpdateRequest {

    @Schema(example = "Moussa Fall", minLength = 2, maxLength = 100, requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Le nom est obligatoire")
    @Size(min = 2, max = 100, message = "Le nom doit contenir entre 2 et 100 caractères")
    private String name;

    @Schema(example = "moussa.fall@example.com", maxLength = 254, requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "Le format de l'email est invalide")
    @Size(max = 254, message = "L'email doit contenir au plus 254 caractères")
    private String email;

    @Schema(description = "Facultatif. S'il est fourni : non null, 8 à 72 caractères", example = "Nouveau-MotDePasse-3",
            minLength = 8, maxLength = 72, requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @ValidPassword
    private String password;

    @Schema(example = "USER", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "Le rôle est obligatoire (USER ou ADMIN)")
    private Role role;

    @Schema(hidden = true)
    private boolean passwordProvided;

    public UserUpdateRequest() {
    }

    public void setName(String name) {
        this.name = Normalizer.trim(name);
    }

    public void setEmail(String email) {
        this.email = Normalizer.email(email);
    }

    /** Appele par Jackson uniquement si la cle "password" est presente dans le JSON. */
    public void setPassword(String password) {
        this.password = password;
        this.passwordProvided = true;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String name() {
        return name;
    }

    public String email() {
        return email;
    }

    public String password() {
        return password;
    }

    public Role role() {
        return role;
    }

    public boolean passwordProvided() {
        return passwordProvided;
    }

    @Target(ElementType.TYPE)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = PasswordNotNullIfProvidedValidator.class)
    public @interface PasswordNotNullIfProvided {
        String message() default "Le mot de passe ne peut pas être null lorsqu'il est fourni";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class PasswordNotNullIfProvidedValidator
            implements ConstraintValidator<PasswordNotNullIfProvided, UserUpdateRequest> {
        @Override
        public boolean isValid(UserUpdateRequest value, ConstraintValidatorContext context) {
            if (value == null || !value.passwordProvided || value.password != null) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("password").addConstraintViolation();
            return false;
        }
    }
}
