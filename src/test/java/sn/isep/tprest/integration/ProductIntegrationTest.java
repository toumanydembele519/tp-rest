package sn.isep.tprest.integration;

import org.junit.jupiter.api.Test;
import sn.isep.tprest.entity.Product;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductIntegrationTest extends IntegrationTestBase {

    @Test
    void listeVideRenvoie200EtTableauVide() throws Exception {
        perform(get("/api/products"), userToken(), null)
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void crudCompletAvecAdmin() throws Exception {
        String token = adminToken();
        var created = perform(post("/api/products"), token,
                "{\"name\":\"  Clavier  \",\"description\":\"Clavier mécanique\",\"price\":12.34}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Clavier"))
                .andExpect(jsonPath("$.price").value(12.34));
        long id = readJson(created).get("id").asLong();
        created.andExpect(header().string("Location", endsWith("/api/products/" + id)));

        perform(get("/api/products"), token, null).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
        perform(get("/api/products/" + id), token, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Clavier mécanique"));

        perform(put("/api/products/" + id), token, "{\"name\":\"Souris\",\"price\":0.01}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Souris"))
                .andExpect(jsonPath("$.description").doesNotExist());
        Product updated = productRepository.findById(id).orElseThrow();
        assertThat(updated.getDescription()).isNull();
        assertThat(updated.getPrice()).isEqualByComparingTo("0.01");

        perform(delete("/api/products/" + id), token, null)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        perform(get("/api/products/" + id), token, null).andExpect(status().isNotFound());
        perform(delete("/api/products/" + id), token, null).andExpect(status().isNotFound());
    }

    @Test
    void userPeutLireMaisPasEcrire() throws Exception {
        Product p = productRepository.save(new Product("Écran", "27 pouces", new BigDecimal("199.99")));
        String token = userToken();
        perform(get("/api/products"), token, null).andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Écran"));
        perform(get("/api/products/" + p.getId()), token, null).andExpect(status().isOk());

        perform(post("/api/products"), token, json("name", "Pirate", "price", "1")).andExpect(status().isForbidden());
        perform(put("/api/products/" + p.getId()), token, json("name", "Pirate", "price", "1")).andExpect(status().isForbidden());
        perform(delete("/api/products/" + p.getId()), token, null).andExpect(status().isForbidden());

        assertThat(productRepository.count()).isEqualTo(1);
        Product unchanged = productRepository.findById(p.getId()).orElseThrow();
        assertThat(unchanged.getName()).isEqualTo("Écran");
        assertThat(unchanged.getPrice()).isEqualByComparingTo("199.99");
    }

    @Test
    void identifiantAbsentRenvoie404EtPutNeCreeRien() throws Exception {
        String token = adminToken();
        perform(get("/api/products/999999"), token, null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        perform(put("/api/products/999999"), token, json("name", "Fantôme", "price", "5")).andExpect(status().isNotFound());
        perform(delete("/api/products/999999"), token, null).andExpect(status().isNotFound());
        assertThat(productRepository.count()).isZero();
    }

    @Test
    void identifiantMalFormeRenvoie400() throws Exception {
        String token = adminToken();
        perform(get("/api/products/abc"), token, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").exists());
        perform(put("/api/products/1.5"), token, json("name", "Test", "price", "5")).andExpect(status().isBadRequest());
        perform(delete("/api/products/x"), token, null).andExpect(status().isBadRequest());
    }

    @Test
    void putInvalideLaisseLeProduitInchange() throws Exception {
        Product p = productRepository.save(new Product("Clavier", "desc", new BigDecimal("12.34")));
        perform(put("/api/products/" + p.getId()), adminToken(), "{\"name\":\"Nouveau\",\"price\":-1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").value("Le prix doit être strictement positif"));
        Product unchanged = productRepository.findById(p.getId()).orElseThrow();
        assertThat(unchanged.getName()).isEqualTo("Clavier");
        assertThat(unchanged.getPrice()).isEqualByComparingTo("12.34");
    }

    @Test
    void leClientNePeutPasImposerLIdentifiant() throws Exception {
        perform(post("/api/products"), adminToken(), "{\"id\":42,\"name\":\"Clavier\",\"price\":1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").exists());
        assertThat(productRepository.count()).isZero();
    }

    @Test
    void prixEnregistreSansPerteDePrecision() throws Exception {
        long id = readJson(perform(post("/api/products"), adminToken(), "{\"name\":\"Cher\",\"price\":9999999999.99}")
                .andExpect(status().isCreated())).get("id").asLong();
        assertThat(productRepository.findById(id).orElseThrow().getPrice()).isEqualTo(new BigDecimal("9999999999.99"));
    }
}
