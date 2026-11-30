package sn.isep.tprest.dto.product;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Product;

/** Réponse produit : {id, name, description, price}. */
@Schema(name = "ProductResponse")
public record ProductResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Clavier") String name,
        @Schema(example = "Clavier AZERTY rétroéclairé", nullable = true) String description,
        @Schema(example = "12.34", type = "number") BigDecimal price) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getDescription(), product.getPrice());
    }
}
