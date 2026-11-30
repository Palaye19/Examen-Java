package sn.isep.tprest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.support.IntegrationTestBase;

/**
 * Tableau X.3 : cas valides, limites et invalides sur POST et PUT, pour chaque ressource,
 * appelés avec un compte ADMIN. Chaque refus est vérifié : 400 et base inchangée.
 */
class ValidationIntegrationTest extends IntegrationTestBase {

    private static final Object ABSENT = new Object();

    static final String EMAIL_254 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "."
            + "d".repeat(57) + ".com";
    static final String EMAIL_255 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "."
            + "d".repeat(58) + ".com";

    // ================================================================== PRODUITS

    /** Corps produit en JSON brut : le prix est écrit tel quel (1.230 reste 1.230). */
    private static String productJson(Object name, Object description, String priceLiteral) {
        StringJoiner json = new StringJoiner(",", "{", "}");
        if (name != ABSENT) {
            json.add("\"name\":" + literal(name));
        }
        if (description != ABSENT) {
            json.add("\"description\":" + literal(description));
        }
        if (priceLiteral != null) {
            json.add("\"price\":" + priceLiteral);
        }
        return json.toString();
    }

    private static String literal(Object value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    static Stream<Arguments> validProducts() {
        return Stream.of(
                Arguments.of("nom de 2 caractères", productJson("Ab", ABSENT, "1"), "Ab"),
                Arguments.of("nom de 100 caractères", productJson("N".repeat(100), ABSENT, "1"), "N".repeat(100)),
                Arguments.of("espaces retirés", productJson("  Clavier  ", ABSENT, "1"), "Clavier"),
                Arguments.of("description absente", productJson("Clavier", ABSENT, "1"), "Clavier"),
                Arguments.of("description null", productJson("Clavier", null, "1"), "Clavier"),
                Arguments.of("description vide", productJson("Clavier", "", "1"), "Clavier"),
                Arguments.of("description de 1000", productJson("Clavier", "d".repeat(1000), "1"), "Clavier"),
                Arguments.of("prix 0.01", productJson("Clavier", ABSENT, "0.01"), "Clavier"),
                Arguments.of("prix 1", productJson("Clavier", ABSENT, "1"), "Clavier"),
                Arguments.of("prix 12.34", productJson("Clavier", ABSENT, "12.34"), "Clavier"));
    }

    static Stream<Arguments> invalidProducts() {
        return Stream.of(
                Arguments.of("nom absent", productJson(ABSENT, ABSENT, "1"), "name"),
                Arguments.of("nom null", productJson(null, ABSENT, "1"), "name"),
                Arguments.of("nom vide", productJson("", ABSENT, "1"), "name"),
                Arguments.of("nom d'espaces", productJson("    ", ABSENT, "1"), "name"),
                Arguments.of("nom de 1 caractère", productJson("A", ABSENT, "1"), "name"),
                Arguments.of("nom de 1 après nettoyage", productJson("  A  ", ABSENT, "1"), "name"),
                Arguments.of("nom de 101 caractères", productJson("N".repeat(101), ABSENT, "1"), "name"),
                Arguments.of("description de 1001", productJson("Clavier", "d".repeat(1001), "1"), "description"),
                Arguments.of("prix absent", productJson("Clavier", ABSENT, null), "price"),
                Arguments.of("prix null", productJson("Clavier", ABSENT, "null"), "price"),
                Arguments.of("prix zéro", productJson("Clavier", ABSENT, "0"), "price"),
                Arguments.of("prix négatif", productJson("Clavier", ABSENT, "-1"), "price"),
                Arguments.of("prix 1.234", productJson("Clavier", ABSENT, "1.234"), "price"),
                Arguments.of("prix 1.230", productJson("Clavier", ABSENT, "1.230"), "price"));
    }

    @ParameterizedTest(name = "POST produit valide : {0}")
    @MethodSource("validProducts")
    void validProductPost(String label, String json, String storedName) throws Exception {
        MvcResult result = postAs(adminToken, "/api/products", json).andExpect(status().isCreated()).andReturn();
        long id = json(result).get("id").asLong();
        assertThat(productRepository.findById(id).orElseThrow().getName()).isEqualTo(storedName);
    }

    @ParameterizedTest(name = "PUT produit valide : {0}")
    @MethodSource("validProducts")
    void validProductPut(String label, String json, String storedName) throws Exception {
        Product p = productRepository.save(new Product("Origine", "Desc", new BigDecimal("9.99")));
        putAs(adminToken, "/api/products/" + p.getId(), json).andExpect(status().isOk());
        assertThat(productRepository.findById(p.getId()).orElseThrow().getName()).isEqualTo(storedName);
    }

    @ParameterizedTest(name = "POST produit invalide : {0}")
    @MethodSource("invalidProducts")
    void invalidProductPost(String label, String json, String field) throws Exception {
        String before = productsSnapshot();
        postAs(adminToken, "/api/products", json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors." + field).exists());
        assertThat(productsSnapshot()).isEqualTo(before);
    }

    @ParameterizedTest(name = "PUT produit invalide : {0}")
    @MethodSource("invalidProducts")
    void invalidProductPut(String label, String json, String field) throws Exception {
        Product p = productRepository.save(new Product("Origine", "Desc", new BigDecimal("9.99")));
        String before = productsSnapshot();
        putAs(adminToken, "/api/products/" + p.getId(), json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
        assertThat(productsSnapshot()).isEqualTo(before);
    }

    // ================================================================== UTILISATEURS

    private static Map<String, Object> userBody(String field, Object value, boolean withPassword, boolean withRole) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Fatou Sall");
        body.put("email", "fatou.sall@example.com");
        if (withPassword) {
            body.put("password", "Password-123");
        }
        if (withRole) {
            body.put("role", "USER");
        }
        if (field != null) {
            if (value == ABSENT) {
                body.remove(field);
            } else {
                body.put(field, value);
            }
        }
        return body;
    }

    /** {champ, valeur} valides pour création (avec password) et modification. */
    static Stream<Arguments> validUserFields() {
        List<Arguments> cases = new ArrayList<>(List.of(
                Arguments.of("name", "Ab"),
                Arguments.of("name", "N".repeat(100)),
                Arguments.of("name", "  Fatou  "),
                Arguments.of("email", "  Fatou.SALL@Example.com  "),
                Arguments.of("email", EMAIL_254),
                Arguments.of("password", "x".repeat(8)),
                Arguments.of("password", "x".repeat(72)),
                Arguments.of("password", "  mot de passe avec espaces  "),
                Arguments.of("role", "USER"),
                Arguments.of("role", "ADMIN")));
        return cases.stream();
    }

    static Stream<Arguments> invalidUserFields() {
        return Stream.of(
                Arguments.of("name", ABSENT), Arguments.of("name", null), Arguments.of("name", ""),
                Arguments.of("name", "   "), Arguments.of("name", "A"), Arguments.of("name", "  A  "),
                Arguments.of("name", "N".repeat(101)),
                Arguments.of("email", ABSENT), Arguments.of("email", null), Arguments.of("email", "pas-un-email"),
                Arguments.of("email", "a@b"), Arguments.of("email", EMAIL_255),
                Arguments.of("password", null), Arguments.of("password", "x".repeat(7)),
                Arguments.of("password", "x".repeat(73)),
                Arguments.of("role", "SUPERADMIN"), Arguments.of("role", ABSENT), Arguments.of("role", null));
    }

    @ParameterizedTest(name = "POST utilisateur valide : {0}")
    @MethodSource("validUserFields")
    void validUserPost(String field, Object value) throws Exception {
        postAs(adminToken, "/api/users", userBody(field, value, true, true)).andExpect(status().isCreated());
    }

    @ParameterizedTest(name = "PUT utilisateur valide : {0}")
    @MethodSource("validUserFields")
    void validUserPut(String field, Object value) throws Exception {
        putAs(adminToken, "/api/users/" + user.getId(), userBody(field, value, false, true)).andExpect(status().isOk());
    }

    @ParameterizedTest(name = "POST utilisateur invalide : {0} = {1}")
    @MethodSource("invalidUserFields")
    void invalidUserPost(String field, Object value) throws Exception {
        String before = usersSnapshot();
        postAs(adminToken, "/api/users", userBody(field, value, true, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors." + field).exists());
        assertThat(usersSnapshot()).isEqualTo(before);
    }

    @ParameterizedTest(name = "PUT utilisateur invalide : {0} = {1}")
    @MethodSource("invalidUserFields")
    void invalidUserPut(String field, Object value) throws Exception {
        String before = usersSnapshot();
        putAs(adminToken, "/api/users/" + user.getId(), userBody(field, value, false, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
        assertThat(usersSnapshot()).isEqualTo(before);
    }

    @Test
    void passwordAbsentOnCreateIsRefused() throws Exception {
        String before = usersSnapshot();
        postAs(adminToken, "/api/users", userBody("password", ABSENT, true, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
        postAs(null, "/api/auth/register", userBody("password", ABSENT, false, false))
                .andExpect(status().isBadRequest());
        assertThat(usersSnapshot()).isEqualTo(before);
    }

    @Test
    void normalizedValuesAreStored() throws Exception {
        MvcResult result = postAs(adminToken, "/api/users",
                Map.of("name", "  Fatou Sall  ", "email", "  FATOU.Sall@Example.COM ", "password", "  espaces  12 ",
                        "role", "USER"))
                .andExpect(status().isCreated()).andReturn();
        long id = json(result).get("id").asLong();
        var row = jdbc.queryForMap("select name, email, password_hash from users where id = ?", id);
        assertThat(row.get("name")).isEqualTo("Fatou Sall");
        assertThat(row.get("email")).isEqualTo("fatou.sall@example.com");
        assertThat(passwordEncoder.matches("  espaces  12 ", (String) row.get("password_hash"))).isTrue();
        assertThat(passwordEncoder.matches("espaces  12", (String) row.get("password_hash"))).isFalse();
    }

    @Test
    void registerAppliesSameRules() throws Exception {
        String before = usersSnapshot();
        postAs(null, "/api/auth/register", Map.of("name", "A", "email", "x@example.com", "password", "Password-123"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        postAs(null, "/api/auth/register", Map.of("name", "Abc", "email", "x@example.com", "password", "1234567"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        assertThat(usersSnapshot()).isEqualTo(before);
    }
}
