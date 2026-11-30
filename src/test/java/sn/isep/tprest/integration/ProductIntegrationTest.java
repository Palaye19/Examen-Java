package sn.isep.tprest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.support.IntegrationTestBase;

/** CRUD des produits et droits associés. */
class ProductIntegrationTest extends IntegrationTestBase {

    @Test
    void emptyListReturns200AndEmptyArray() throws Exception {
        getAs(userToken, "/api/products").andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void adminFullCrud() throws Exception {
        MvcResult created = postAs(adminToken, "/api/products",
                "{\"name\":\"  Clavier  \",\"description\":\"AZERTY\",\"price\":12.34}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/products/\\d+$")))
                .andExpect(jsonPath("$.name").value("Clavier"))
                .andExpect(jsonPath("$.price").value(12.34))
                .andReturn();
        long id = json(created).get("id").asLong();
        String uri = "/api/products/" + id;

        getAs(adminToken, "/api/products").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        getAs(adminToken, uri).andExpect(status().isOk()).andExpect(jsonPath("$.description").value("AZERTY"));

        putAs(adminToken, uri, "{\"name\":\"Clavier pro\",\"price\":0.01}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Clavier pro"))
                .andExpect(jsonPath("$.description").value(nullValue()));
        assertThat(productRepository.findById(id).orElseThrow().getPrice()).isEqualByComparingTo("0.01");

        deleteAs(adminToken, uri).andExpect(status().isNoContent()).andExpect(content().string(""));
        getAs(adminToken, uri).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        deleteAs(adminToken, uri).andExpect(status().isNotFound());
    }

    @Test
    void priceIsStoredExactly() throws Exception {
        MvcResult created = postAs(adminToken, "/api/products", "{\"name\":\"Écran\",\"price\":199.99}")
                .andExpect(status().isCreated()).andReturn();
        long id = json(created).get("id").asLong();
        BigDecimal stored = jdbc.queryForObject("select price from products where id = ?", BigDecimal.class, id);
        assertThat(stored).isEqualByComparingTo("199.99");
        assertThat(stored.scale()).isEqualTo(2);
    }

    @Test
    void userCanReadButEveryWriteIs403WithoutChange() throws Exception {
        Product p = productRepository.save(new Product("Souris", "Sans fil", new BigDecimal("15.00")));
        String uri = "/api/products/" + p.getId();
        String before = productsSnapshot();

        getAs(userToken, "/api/products").andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Souris"));
        getAs(userToken, uri).andExpect(status().isOk());

        postAs(userToken, "/api/products", "{\"name\":\"Pirate\",\"price\":1}").andExpect(status().isForbidden());
        putAs(userToken, uri, "{\"name\":\"Pirate\",\"price\":1}").andExpect(status().isForbidden());
        deleteAs(userToken, uri).andExpect(status().isForbidden());

        assertThat(productsSnapshot()).isEqualTo(before);
    }

    @Test
    void absentIdGives404OnGetPutDelete() throws Exception {
        String before = productsSnapshot();
        getAs(adminToken, "/api/products/999999").andExpect(status().isNotFound());
        putAs(adminToken, "/api/products/999999", "{\"name\":\"Fantôme\",\"price\":1}").andExpect(status().isNotFound());
        deleteAs(adminToken, "/api/products/999999").andExpect(status().isNotFound());
        assertThat(productsSnapshot()).isEqualTo(before); // un PUT ne crée pas de ressource absente
    }

    @Test
    void nonConvertibleIdGives400() throws Exception {
        getAs(adminToken, "/api/products/abc").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.id").exists());
        putAs(adminToken, "/api/products/abc", "{\"name\":\"X Y\",\"price\":1}").andExpect(status().isBadRequest());
        deleteAs(adminToken, "/api/products/1.5").andExpect(status().isBadRequest());
    }

    @Test
    void invalidPutLeavesProductUnchanged() throws Exception {
        Product p = productRepository.save(new Product("Casque", "Audio", new BigDecimal("30.00")));
        String before = productsSnapshot();
        putAs(adminToken, "/api/products/" + p.getId(), "{\"name\":\"Casque\",\"price\":1.230}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").exists());
        putAs(adminToken, "/api/products/" + p.getId(), "{\"name\":\"C\",\"price\":10}")
                .andExpect(status().isBadRequest());
        assertThat(productsSnapshot()).isEqualTo(before);
    }

    @Test
    void clientCannotChooseId() throws Exception {
        postAs(adminToken, "/api/products", "{\"id\":5000,\"name\":\"Imposteur\",\"price\":1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").exists());
        assertThat(productRepository.count()).isZero();
    }
}
