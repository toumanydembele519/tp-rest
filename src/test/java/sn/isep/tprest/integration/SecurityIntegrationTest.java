package sn.isep.tprest.integration;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.entity.Role;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityIntegrationTest extends IntegrationTestBase {

    private SecretKey testKey() {
        return Keys.hmacShaKeyFor(Base64.getDecoder().decode(JWT_SECRET_BASE64));
    }

    private void expect401(String token) throws Exception {
        perform(get("/api/products"), token, null)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void tokenAbsentRenvoie401Json() throws Exception {
        perform(get("/api/products"), null, null)
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.status").value(401));
        perform(get("/api/users"), null, null).andExpect(status().isUnauthorized());
        perform(post("/api/products"), null, json("name", "Clavier", "price", 10)).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenMalFormeRenvoie401() throws Exception {
        expect401("pas-un-jwt");
        expect401("abc.def.ghi");
        perform(get("/api/products").header("Authorization", "Basic dXNlcjpwYXNz"), null, null)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenAltereRenvoie401() throws Exception {
        String token = userToken();
        String[] parts = token.split("\\.");
        // payload modifie : sub d'un autre compte (l'admin), signature d'origine conservee
        String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"" + admin.getId() + "\",\"iat\":" + Instant.now().getEpochSecond()
                        + ",\"exp\":" + (Instant.now().getEpochSecond() + 900) + "}").getBytes(StandardCharsets.UTF_8));
        expect401(parts[0] + "." + forgedPayload + "." + parts[2]);
        // signature modifiee
        char last = parts[2].charAt(5);
        String sig = parts[2].substring(0, 5) + (last == 'A' ? 'B' : 'A') + parts[2].substring(6);
        expect401(parts[0] + "." + parts[1] + "." + sig);
    }

    @Test
    void tokenNonSigneRenvoie401() throws Exception {
        long now = Instant.now().getEpochSecond();
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"" + admin.getId() + "\",\"iat\":" + now + ",\"exp\":" + (now + 900) + "}").getBytes(StandardCharsets.UTF_8));
        expect401(header + "." + payload + ".");
    }

    @Test
    void tokenSigneAvecUneAutreCleRenvoie401() throws Exception {
        byte[] other = new byte[32];
        new SecureRandom().nextBytes(other);
        String token = Jwts.builder().subject(String.valueOf(admin.getId()))
                .issuedAt(new Date()).expiration(Date.from(Instant.now().plusSeconds(900)))
                .signWith(Keys.hmacShaKeyFor(other), Jwts.SIG.HS256).compact();
        expect401(token);
    }

    @Test
    void tokenAvecUnAutreAlgorithmeRenvoie401() throws Exception {
        byte[] longKey = new byte[64];
        new SecureRandom().nextBytes(longKey);
        // Meme famille HMAC mais HS512 : l'algorithme attendu est HS256 uniquement
        String token = Jwts.builder().subject(String.valueOf(admin.getId()))
                .issuedAt(new Date()).expiration(Date.from(Instant.now().plusSeconds(900)))
                .signWith(Keys.hmacShaKeyFor(longKey), Jwts.SIG.HS512).compact();
        expect401(token);
    }

    @Test
    void tokenExpireRenvoie401() throws Exception {
        Instant past = Instant.now().minusSeconds(3600);
        String token = Jwts.builder().subject(String.valueOf(admin.getId()))
                .issuedAt(Date.from(past)).expiration(Date.from(past.plusSeconds(900)))
                .signWith(testKey(), Jwts.SIG.HS256).compact();
        perform(get("/api/products"), token, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("expiré")));
    }

    @Test
    void tokenValideSigneAvecLaBonneCleEstAccepte() throws Exception {
        String token = Jwts.builder().subject(String.valueOf(user.getId()))
                .issuedAt(new Date()).expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(testKey(), Jwts.SIG.HS256).compact();
        perform(get("/api/products"), token, null).andExpect(status().isOk());
    }

    @Test
    void comparaisonDesDroitsUserEtAdminSurLesMemesRoutes() throws Exception {
        String userToken = userToken();
        String adminToken = adminToken();
        String product = json("name", "Clavier", "price", "12.34");

        // Lecture des produits : USER et ADMIN
        perform(get("/api/products"), userToken, null).andExpect(status().isOk());
        perform(get("/api/products"), adminToken, null).andExpect(status().isOk());

        // Ecriture des produits : ADMIN uniquement
        perform(post("/api/products"), userToken, product).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        perform(post("/api/products"), adminToken, product).andExpect(status().isCreated());

        // Gestion des utilisateurs : ADMIN uniquement, y compris pour consulter son propre compte
        perform(get("/api/users"), userToken, null).andExpect(status().isForbidden());
        perform(get("/api/users/" + user.getId()), userToken, null).andExpect(status().isForbidden());
        perform(put("/api/users/" + user.getId()), userToken,
                json("name", "User Test", "email", USER_EMAIL, "role", "ADMIN")).andExpect(status().isForbidden());
        perform(delete("/api/users/" + admin.getId()), userToken, null).andExpect(status().isForbidden());
        perform(get("/api/users"), adminToken, null).andExpect(status().isOk());
        assertThat(userRepository.findById(user.getId()).orElseThrow().getRole()).isEqualTo(Role.USER);
    }

    @Test
    void compteSupprimeAvecTokenDejaEmisRenvoie401() throws Exception {
        String token = userToken();
        perform(get("/api/products"), token, null).andExpect(status().isOk());
        perform(delete("/api/users/" + user.getId()), adminToken(), null).andExpect(status().isNoContent());
        perform(get("/api/products"), token, null).andExpect(status().isUnauthorized());
    }

    @Test
    void changementDeRoleAppliqueDesLaRequeteSuivante() throws Exception {
        String adminToken = adminToken();
        String userToken = userToken();
        // Promotion du USER : son token deja emis obtient les droits ADMIN
        perform(put("/api/users/" + user.getId()), adminToken,
                json("name", "User Test", "email", USER_EMAIL, "role", "ADMIN")).andExpect(status().isOk());
        perform(get("/api/users"), userToken, null).andExpect(status().isOk());
        // Retrogradation de l'admin : son token perd les droits ADMIN
        perform(put("/api/users/" + admin.getId()), userToken,
                json("name", "Admin Test", "email", ADMIN_EMAIL, "role", "USER")).andExpect(status().isOk());
        perform(get("/api/users"), adminToken, null).andExpect(status().isForbidden());
        perform(get("/api/products"), adminToken, null).andExpect(status().isOk());
    }

    @Test
    void changementDeMotDePasseNouvelleValeurAccepteeAncienneRefusee() throws Exception {
        perform(put("/api/users/" + user.getId()), adminToken(),
                json("name", "User Test", "email", USER_EMAIL, "role", "USER", "password", "Nouveau-Pass-2026"))
                .andExpect(status().isOk());
        perform(post("/api/auth/login"), null, json("email", USER_EMAIL, "password", USER_PASSWORD))
                .andExpect(status().isUnauthorized());
        perform(post("/api/auth/login"), null, json("email", USER_EMAIL, "password", "Nouveau-Pass-2026"))
                .andExpect(status().isOk());
    }

    @Test
    void documentationAccessibleSansToken() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/products'].get.security[0].bearerAuth").exists());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
    }

    @Test
    void aucuneSessionNiCookieDAuthentification() throws Exception {
        MvcResult result = perform(get("/api/products"), adminToken(), null).andExpect(status().isOk()).andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
        MvcResult login = perform(post("/api/auth/login"), null, json("email", ADMIN_EMAIL, "password", ADMIN_PASSWORD))
                .andReturn();
        assertThat(login.getRequest().getSession(false)).isNull();
        assertThat(login.getResponse().getHeader("Set-Cookie")).isNull();
    }
}
