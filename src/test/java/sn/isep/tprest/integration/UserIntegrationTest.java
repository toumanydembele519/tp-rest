package sn.isep.tprest.integration;

import org.junit.jupiter.api.Test;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserIntegrationTest extends IntegrationTestBase {

    @Test
    void crudCompletParAdmin() throws Exception {
        String token = adminToken();
        var created = perform(post("/api/users"), token,
                json("name", " Moussa Fall ", "email", " Moussa@Example.com", "password", "MotDePasse-2", "role", "ADMIN"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.email").value("moussa@example.com"))
                .andExpect(content().string(not(containsString("password"))))
                .andExpect(content().string(not(containsString("$2a$"))));
        long id = readJson(created).get("id").asLong();
        created.andExpect(header().string("Location", endsWith("/api/users/" + id)));
        assertThat(passwordEncoder.matches("MotDePasse-2", userRepository.findById(id).orElseThrow().getPasswordHash())).isTrue();

        perform(get("/api/users"), token, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(content().string(not(containsString("$2a$"))));
        perform(get("/api/users/" + id), token, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Moussa Fall"));

        perform(put("/api/users/" + id), token, json("name", "Moussa F.", "email", "moussa.f@example.com", "role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.email").value("moussa.f@example.com"));

        perform(delete("/api/users/" + id), token, null).andExpect(status().isNoContent()).andExpect(content().string(""));
        perform(get("/api/users/" + id), token, null).andExpect(status().isNotFound());
        perform(delete("/api/users/" + id), token, null).andExpect(status().isNotFound());
    }

    @Test
    void emailDejaUtiliseRenvoie409ACreationEtModificationApresNormalisation() throws Exception {
        String token = adminToken();
        long before = userRepository.count();
        perform(post("/api/users"), token, json("name", "Doublon", "email", "  ADMIN@example.COM  ", "password", "MotDePasse-1", "role", "USER"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
        assertThat(userRepository.count()).isEqualTo(before);

        perform(put("/api/users/" + user.getId()), token, json("name", "User Test", "email", " Admin@Example.com", "role", "USER"))
                .andExpect(status().isConflict());
        assertThat(userRepository.findById(user.getId()).orElseThrow().getEmail()).isEqualTo(USER_EMAIL);
    }

    @Test
    void unUtilisateurPeutConserverSonPropreEmail() throws Exception {
        perform(put("/api/users/" + user.getId()), adminToken(), json("name", "Nouveau Nom", "email", " USER@example.com ", "role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nouveau Nom"));
    }

    @Test
    void passwordOmisConserveLeHachageExistant() throws Exception {
        String hashBefore = user.getPasswordHash();
        perform(put("/api/users/" + user.getId()), adminToken(), json("name", "User Test", "email", USER_EMAIL, "role", "USER"))
                .andExpect(status().isOk());
        assertThat(userRepository.findById(user.getId()).orElseThrow().getPasswordHash()).isEqualTo(hashBefore);
        perform(post("/api/auth/login"), null, json("email", USER_EMAIL, "password", USER_PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void passwordFourniEstReHacheAvecBCrypt() throws Exception {
        String hashBefore = user.getPasswordHash();
        perform(put("/api/users/" + user.getId()), adminToken(),
                json("name", "User Test", "email", USER_EMAIL, "role", "USER", "password", "Nouveau-Pass-1"))
                .andExpect(status().isOk());
        String hashAfter = userRepository.findById(user.getId()).orElseThrow().getPasswordHash();
        assertThat(hashAfter).isNotEqualTo(hashBefore).startsWith("$2");
        assertThat(passwordEncoder.matches("Nouveau-Pass-1", hashAfter)).isTrue();
    }

    @Test
    void putInvalideNeModifiePasLeCompte() throws Exception {
        String token = adminToken();
        User before = userRepository.findById(user.getId()).orElseThrow();
        // password fourni mais invalide
        perform(put("/api/users/" + user.getId()), token,
                json("name", "Autre", "email", "autre@example.com", "role", "ADMIN", "password", "court"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        // password null explicite : refuse (null si fourni)
        perform(put("/api/users/" + user.getId()), token,
                "{\"name\":\"Autre\",\"email\":\"autre@example.com\",\"role\":\"ADMIN\",\"password\":null}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").value("Le mot de passe ne peut pas être null lorsqu'il est fourni"));
        // role inconnu
        perform(put("/api/users/" + user.getId()), token, json("name", "Autre", "email", "autre@example.com", "role", "ROOT"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.role").exists());
        // role manquant
        perform(put("/api/users/" + user.getId()), token, json("name", "Autre", "email", "autre@example.com"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.role").exists());

        User after = userRepository.findById(user.getId()).orElseThrow();
        assertThat(after.getName()).isEqualTo(before.getName());
        assertThat(after.getEmail()).isEqualTo(before.getEmail());
        assertThat(after.getRole()).isEqualTo(Role.USER);
        assertThat(after.getPasswordHash()).isEqualTo(before.getPasswordHash());
    }

    @Test
    void ressourceAbsenteRenvoie404() throws Exception {
        String token = adminToken();
        perform(get("/api/users/999999"), token, null).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        perform(put("/api/users/999999"), token, json("name", "Fantôme", "email", "f@example.com", "role", "USER", "password", "MotDePasse-1"))
                .andExpect(status().isNotFound());
        assertThat(userRepository.findByEmail("f@example.com")).isEmpty();
        perform(get("/api/users/abc"), token, null).andExpect(status().isBadRequest());
    }

    @Test
    void lesErreursNExposentNiMotDePasseNiHachage() throws Exception {
        String body = perform(post("/api/users"), adminToken(),
                json("name", "X", "email", "x@example.com", "password", "Secret-Tres-Visible-123456789012345678901234567890123456789012345678901234567890", "role", "USER"))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("Secret-Tres-Visible").doesNotContain("$2a$");
    }
}
