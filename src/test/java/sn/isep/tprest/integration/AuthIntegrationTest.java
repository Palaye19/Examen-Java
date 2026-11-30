package sn.isep.tprest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.support.IntegrationTestBase;

/** Inscription publique et connexion. */
class AuthIntegrationTest extends IntegrationTestBase {

    @Test
    void registerCreatesUserWithRoleUserAndLocation() throws Exception {
        MvcResult result = postAs(null, "/api/auth/register",
                body("name", "  Awa Diop  ", "email", "  Awa.Diop@Example.COM ", "password", "Mot de passe 1"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/users/\\d+$")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Awa Diop"))
                .andExpect(jsonPath("$.email").value("awa.diop@example.com"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();
        assertNoSecrets(result.getResponse().getContentAsString(), "Mot de passe 1");

        User saved = userRepository.findByEmail("awa.diop@example.com").orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo("Mot de passe 1");
        assertThat(passwordEncoder.matches("Mot de passe 1", saved.getPasswordHash())).isTrue();
    }

    @Test
    void registerWithRoleIsRefusedWithoutCreation() throws Exception {
        String before = usersSnapshot();
        postAs(null, "/api/auth/register",
                body("name", "Pirate", "email", "pirate@example.com", "password", "Password-123", "role", "ADMIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.role").exists());
        // même un role USER explicite est refusé
        postAs(null, "/api/auth/register",
                body("name", "Pirate", "email", "pirate@example.com", "password", "Password-123", "role", "USER"))
                .andExpect(status().isBadRequest());
        assertThat(usersSnapshot()).isEqualTo(before);
    }

    @Test
    void registerWithExistingNormalizedEmailReturns409() throws Exception {
        String before = usersSnapshot();
        postAs(null, "/api/auth/register",
                body("name", "Doublon", "email", "  USER.TEST@example.com  ", "password", "Password-123"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errors.email").exists());
        assertThat(usersSnapshot()).isEqualTo(before);
    }

    @Test
    void loginReturnsBearerToken() throws Exception {
        postAs(null, "/api/auth/login", body("email", "  ADMIN.TEST@Example.com ", "password", ADMIN_PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900));
    }

    @Test
    void unknownEmailAndWrongPasswordGiveSameGeneric401() throws Exception {
        MvcResult unknown = postAs(null, "/api/auth/login", body("email", "inconnu@example.com", "password", "Password-123"))
                .andExpect(status().isUnauthorized()).andReturn();
        MvcResult wrong = postAs(null, "/api/auth/login", body("email", USER_EMAIL, "password", "Mauvais-pass-1"))
                .andExpect(status().isUnauthorized()).andReturn();

        assertThat(json(unknown).get("message").asText()).isEqualTo(json(wrong).get("message").asText());
        assertThat(json(unknown).get("status").asInt()).isEqualTo(401);
    }

    @Test
    void passwordIsComparedWithoutTrimming() throws Exception {
        postAs(adminToken, "/api/users", body("name", "Espaces", "email", "espaces@example.com",
                "password", "  avec espaces  ", "role", "USER")).andExpect(status().isCreated());

        postAs(null, "/api/auth/login", body("email", "espaces@example.com", "password", "  avec espaces  "))
                .andExpect(status().isOk());
        postAs(null, "/api/auth/login", body("email", "espaces@example.com", "password", "avec espaces"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void malformedLoginBodyReturns400() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        postAs(null, "/api/auth/login", body("email", USER_EMAIL))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void passwordChangeAllowsNewAndRefusesOld() throws Exception {
        putAs(adminToken, "/api/users/" + user.getId(), body("name", "User Test", "email", USER_EMAIL,
                "role", "USER", "password", "Nouveau-Pass-2"))
                .andExpect(status().isOk());

        postAs(null, "/api/auth/login", body("email", USER_EMAIL, "password", "Nouveau-Pass-2"))
                .andExpect(status().isOk());
        postAs(null, "/api/auth/login", body("email", USER_EMAIL, "password", USER_PASSWORD))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registeredUserCanLoginAndReadProducts() throws Exception {
        MvcResult created = postAs(null, "/api/auth/register",
                body("name", "Lamine", "email", "lamine@example.com", "password", "Password-123"))
                .andExpect(status().isCreated()).andReturn();
        Long id = userRepository.findByEmail("lamine@example.com").map(User::getId).orElseThrow();
        assertThat(created.getResponse().getHeader("Location")).endsWith("/api/users/" + id);
        String token = login("lamine@example.com", "Password-123");
        getAs(token, "/api/products").andExpect(status().isOk());
    }
}
