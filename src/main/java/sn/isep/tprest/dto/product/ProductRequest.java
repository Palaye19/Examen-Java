package sn.isep.tprest.dto.product;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/** Création et modification d'un produit : name et price obligatoires, description facultative. */
@Schema(name = "ProductRequest")
public record ProductRequest(
        @Schema(description = "2 à 100 caractères après suppression des espaces aux extrémités",
                example = "Clavier", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,

        @Schema(description = "Facultative, 1000 caractères au plus (jamais tronquée)",
                example = "Clavier AZERTY rétroéclairé", nullable = true,
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String description,

        @Schema(description = "Strictement positif, au plus deux décimales, point décimal (1.230 est refusé)",
                example = "12.34", type = "number", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal price) {
}
