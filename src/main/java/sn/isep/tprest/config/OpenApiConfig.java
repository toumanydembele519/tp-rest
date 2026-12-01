package sn.isep.tprest.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Schema de securite bearerAuth (HTTP bearer, format JWT). Il est associe a chaque operation protegee
 * via @SecurityRequirement sur les controleurs ; l'inscription et la connexion restent publiques.
 * Rappel : le cadenas Swagger ne protege rien, ce sont les regles de SecurityConfig qui s'appliquent.
 */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "TP REST - API sécurisée Produits & Utilisateurs",
        version = "1.0.0",
        description = """
                API REST Spring Boot / PostgreSQL. Authentification par email et mot de passe,
                puis JWT HS256 (validité 900 s) envoyé dans l'en-tête `Authorization: Bearer <token>`.
                - USER : consultation des produits.
                - ADMIN : gestion complète des produits et des utilisateurs.

                Parcours : POST /api/auth/login → copier `accessToken` → bouton **Authorize** → coller le token seul.
                """))
@SecurityScheme(name = OpenApiConfig.BEARER_AUTH, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";
}
