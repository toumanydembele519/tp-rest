package sn.isep.tprest.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.entity.User;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cas valides, invalides et aux limites (tableau X.3), appliques a POST et PUT
 * pour chaque ressource, avec un compte qui possede les droits. Chaque refus verifie que la base n'a pas change.
 */
class ValidationIntegrationTest extends IntegrationTestBase {

    /** Email valide de 254 caracteres : partie locale 64, labels de domaine <= 63. */
    static final String EMAIL_254 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(57) + ".com";
    static final String EMAIL_255 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(58) + ".com";

    // ---------- Helpers ----------

    private ObjectNode validProduct() {
        ObjectNode n = objectMapper.createObjectNode();
        n.put("name", "Clavier");
        n.put("description", "Clavier mécanique");
        n.put("price", new BigDecimal("12.34"));
        return n;
    }

    private ObjectNode validUserCreate() {
        ObjectNode n = objectMapper.createObjectNode();
        n.put("name", "Moussa Fall");
        n.put("email", "moussa@example.com");
        n.put("password", "MotDePasse-1");
        n.put("role", "USER");
        return n;
    }

    private ObjectNode validUserUpdate() {
        ObjectNode n = validUserCreate();
        n.remove("password");
        return n;
    }

    private ObjectNode validRegister() {
        ObjectNode n = validUserCreate();
        n.remove("role");
        return n;
    }

    /** Remplace la valeur d'un champ par un fragment JSON brut (ou supprime le champ si raw == null). */
    private String withRaw(ObjectNode base, String field, String raw) {
        ObjectNode copy = base.deepCopy();
        if (raw == null) {
            copy.remove(field);
            return copy.toString();
        }
        // Insertion textuelle : conserve exactement l'ecriture du nombre (ex. 1.230)
        copy.put(field, "__RAW__");
        return copy.toString().replace("\"__RAW__\"", raw);
    }

    private static String q(String s) {
        return "\"" + s + "\"";
    }

    private Product existingProduct() {
        return productRepository.save(new Product("Origine", "desc origine", new BigDecimal("5.00")));
    }

    private void assertProductUnchanged(Product p) {
        Product now = productRepository.findById(p.getId()).orElseThrow();
        assertThat(now.getName()).isEqualTo("Origine");
        assertThat(now.getDescription()).isEqualTo("desc origine");
        assertThat(now.getPrice()).isEqualByComparingTo("5.00");
        assertThat(productRepository.count()).isEqualTo(1);
    }

    private void assertUserUnchanged(User before) {
        User now = userRepository.findById(before.getId()).orElseThrow();
        assertThat(now.getName()).isEqualTo(before.getName());
        assertThat(now.getEmail()).isEqualTo(before.getEmail());
        assertThat(now.getRole()).isEqualTo(before.getRole());
        assertThat(now.getPasswordHash()).isEqualTo(before.getPasswordHash());
        assertThat(userRepository.count()).isEqualTo(2);
    }

    // ---------- Produits : nom ----------

    static Stream<Arguments> nomsInvalides() {
        return Stream.of(
                Arguments.of("absent", null), Arguments.of("null", "null"), Arguments.of("vide", q("")),
                Arguments.of("espaces", q("     ")), Arguments.of("1 caractere apres trim", q("  a  ")),
                Arguments.of("101 caracteres", q("n".repeat(101))));
    }

    static Stream<Arguments> nomsValides() {
        return Stream.of(
                Arguments.of(q("ab"), "ab"), Arguments.of(q("n".repeat(100)), "n".repeat(100)),
                Arguments.of(q("  Clavier  "), "Clavier"), Arguments.of(q("  " + "n".repeat(100) + "  "), "n".repeat(100)));
    }

    @ParameterizedTest(name = "POST/PUT produit, nom {0} -> 400")
    @MethodSource("nomsInvalides")
    void produitNomInvalide(String label, String raw) throws Exception {
        String token = adminToken();
        Product p = existingProduct();
        perform(post("/api/products"), token, withRaw(validProduct(), "name", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        perform(put("/api/products/" + p.getId()), token, withRaw(validProduct(), "name", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        assertProductUnchanged(p);
    }

    @ParameterizedTest(name = "POST/PUT produit, nom {0} valide")
    @MethodSource("nomsValides")
    void produitNomValide(String raw, String stored) throws Exception {
        String token = adminToken();
        long id = readJson(perform(post("/api/products"), token, withRaw(validProduct(), "name", raw))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value(stored))).get("id").asLong();
        assertThat(productRepository.findById(id).orElseThrow().getName()).isEqualTo(stored);
        perform(put("/api/products/" + id), token, withRaw(validProduct(), "name", raw))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value(stored));
    }

    // ---------- Produits : description ----------

    @ParameterizedTest(name = "description {0} valide")
    @ValueSource(strings = {"ABSENT", "null", "\"\"", "MAX"})
    void produitDescriptionValide(String raw) throws Exception {
        String value = switch (raw) {
            case "ABSENT" -> null;
            case "MAX" -> q("d".repeat(1000));
            default -> raw;
        };
        String token = adminToken();
        long id = readJson(perform(post("/api/products"), token, withRaw(validProduct(), "description", value))
                .andExpect(status().isCreated())).get("id").asLong();
        perform(put("/api/products/" + id), token, withRaw(validProduct(), "description", value)).andExpect(status().isOk());
    }

    @Test
    void produitDescription1001CaracteresRefuseeSansTroncature() throws Exception {
        String token = adminToken();
        Product p = existingProduct();
        String raw = q("d".repeat(1001));
        perform(post("/api/products"), token, withRaw(validProduct(), "description", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.description").exists());
        perform(put("/api/products/" + p.getId()), token, withRaw(validProduct(), "description", raw))
                .andExpect(status().isBadRequest());
        assertProductUnchanged(p);
    }

    // ---------- Produits : prix ----------

    @ParameterizedTest(name = "prix {0} valide")
    @ValueSource(strings = {"0.01", "1", "12.34"})
    void produitPrixValide(String raw) throws Exception {
        String token = adminToken();
        long id = readJson(perform(post("/api/products"), token, withRaw(validProduct(), "price", raw))
                .andExpect(status().isCreated())).get("id").asLong();
        assertThat(productRepository.findById(id).orElseThrow().getPrice()).isEqualByComparingTo(raw);
        perform(put("/api/products/" + id), token, withRaw(validProduct(), "price", raw)).andExpect(status().isOk());
    }

    @ParameterizedTest(name = "prix {0} -> 400")
    @ValueSource(strings = {"ABSENT", "null", "0", "0.00", "-1", "-0.01", "1.234", "1.230"})
    void produitPrixInvalide(String raw) throws Exception {
        String value = "ABSENT".equals(raw) ? null : raw;
        String token = adminToken();
        Product p = existingProduct();
        perform(post("/api/products"), token, withRaw(validProduct(), "price", value))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.price").exists());
        perform(put("/api/products/" + p.getId()), token, withRaw(validProduct(), "price", value))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.price").exists());
        assertProductUnchanged(p);
    }

    @Test
    void produitCorpsJsonMalFormeOuIncorrect() throws Exception {
        String token = adminToken();
        Product p = existingProduct();
        perform(post("/api/products"), token, "{\"name\":\"Clavier\",").andExpect(status().isBadRequest());
        perform(post("/api/products"), token, "{\"name\":\"Clavier\",\"price\":\"abc\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.price").exists());
        perform(put("/api/products/" + p.getId()), token, "[1,2]").andExpect(status().isBadRequest());
        assertProductUnchanged(p);
    }

    // ---------- Utilisateurs : nom ----------

    @ParameterizedTest(name = "POST/PUT utilisateur et inscription, nom {0} -> 400")
    @MethodSource("nomsInvalides")
    void utilisateurNomInvalide(String label, String raw) throws Exception {
        String token = adminToken();
        perform(post("/api/users"), token, withRaw(validUserCreate(), "name", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        perform(post("/api/auth/register"), null, withRaw(validRegister(), "name", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        perform(put("/api/users/" + user.getId()), token, withRaw(validUserUpdate(), "name", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        assertUserUnchanged(user);
    }

    @ParameterizedTest(name = "utilisateur, nom {0} valide")
    @MethodSource("nomsValides")
    void utilisateurNomValide(String raw, String stored) throws Exception {
        String token = adminToken();
        long id = readJson(perform(post("/api/users"), token, withRaw(validUserCreate(), "name", raw))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value(stored))).get("id").asLong();
        assertThat(userRepository.findById(id).orElseThrow().getName()).isEqualTo(stored);
        perform(put("/api/users/" + id), token, withRaw(validUserUpdate(), "name", raw))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value(stored));
    }

    // ---------- Utilisateurs : email ----------

    static Stream<Arguments> emailsInvalides() {
        return Stream.of(
                Arguments.of("absent", null), Arguments.of("null", "null"), Arguments.of("vide", q("")),
                Arguments.of("sans arobase", q("moussa.example.com")), Arguments.of("double arobase", q("a@@example.com")),
                Arguments.of("espace interne", q("mou ssa@example.com")), Arguments.of("255 caracteres", q(EMAIL_255)));
    }

    @ParameterizedTest(name = "email {0} -> 400")
    @MethodSource("emailsInvalides")
    void utilisateurEmailInvalide(String label, String raw) throws Exception {
        String token = adminToken();
        perform(post("/api/users"), token, withRaw(validUserCreate(), "email", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        perform(post("/api/auth/register"), null, withRaw(validRegister(), "email", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        perform(put("/api/users/" + user.getId()), token, withRaw(validUserUpdate(), "email", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        assertUserUnchanged(user);
    }

    @Test
    void utilisateurEmailValideNormaliseEt254Caracteres() throws Exception {
        assertThat(EMAIL_254).hasSize(254);
        assertThat(EMAIL_255).hasSize(255);
        String token = adminToken();
        perform(post("/api/users"), token, withRaw(validUserCreate(), "email", q("  Moussa.FALL@Example.COM  ")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value("moussa.fall@example.com"));
        long id = readJson(perform(post("/api/auth/register"), null, withRaw(validRegister(), "email", q(EMAIL_254.toUpperCase())))
                .andExpect(status().isCreated())).get("id").asLong();
        assertThat(userRepository.findById(id).orElseThrow().getEmail()).isEqualTo(EMAIL_254);
        perform(put("/api/users/" + user.getId()), token, withRaw(validUserUpdate(), "email", q(" NEW@EXAMPLE.COM ")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("new@example.com"));
    }

    // ---------- Utilisateurs : mot de passe ----------

    @ParameterizedTest(name = "mot de passe valide de longueur {0}")
    @ValueSource(ints = {8, 72})
    void motDePasseLimitesValides(int length) throws Exception {
        String password = "p".repeat(length - 2) + " x"; // contient un espace conserve
        String token = adminToken();
        long id = readJson(perform(post("/api/users"), token, withRaw(validUserCreate(), "password", q(password)))
                .andExpect(status().isCreated())).get("id").asLong();
        assertThat(passwordEncoder.matches(password, userRepository.findById(id).orElseThrow().getPasswordHash())).isTrue();
        perform(put("/api/users/" + id), token, withRaw(validUserUpdate(), "password", q(password))).andExpect(status().isOk());
        perform(post("/api/auth/register"), null,
                withRaw(withRawNode(validRegister(), "email", q("reg" + length + "@example.com")), "password", q(password)))
                .andExpect(status().isCreated());
    }

    private ObjectNode withRawNode(ObjectNode base, String field, String raw) {
        return (ObjectNode) objectMapper.readTree(withRaw(base, field, raw));
    }

    @Test
    void motDePasseContenuConserveAvecEspacesEtUnicode() throws Exception {
        String password = "  été 2026 🔐 ";
        long id = readJson(perform(post("/api/auth/register"), null, withRaw(validRegister(), "password", q(password)))
                .andExpect(status().isCreated())).get("id").asLong();
        assertThat(passwordEncoder.matches(password, userRepository.findById(id).orElseThrow().getPasswordHash())).isTrue();
        perform(post("/api/auth/login"), null, json("email", "moussa@example.com", "password", password)).andExpect(status().isOk());
    }

    static Stream<Arguments> motsDePasseInvalides() {
        return Stream.of(Arguments.of("7 caracteres", q("1234567")), Arguments.of("73 caracteres", q("p".repeat(73))),
                Arguments.of("null", "null"));
    }

    @ParameterizedTest(name = "mot de passe {0} -> 400")
    @MethodSource("motsDePasseInvalides")
    void motDePasseInvalide(String label, String raw) throws Exception {
        String token = adminToken();
        perform(post("/api/users"), token, withRaw(validUserCreate(), "password", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        perform(post("/api/auth/register"), null, withRaw(validRegister(), "password", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        perform(put("/api/users/" + user.getId()), token, withRaw(validUserUpdate(), "password", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        assertUserUnchanged(user);
    }

    @Test
    void motDePasseAbsentALaCreationRefuse() throws Exception {
        perform(post("/api/users"), adminToken(), withRaw(validUserCreate(), "password", null))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        perform(post("/api/auth/register"), null, withRaw(validRegister(), "password", null))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        assertUserUnchanged(user);
    }

    // ---------- Utilisateurs : role ----------

    @ParameterizedTest(name = "role {0} accepte en creation et modification administratives")
    @ValueSource(strings = {"USER", "ADMIN"})
    void roleValide(String role) throws Exception {
        String token = adminToken();
        long id = readJson(perform(post("/api/users"), token, withRaw(validUserCreate(), "role", q(role)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value(role))).get("id").asLong();
        perform(put("/api/users/" + id), token, withRaw(validUserUpdate(), "role", q(role)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value(role));
    }

    @ParameterizedTest(name = "role {0} -> 400")
    @ValueSource(strings = {"ABSENT", "null", "\"SUPERADMIN\"", "\"user\"", "\"\"", "1"})
    void roleInvalide(String raw) throws Exception {
        String value = "ABSENT".equals(raw) ? null : raw;
        String token = adminToken();
        perform(post("/api/users"), token, withRaw(validUserCreate(), "role", value))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.role").exists());
        perform(put("/api/users/" + user.getId()), token, withRaw(validUserUpdate(), "role", value))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.role").exists());
        assertUserUnchanged(user);
    }

    @ParameterizedTest(name = "role {0} fourni a l'inscription publique -> 400")
    @ValueSource(strings = {"\"USER\"", "\"ADMIN\"", "null"})
    void roleFourniALInscription(String raw) throws Exception {
        perform(post("/api/auth/register"), null, withRaw(validRegister(), "role", raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.role").exists());
        assertUserUnchanged(user);
    }

    @Test
    void formatDErreurCommun() throws Exception {
        String body = perform(post("/api/products"), adminToken(), withRaw(validProduct(), "price", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Données invalides"))
                .andExpect(jsonPath("$.errors.price").value("Le prix doit être strictement positif"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContainIgnoringCase("exception").doesNotContainIgnoringCase("sql");
    }

}
