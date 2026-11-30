package sn.isep.tprest.controller;

import java.net.URI;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import sn.isep.tprest.dto.auth.LoginRequest;
import sn.isep.tprest.dto.auth.RegisterRequest;
import sn.isep.tprest.dto.auth.TokenResponse;
import sn.isep.tprest.dto.user.UserResponse;
import sn.isep.tprest.exception.ApiError;
import sn.isep.tprest.service.AuthService;
import sn.isep.tprest.service.UserService;

/** Routes publiques : inscription et connexion. */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "1. Authentification", description = "Routes publiques : aucune autorisation requise")
public class AuthController {

    private final UserService userService;
    private final AuthService authService;

    public AuthController(UserService userService, AuthService authService) {
        this.userService = userService;
        this.authService = authService;
    }

    @PostMapping("/register")
    @SecurityRequirements // route explicitement publique
    @Operation(summary = "Inscrire un compte USER (public)",
            description = "Le serveur attribue le rôle USER. Envoyer un champ role entraîne 400 et aucune création.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Compte créé ; en-tête Location vers /api/users/{id}"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou champ role présent",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Email déjà utilisé",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<UserResponse> register(@RequestBody RegisterRequest request) {
        UserResponse created = userService.register(request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/users/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/login")
    @SecurityRequirements // route explicitement publique
    @Operation(summary = "Authentifier et émettre un JWT (public)",
            description = "Retourne accessToken, tokenType = Bearer et expiresIn (secondes).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Connexion réussie"),
            @ApiResponse(responseCode = "400", description = "Corps mal formé ou champ manquant",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Email ou mot de passe incorrect (message générique)",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<TokenResponse> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
