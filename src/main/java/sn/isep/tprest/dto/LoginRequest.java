package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import sn.isep.tprest.validation.Normalizer;

@Schema(description = "Identifiants de connexion")
public record LoginRequest(
        @Schema(example = "awa.diop@example.com")
        @NotBlank(message = "L'email est obligatoire")
        String email,

        @Schema(example = "MotDePasse-Fictif-1")
        @NotNull(message = "Le mot de passe est obligatoire")
        String password) {

    public LoginRequest {
        email = Normalizer.email(email);
    }
}
