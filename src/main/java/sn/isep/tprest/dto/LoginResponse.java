package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Jeton d'accès JWT")
public record LoginResponse(
        @Schema(example = "eyJhbGciOiJIUzI1NiJ9.<payload>.<signature>") String accessToken,
        @Schema(example = "Bearer") String tokenType,
        @Schema(description = "Durée de validité en secondes", example = "900") long expiresIn) {

    public static LoginResponse bearer(String token, long expiresIn) {
        return new LoginResponse(token, "Bearer", expiresIn);
    }
}
