package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.validation.Normalizer;
import sn.isep.tprest.validation.ValidPassword;

@Schema(description = "Création d'un utilisateur par un ADMIN")
public record UserCreateRequest(
        @Schema(example = "Moussa Fall", minLength = 2, maxLength = 100)
        @NotBlank(message = "Le nom est obligatoire")
        @Size(min = 2, max = 100, message = "Le nom doit contenir entre 2 et 100 caractères")
        String name,

        @Schema(example = "moussa.fall@example.com", maxLength = 254)
        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "Le format de l'email est invalide")
        @Size(max = 254, message = "L'email doit contenir au plus 254 caractères")
        String email,

        @Schema(example = "MotDePasse-Fictif-2", minLength = 8, maxLength = 72)
        @NotNull(message = "Le mot de passe est obligatoire")
        @ValidPassword
        String password,

        @Schema(example = "USER")
        @NotNull(message = "Le rôle est obligatoire (USER ou ADMIN)")
        Role role) {

    public UserCreateRequest {
        name = Normalizer.trim(name);
        email = Normalizer.email(email);
    }
}
