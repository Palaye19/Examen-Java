package sn.isep.tprest.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Role;

/** Création d'un utilisateur par un ADMIN : {name, email, password, role}. */
@Schema(name = "UserCreateRequest", description = "Création d'un compte par ADMIN, avec son rôle")
public record UserCreateRequest(
        @Schema(example = "Moussa Ndiaye", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,

        @Schema(example = "moussa.ndiaye@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        String email,

        @Schema(example = "MotDePasse-Exemple-2", format = "password", minLength = 8, maxLength = 72,
                requiredMode = Schema.RequiredMode.REQUIRED)
        String password,

        @Schema(description = "USER ou ADMIN", example = "USER", requiredMode = Schema.RequiredMode.REQUIRED)
        Role role) {

    @Override
    public String toString() {
        return "UserCreateRequest[name=" + name + ", email=" + email + ", password=***, role=" + role + "]";
    }
}
