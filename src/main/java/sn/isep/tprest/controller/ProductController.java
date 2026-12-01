package sn.isep.tprest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import sn.isep.tprest.config.ApiResponsesDoc;
import sn.isep.tprest.config.OpenApiConfig;
import sn.isep.tprest.dto.ApiError;
import sn.isep.tprest.dto.ProductRequest;
import sn.isep.tprest.dto.ProductResponse;
import sn.isep.tprest.service.ProductService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/products")
@Tag(name = "Produits", description = "Consultation : USER ou ADMIN. Création, modification, suppression : ADMIN")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@ApiResponse(responseCode = "401", description = ApiResponsesDoc.R401, content = @Content(schema = @Schema(implementation = ApiError.class)))
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "Lister les produits (USER ou ADMIN)", description = "Une liste vide renvoie 200 et [].")
    @ApiResponse(responseCode = "200", description = "Liste des produits")
    public List<ProductResponse> findAll() {
        return productService.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un produit (USER ou ADMIN)")
    @ApiResponse(responseCode = "200", description = "Produit trouvé")
    @ApiResponse(responseCode = "400", description = ApiResponsesDoc.R400, content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = ApiResponsesDoc.R404, content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ProductResponse findById(@Parameter(description = "Identifiant du produit", example = "1") @PathVariable Long id) {
        return productService.findById(id);
    }

    @PostMapping
    @Operation(summary = "Créer un produit (ADMIN)")
    @ApiResponse(responseCode = "201", description = "Produit créé (en-tête Location)")
    @ApiResponse(responseCode = "400", description = ApiResponsesDoc.R400, content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = ApiResponsesDoc.R403, content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un produit (ADMIN)",
            description = "name et price obligatoires ; description facultative (absente = null). Ne crée jamais de produit absent.")
    @ApiResponse(responseCode = "200", description = "Produit modifié")
    @ApiResponse(responseCode = "400", description = ApiResponsesDoc.R400, content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = ApiResponsesDoc.R403, content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = ApiResponsesDoc.R404, content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ProductResponse update(@Parameter(description = "Identifiant du produit", example = "1") @PathVariable Long id,
                                  @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un produit (ADMIN)")
    @ApiResponse(responseCode = "204", description = "Produit supprimé (sans corps)")
    @ApiResponse(responseCode = "400", description = ApiResponsesDoc.R400, content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = ApiResponsesDoc.R403, content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = ApiResponsesDoc.R404, content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<Void> delete(@Parameter(description = "Identifiant du produit", example = "1") @PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
