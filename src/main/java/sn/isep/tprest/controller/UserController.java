package sn.isep.tprest.controller;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import sn.isep.tprest.config.OpenApiConfig;
import sn.isep.tprest.dto.user.UserCreateRequest;
import sn.isep.tprest.dto.user.UserResponse;
import sn.isep.tprest.dto.user.UserUpdateRequest;
import sn.isep.tprest.exception.ApiError;
import sn.isep.tprest.service.UserService;

/** Gestion des comptes : réservée à ADMIN, y compris pour consulter son propre compte. */
@RestController
@RequestMapping("/api/users")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@Tag(name = "3. Utilisateurs", description = "Toutes les opérations sont réservées à ADMIN")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré",
                content = @Content(schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis",
                content = @Content(schema = @Schema(implementation = ApiError.class)))
})
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "Lister les utilisateurs (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Liste des utilisateurs")
    public ResponseEntity<List<UserResponse>> list() {
        return ResponseEntity.ok(userService.findAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un utilisateur (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Utilisateur trouvé"),
            @ApiResponse(responseCode = "400", description = "Identifiant mal formé",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Utilisateur inexistant",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<UserResponse> get(@Parameter(description = "Identifiant de l'utilisateur", example = "1")
                                            @PathVariable Long id) {
        return ResponseEntity.ok(userService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Créer un utilisateur et son rôle (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Utilisateur créé ; en-tête Location"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou rôle inconnu",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Email déjà utilisé",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<UserResponse> create(@RequestBody UserCreateRequest request) {
        UserResponse created = userService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un utilisateur (ADMIN)",
            description = "name, email et role obligatoires. password omis : mot de passe conservé ; "
                    + "password fourni : non null et valide. Ne crée pas de compte absent.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Utilisateur modifié"),
            @ApiResponse(responseCode = "400", description = "Données invalides, rôle inconnu ou password null",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Utilisateur inexistant",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Email déjà attribué à un autre compte",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<UserResponse> update(@Parameter(description = "Identifiant de l'utilisateur", example = "1")
                                               @PathVariable Long id,
                                               @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un utilisateur (ADMIN)",
            description = "Les tokens déjà émis pour ce compte sont refusés (401) dès la requête suivante.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Utilisateur supprimé, sans corps"),
            @ApiResponse(responseCode = "400", description = "Identifiant mal formé",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Utilisateur inexistant",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<Void> delete(@Parameter(description = "Identifiant de l'utilisateur", example = "1")
                                       @PathVariable Long id) {
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
