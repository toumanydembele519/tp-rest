package sn.isep.tprest.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Parametres JWT lus depuis JWT_SECRET_BASE64 et JWT_TTL_SECONDS (aucune valeur de secours).
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        @NotBlank String secretBase64,
        @Positive long ttlSeconds) {
}
