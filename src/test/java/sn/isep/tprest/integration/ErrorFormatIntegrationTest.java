package sn.isep.tprest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.support.IntegrationTestBase;

/** Un cas par statut du tableau VIII (400, 401, 403, 404, 409) : format commun et absence de secrets. */
class ErrorFormatIntegrationTest extends IntegrationTestBase {

    private void assertCommonFormat(MvcResult result, int expectedStatus) throws Exception {
        var body = json(result);
        assertThat(result.getResponse().getStatus()).isEqualTo(expectedStatus);
        assertThat(body.get("status").asInt()).isEqualTo(expectedStatus);
        assertThat(body.get("message").asText()).isNotBlank();
        assertThat(body.has("path")).isTrue();
        String raw = result.getResponse().getContentAsString();
        assertNoSecrets(raw, ADMIN_PASSWORD, USER_PASSWORD, "Secret-Envoye-1");
        assertThat(raw).doesNotContain(adminToken).doesNotContain(userToken)
                .doesNotContainIgnoringCase("exception").doesNotContainIgnoringCase("sql")
                .doesNotContain("at sn.isep");
    }

    @Test
    void status400WithFieldErrors() throws Exception {
        String before = productsSnapshot();
        MvcResult r = postAs(adminToken, "/api/products", "{\"name\":\"Clavier\",\"price\":-5}")
                .andExpect(jsonPath("$.errors.price").value("Le prix doit être strictement positif")).andReturn();
        assertCommonFormat(r, 400);
        assertThat(productsSnapshot()).isEqualTo(before);
    }

    @Test
    void status400ForMalformedJson() throws Exception {
        MvcResult r = mvc.perform(post("/api/products").header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{ceci n'est pas du JSON")).andReturn();
        assertCommonFormat(r, 400);
    }

    @Test
    void status400NeverEchoesSubmittedPassword() throws Exception {
        MvcResult r = postAs(adminToken, "/api/users", body("name", "A", "email", "bad",
                "password", "Secret-Envoye-1", "role", "USER")).andReturn();
        assertCommonFormat(r, 400);
    }

    @Test
    void status401() throws Exception {
        assertCommonFormat(getAs(null, "/api/products").andReturn(), 401);
        assertCommonFormat(getAs("token.invalide.xx", "/api/products").andReturn(), 401);
        assertCommonFormat(postAs(null, "/api/auth/login",
                body("email", USER_EMAIL, "password", "Secret-Envoye-1")).andReturn(), 401);
    }

    @Test
    void status403() throws Exception {
        assertCommonFormat(getAs(userToken, "/api/users").andReturn(), 403);
    }

    @Test
    void status404() throws Exception {
        assertCommonFormat(getAs(adminToken, "/api/users/987654").andReturn(), 404);
    }

    @Test
    void status409() throws Exception {
        String before = usersSnapshot();
        MvcResult r = postAs(null, "/api/auth/register",
                body("name", "Doublon", "email", ADMIN_EMAIL, "password", "Secret-Envoye-1")).andReturn();
        assertCommonFormat(r, 409);
        assertThat(usersSnapshot()).isEqualTo(before);
    }
}
