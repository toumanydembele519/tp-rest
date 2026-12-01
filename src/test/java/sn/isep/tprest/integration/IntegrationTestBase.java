package sn.isep.tprest.integration;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.repository.ProductRepository;
import sn.isep.tprest.repository.UserRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.security.SecureRandom;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'integration avec la configuration de securite REELLE et PostgreSQL (base tp_rest_test).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestBase {

    public static final String JWT_SECRET_BASE64;

    static {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        JWT_SECRET_BASE64 = Base64.getEncoder().encodeToString(key);
    }

    protected static final String ADMIN_EMAIL = "admin@example.com";
    protected static final String ADMIN_PASSWORD = "Admin-Test-Pass-1";
    protected static final String USER_EMAIL = "user@example.com";
    protected static final String USER_PASSWORD = "User-Test-Pass-1";

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("app.jwt.secret-base64", () -> JWT_SECRET_BASE64);
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected ProductRepository productRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    protected User admin;
    protected User user;

    @BeforeEach
    void resetDatabase() {
        productRepository.deleteAll();
        userRepository.deleteAll();
        admin = userRepository.save(new User("Admin Test", ADMIN_EMAIL, passwordEncoder.encode(ADMIN_PASSWORD), Role.ADMIN));
        user = userRepository.save(new User("User Test", USER_EMAIL, passwordEncoder.encode(USER_PASSWORD), Role.USER));
    }

    protected String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "password", password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asString();
    }

    protected String adminToken() throws Exception {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    protected String userToken() throws Exception {
        return login(USER_EMAIL, USER_PASSWORD);
    }

    protected ResultActions perform(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
    }

    protected JsonNode readJson(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    /** Construit un objet JSON a partir de paires cle/valeur (valeur null => null JSON). */
    protected String json(Object... keyValues) {
        var node = objectMapper.createObjectNode();
        for (int i = 0; i < keyValues.length; i += 2) {
            String key = (String) keyValues[i];
            Object value = keyValues[i + 1];
            if (value == null) {
                node.putNull(key);
            } else if (value instanceof java.math.BigDecimal bd) {
                node.put(key, bd);
            } else if (value instanceof Number n) {
                node.put(key, new java.math.BigDecimal(n.toString()));
            } else {
                node.put(key, value.toString());
            }
        }
        return node.toString();
    }
}
