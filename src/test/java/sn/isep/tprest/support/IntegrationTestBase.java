package sn.isep.tprest.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.repository.ProductRepository;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.security.JwtService;

/**
 * Base des tests d'intégration : contexte Spring complet, configuration de sécurité réelle,
 * MySQL réel sur la base dédiée tp_rest_test (profil test).
 * <p>
 * Chaque test repart d'une base contenant un ADMIN et un USER de test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
public abstract class IntegrationTestBase {

    /** Mots de passe de test fictifs, utilisés uniquement dans la base de test. */
    protected static final String ADMIN_EMAIL = "admin.test@example.com";
    protected static final String ADMIN_PASSWORD = "Admin-Test-Pass-1";
    protected static final String USER_EMAIL = "user.test@example.com";
    protected static final String USER_PASSWORD = "User-Test-Pass-1";

    static {
        // Clé JWT aléatoire générée pour la durée des tests (aucune clé écrite en dur).
        if (System.getenv("JWT_SECRET_BASE64") == null && System.getProperty("JWT_SECRET_BASE64") == null) {
            byte[] key = new byte[32];
            new SecureRandom().nextBytes(key);
            System.setProperty("JWT_SECRET_BASE64", Base64.getEncoder().encodeToString(key));
        }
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
    @Autowired
    protected JwtService jwtService;
    @Autowired
    protected JdbcTemplate jdbc;

    protected User admin;
    protected User user;
    protected String adminToken;
    protected String userToken;

    @BeforeEach
    void resetDatabase() {
        String database = jdbc.queryForObject("select database()", String.class);
        assertThat(database)
                .as("Les tests d'intégration doivent tourner sur une base dédiée dont le nom finit par _test")
                .endsWith("_test");

        productRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        admin = userRepository.save(new User("Admin Test", ADMIN_EMAIL, passwordEncoder.encode(ADMIN_PASSWORD), Role.ADMIN));
        user = userRepository.save(new User("User Test", USER_EMAIL, passwordEncoder.encode(USER_PASSWORD), Role.USER));
        adminToken = jwtService.generateToken(admin);
        userToken = jwtService.generateToken(user);
    }

    // ------------------------------------------------------------------ helpers HTTP

    protected ResultActions getAs(String token, String uri) throws Exception {
        return mvc.perform(withToken(get(uri), token));
    }

    protected ResultActions postAs(String token, String uri, Object body) throws Exception {
        return mvc.perform(withToken(post(uri), token).contentType(MediaType.APPLICATION_JSON).content(toJson(body)));
    }

    protected ResultActions putAs(String token, String uri, Object body) throws Exception {
        return mvc.perform(withToken(put(uri), token).contentType(MediaType.APPLICATION_JSON).content(toJson(body)));
    }

    protected ResultActions deleteAs(String token, String uri) throws Exception {
        return mvc.perform(withToken(delete(uri), token));
    }

    protected MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder builder, String token) {
        return token == null ? builder : builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    /** Une chaîne est envoyée telle quelle (JSON brut) ; un objet est sérialisé. */
    protected String toJson(Object body) throws Exception {
        return body instanceof String raw ? raw : objectMapper.writeValueAsString(body);
    }

    protected JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    protected String login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", password))))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return json(result).get("accessToken").asText();
    }

    /** Map ordonnée acceptant les valeurs null (pour tester « null » différemment de « absent »). */
    protected static Map<String, Object> body(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    // ------------------------------------------------------------------ état de la base

    /** Instantané des tables pour vérifier qu'une requête refusée n'a rien modifié. */
    protected String usersSnapshot() {
        return jdbc.queryForList("select id, name, email, password_hash, role from users order by id").toString();
    }

    protected String productsSnapshot() {
        return jdbc.queryForList("select id, name, description, price from products order by id").toString();
    }

    /** Vérifie qu'un corps de réponse ne contient ni hachage BCrypt ni mot de passe donné. */
    protected static void assertNoSecrets(String responseBody, String... rawPasswords) {
        assertThat(responseBody).doesNotContain("$2a$").doesNotContain("$2b$").doesNotContain("$2y$")
                .doesNotContain("passwordHash").doesNotContain("password_hash");
        for (String raw : rawPasswords) {
            assertThat(responseBody).doesNotContain(raw);
        }
    }
}
