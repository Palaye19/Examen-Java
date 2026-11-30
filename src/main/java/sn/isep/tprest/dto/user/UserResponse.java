package sn.isep.tprest.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;

/** Réponse utilisateur : {id, name, email, role}. Jamais de mot de passe ni de hachage. */
@Schema(name = "UserResponse")
public record UserResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Awa Diop") String name,
        @Schema(example = "awa.diop@example.com") String email,
        @Schema(example = "USER") Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
