package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import sn.isep.tprest.validation.MaxScale;
import sn.isep.tprest.validation.Normalizer;

import java.math.BigDecimal;

/** Corps de creation (POST) et de modification (PUT) d'un produit. */
@Schema(description = "Données d'un produit (création ou modification)")
public record ProductRequest(
        @Schema(example = "Clavier", minLength = 2, maxLength = 100)
        @NotBlank(message = "Le nom est obligatoire")
        @Size(min = 2, max = 100, message = "Le nom doit contenir entre 2 et 100 caractères")
        String name,

        @Schema(description = "Facultative", example = "Clavier mécanique AZERTY", maxLength = 1000,
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true)
        @Size(max = 1000, message = "La description doit contenir au plus 1000 caractères")
        String description,

        @Schema(description = "Strictement positif, au plus deux décimales", example = "12.34", type = "number")
        @NotNull(message = "Le prix est obligatoire")
        @Positive(message = "Le prix doit être strictement positif")
        @MaxScale(value = 2, message = "Le prix doit avoir au plus deux chiffres après la virgule")
        @DecimalMax(value = "9999999999.99", message = "Le prix doit être inférieur ou égal à 9999999999.99")
        BigDecimal price) {

    public ProductRequest {
        name = Normalizer.trim(name);
    }
}
