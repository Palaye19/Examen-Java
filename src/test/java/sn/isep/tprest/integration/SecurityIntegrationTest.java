package sn.isep.tprest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.config.JwtProperties;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.security.JwtService;
import sn.isep.tprest.support.IntegrationTestBase;

/** Tokens absents / invalides / expirés, droits par rôle, absence de session, documentation publique. */
class SecurityIntegrationTest extends IntegrationTestBase {

    @Autowired
    private JwtProperties jwtProperties;

    @Test
    void missingTokenGives401Json() throws Exception {
        getAs(null, "/api/products")
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").isString());
    }

    @Test
    void tamperedTokenGives401() throws Exception {
        String[] parts = userToken.split("\\.");
        String forged = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"" + admin.getId() + "\",\"iat\":1,\"exp\":9999999999}").getBytes(StandardCharsets.UTF_8));
        getAs(parts[0] + "." + forged + "." + parts[2], "/api/users")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void unsignedTokenGives401() throws Exception {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"" + admin.getId() + "\",\"iat\":1,\"exp\":9999999999}").getBytes(StandardCharsets.UTF_8));
        getAs(header + "." + payload + ".", "/api/users").andExpect(status().isUnauthorized());
    }

    @Test
    void malformedTokenAndHeaderGive401NeverHtmlOr500() throws Exception {
        getAs("n'importe-quoi", "/api/products")
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
        mvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, "Basic YWJjOmRlZg=="))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, "Bearer Bearer " + userToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenGives401() throws Exception {
        Instant twoHoursAgo = Instant.now().minusSeconds(7200);
        JwtService pastIssuer = new JwtService(new JwtProperties(jwtProperties.secretBase64(), 60),
                Clock.fixed(twoHoursAgo, ZoneOffset.UTC));
        String expired = pastIssuer.generateToken(admin);
        getAs(expired, "/api/products")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Token invalide ou expiré"));
    }

    @Test
    void userAndAdminAccessOnSameRoutes() throws Exception {
        Product p = productRepository.save(new Product("Clavier", null, new java.math.BigDecimal("10.00")));
        String productUri = "/api/products/" + p.getId();
        String productBody = toJson(body("name", "Souris", "price", 5));

        // Lecture des produits : USER et ADMIN
        getAs(userToken, "/api/products").andExpect(status().isOk());
        getAs(adminToken, "/api/products").andExpect(status().isOk());
        getAs(userToken, productUri).andExpect(status().isOk());

        // Écriture des produits : ADMIN seulement
        postAs(userToken, "/api/products", productBody).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        postAs(adminToken, "/api/products", productBody).andExpect(status().isCreated());

        // Utilisateurs : ADMIN seulement, même pour consulter son propre compte
        getAs(userToken, "/api/users").andExpect(status().isForbidden());
        getAs(userToken, "/api/users/" + user.getId()).andExpect(status().isForbidden());
        getAs(adminToken, "/api/users").andExpect(status().isOk());
        getAs(adminToken, "/api/users/" + user.getId()).andExpect(status().isOk());
    }

    @Test
    void deletedAccountTokenGives401() throws Exception {
        String tokenOfDeleted = userToken;
        deleteAs(adminToken, "/api/users/" + user.getId()).andExpect(status().isNoContent());
        getAs(tokenOfDeleted, "/api/products")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void demotedAdminLosesRightsOnNextRequest() throws Exception {
        String secondAdminToken = jwtService.generateToken(userRepository.save(new sn.isep.tprest.entity.User(
                "Second Admin", "second.admin@example.com", passwordEncoder.encode("Second-Pass-1"), Role.ADMIN)));
        Long secondAdminId = userRepository.findByEmail("second.admin@example.com").orElseThrow().getId();

        getAs(secondAdminToken, "/api/users").andExpect(status().isOk());
        putAs(adminToken, "/api/users/" + secondAdminId,
                body("name", "Second Admin", "email", "second.admin@example.com", "role", "USER"))
                .andExpect(status().isOk());
        // Même token, rôle relu en base : plus de droits ADMIN
        getAs(secondAdminToken, "/api/users").andExpect(status().isForbidden());
        getAs(secondAdminToken, "/api/products").andExpect(status().isOk());

        // Promotion : effet immédiat également
        putAs(adminToken, "/api/users/" + user.getId(), body("name", "User Test", "email", USER_EMAIL, "role", "ADMIN"))
                .andExpect(status().isOk());
        getAs(userToken, "/api/users").andExpect(status().isOk());
    }

    @Test
    void noServerSessionIsCreated() throws Exception {
        MvcResult login = postAs(null, "/api/auth/login", body("email", USER_EMAIL, "password", USER_PASSWORD))
                .andExpect(status().isOk()).andReturn();
        assertThat(login.getRequest().getSession(false)).isNull();
        assertThat(login.getResponse().getCookies()).isEmpty();
        assertThat(login.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();

        MvcResult protectedCall = getAs(userToken, "/api/products").andExpect(status().isOk()).andReturn();
        assertThat(protectedCall.getRequest().getSession(false)).isNull();
        assertThat(protectedCall.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();

        // Sans token, la requête suivante n'est pas authentifiée : aucun état conservé côté serveur
        getAs(null, "/api/products").andExpect(status().isUnauthorized());
    }

    @Test
    void documentationIsPublicButBusinessRoutesStayProtected() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        getAs(null, "/api/users").andExpect(status().isUnauthorized());
    }

    @Test
    void openApiDeclaresBearerAuthAndPublicOperations() throws Exception {
        MvcResult docs = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
        var root = json(docs);
        var scheme = root.at("/components/securitySchemes/bearerAuth");
        assertThat(scheme.get("type").asText()).isEqualTo("http");
        assertThat(scheme.get("scheme").asText()).isEqualTo("bearer");
        assertThat(scheme.get("bearerFormat").asText()).isEqualTo("JWT");

        // Opérations protégées : exigence bearerAuth
        assertThat(root.at("/paths/~1api~1products/get/security/0/bearerAuth").isArray()).isTrue();
        assertThat(root.at("/paths/~1api~1users~1{id}/delete/security/0/bearerAuth").isArray()).isTrue();
        // Opérations publiques : security vide
        var registerSecurity = root.at("/paths/~1api~1auth~1register/post/security");
        assertThat(registerSecurity.isMissingNode() || registerSecurity.isEmpty()).isTrue();
        var loginSecurity = root.at("/paths/~1api~1auth~1login/post/security");
        assertThat(loginSecurity.isMissingNode() || loginSecurity.isEmpty()).isTrue();

        // Les mots de passe n'apparaissent que dans les modèles d'entrée
        assertThat(root.at("/components/schemas/UserResponse/properties/password").isMissingNode()).isTrue();
        assertThat(root.at("/components/schemas/RegisterRequest/properties/password").isMissingNode()).isFalse();
    }

    @Test
    void wwwAuthenticateHeaderOn401() throws Exception {
        getAs(null, "/api/products").andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
    }
}
