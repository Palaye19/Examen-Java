package sn.isep.tprest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.support.IntegrationTestBase;

/** CRUD des utilisateurs (ADMIN), mots de passe, rôles et conflits d'email. */
class UserIntegrationTest extends IntegrationTestBase {

    @Test
    void adminFullCrud() throws Exception {
        MvcResult created = postAs(adminToken, "/api/users", body("name", "Moussa Ndiaye",
                "email", "Moussa@Example.com", "password", "Password-123", "role", "ADMIN"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/users/\\d+$")))
                .andExpect(jsonPath("$.email").value("moussa@example.com"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();
        assertNoSecrets(created.getResponse().getContentAsString(), "Password-123");
        long id = json(created).get("id").asLong();
        String uri = "/api/users/" + id;

        MvcResult list = getAs(adminToken, "/api/users").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3)).andReturn();
        assertNoSecrets(list.getResponse().getContentAsString(), ADMIN_PASSWORD, USER_PASSWORD, "Password-123");
        getAs(adminToken, uri).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Moussa Ndiaye"));

        putAs(adminToken, uri, body("name", "Moussa N.", "email", "moussa@example.com", "role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Moussa N."))
                .andExpect(jsonPath("$.role").value("USER"));

        deleteAs(adminToken, uri).andExpect(status().isNoContent()).andExpect(content().string(""));
        getAs(adminToken, uri).andExpect(status().isNotFound());
        deleteAs(adminToken, uri).andExpect(status().isNotFound());
    }

    @Test
    void roleIsStoredAsLabel() throws Exception {
        String role = jdbc.queryForObject("select role from users where id = ?", String.class, admin.getId());
        assertThat(role).isEqualTo("ADMIN");
    }

    @Test
    void omittedPasswordKeepsExistingHash() throws Exception {
        String hashBefore = userRepository.findById(user.getId()).orElseThrow().getPasswordHash();
        putAs(adminToken, "/api/users/" + user.getId(), body("name", "User Renommé", "email", USER_EMAIL, "role", "USER"))
                .andExpect(status().isOk());
        assertThat(userRepository.findById(user.getId()).orElseThrow().getPasswordHash()).isEqualTo(hashBefore);
        login(USER_EMAIL, USER_PASSWORD);
    }

    @Test
    void providedPasswordIsRehashedOnce() throws Exception {
        String hashBefore = userRepository.findById(user.getId()).orElseThrow().getPasswordHash();
        putAs(adminToken, "/api/users/" + user.getId(),
                body("name", "User Test", "email", USER_EMAIL, "role", "USER", "password", "Autre-Pass-9"))
                .andExpect(status().isOk());
        String hashAfter = userRepository.findById(user.getId()).orElseThrow().getPasswordHash();
        assertThat(hashAfter).isNotEqualTo(hashBefore).startsWith("$2");
        assertThat(passwordEncoder.matches("Autre-Pass-9", hashAfter)).isTrue();
    }

    @Test
    void nullOrInvalidPasswordOnPutGives400WithoutChange() throws Exception {
        String before = usersSnapshot();
        String uri = "/api/users/" + user.getId();
        putAs(adminToken, uri, body("name", "Changé", "email", USER_EMAIL, "role", "USER", "password", null))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        putAs(adminToken, uri, body("name", "Changé", "email", USER_EMAIL, "role", "USER", "password", "court"))
                .andExpect(status().isBadRequest());
        putAs(adminToken, uri, body("name", "Changé", "email", USER_EMAIL, "role", "USER", "password", "x".repeat(73)))
                .andExpect(status().isBadRequest());
        assertThat(usersSnapshot()).isEqualTo(before);
    }

    @Test
    void unknownOrMissingRoleGives400WithoutChange() throws Exception {
        String before = usersSnapshot();
        putAs(adminToken, "/api/users/" + user.getId(), body("name", "User Test", "email", USER_EMAIL, "role", "SUPERADMIN"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.role").exists());
        putAs(adminToken, "/api/users/" + user.getId(), body("name", "User Test", "email", USER_EMAIL))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.role").exists());
        postAs(adminToken, "/api/users", body("name", "Sans Rôle", "email", "sans.role@example.com", "password", "Password-123"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.role").exists());
        postAs(adminToken, "/api/users", body("name", "Rôle Faux", "email", "faux@example.com",
                "password", "Password-123", "role", "user"))
                .andExpect(status().isBadRequest());
        assertThat(usersSnapshot()).isEqualTo(before);
    }

    @Test
    void emailConflictsOnCreateAndUpdateAfterNormalization() throws Exception {
        String before = usersSnapshot();
        postAs(adminToken, "/api/users", body("name", "Copie", "email", " ADMIN.Test@EXAMPLE.com ",
                "password", "Password-123", "role", "USER"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
        putAs(adminToken, "/api/users/" + user.getId(), body("name", "User Test", "email", "Admin.Test@example.com ",
                "role", "USER"))
                .andExpect(status().isConflict());
        assertThat(usersSnapshot()).isEqualTo(before);
    }

    @Test
    void userCanKeepOwnEmail() throws Exception {
        putAs(adminToken, "/api/users/" + user.getId(), body("name", "User Test", "email", "  USER.TEST@example.com",
                "role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(USER_EMAIL));
    }

    @Test
    void putDoesNotCreateAbsentUser() throws Exception {
        long count = userRepository.count();
        putAs(adminToken, "/api/users/999999", body("name", "Fantôme", "email", "fantome@example.com", "role", "USER"))
                .andExpect(status().isNotFound());
        getAs(adminToken, "/api/users/999999").andExpect(status().isNotFound());
        deleteAs(adminToken, "/api/users/999999").andExpect(status().isNotFound());
        getAs(adminToken, "/api/users/abc").andExpect(status().isBadRequest());
        assertThat(userRepository.count()).isEqualTo(count);
    }

    @Test
    void adminCanCreateBothRoles() throws Exception {
        postAs(adminToken, "/api/users", body("name", "Nouvel User", "email", "n.user@example.com",
                "password", "Password-123", "role", "USER")).andExpect(status().isCreated());
        postAs(adminToken, "/api/users", body("name", "Nouvel Admin", "email", "n.admin@example.com",
                "password", "Password-123", "role", "ADMIN")).andExpect(status().isCreated());
        assertThat(userRepository.findByEmail("n.user@example.com").map(User::getRole)).contains(Role.USER);
        assertThat(userRepository.findByEmail("n.admin@example.com").map(User::getRole)).contains(Role.ADMIN);
    }
}
