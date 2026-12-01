package sn.isep.tprest.integration;

import org.junit.jupiter.api.Test;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends IntegrationTestBase {

    @Test
    void inscriptionPubliqueCreeUnUserAvecHachageBCrypt() throws Exception {
        var result = perform(post("/api/auth/register"), null,
                json("name", "  Awa Diop  ", "email", "  AWA.Diop@Example.COM ", "password", " Mot de passe 1 "))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern(".*/api/users/\\d+$")))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.name").value("Awa Diop"))
                .andExpect(jsonPath("$.email").value("awa.diop@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        long id = readJson(result).get("id").asLong();
        User saved = userRepository.findById(id).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.getPasswordHash()).startsWith("$2").hasSize(60);
        // Le mot de passe est conserve exactement, espaces compris
        assertThat(passwordEncoder.matches(" Mot de passe 1 ", saved.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("Mot de passe 1", saved.getPasswordHash())).isFalse();
    }

    @Test
    void inscriptionAvecRoleEstRefuseeSansCreation() throws Exception {
        long before = userRepository.count();
        for (String role : new String[]{"ADMIN", "USER"}) {
            perform(post("/api/auth/register"), null,
                    json("name", "Pirate", "email", "pirate@example.com", "password", "MotDePasse-1", "role", role))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.errors.role").exists());
        }
        assertThat(userRepository.count()).isEqualTo(before);
        assertThat(userRepository.findByEmail("pirate@example.com")).isEmpty();
    }

    @Test
    void inscriptionAvecEmailDejaUtiliseApresNormalisationRenvoie409() throws Exception {
        long before = userRepository.count();
        perform(post("/api/auth/register"), null,
                json("name", "Doublon", "email", "  USER@Example.COM ", "password", "MotDePasse-1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errors.email").exists());
        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    void connexionReussieRetourneUnJwtHs256() throws Exception {
        var result = perform(post("/api/auth/login"), null, json("email", "  User@EXAMPLE.com ", "password", USER_PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900));
        String token = readJson(result).get("accessToken").asString();
        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
        JsonNode header = objectMapper.readTree(new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8));
        JsonNode payload = objectMapper.readTree(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8));
        assertThat(header.get("alg").asString()).isEqualTo("HS256");
        assertThat(payload.get("sub").asString()).isEqualTo(String.valueOf(user.getId()));
        assertThat(payload.get("exp").asLong() - payload.get("iat").asLong()).isEqualTo(900);
        assertThat(payload.toString()).doesNotContain(USER_PASSWORD).doesNotContain("$2a$").doesNotContain("password");
    }

    @Test
    void mauvaisMotDePasseEtEmailInconnuDonnentLeMemeMessage401() throws Exception {
        String wrongPassword = readJson(perform(post("/api/auth/login"), null, json("email", USER_EMAIL, "password", "mauvais-pass"))
                .andExpect(status().isUnauthorized())).get("message").asString();
        String unknownEmail = readJson(perform(post("/api/auth/login"), null, json("email", "inconnu@example.com", "password", "mauvais-pass"))
                .andExpect(status().isUnauthorized())).get("message").asString();
        assertThat(wrongPassword).isEqualTo(unknownEmail).isEqualTo("Email ou mot de passe incorrect");
    }

    @Test
    void motDePasseNonModifieALaConnexion() throws Exception {
        // Le mot de passe n'est pas "trimme" a la connexion
        perform(post("/api/auth/login"), null, json("email", USER_EMAIL, "password", " " + USER_PASSWORD + " "))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corpsMalFormeALaConnexionRenvoie400() throws Exception {
        perform(post("/api/auth/login"), null, "{\"email\": \"user@example.com\", ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        perform(post("/api/auth/login"), null, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }
}
