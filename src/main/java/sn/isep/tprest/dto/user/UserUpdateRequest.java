package sn.isep.tprest.dto.user;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Role;

/**
 * Modification d'un utilisateur par ADMIN : name, email et role obligatoires ; password facultatif.
 * <p>
 * Un record ne permet pas de distinguer « password absent » de « password: null ».
 * Ici, Jackson n'appelle {@link #setPassword(String)} que si la clé est présente dans le JSON
 * (même avec la valeur null) : {@code passwordProvided} mémorise cette présence.
 * <ul>
 *   <li>absent : le hachage existant est conservé ;</li>
 *   <li>présent mais null ou invalide : 400, aucun changement.</li>
 * </ul>
 */
@Schema(name = "UserUpdateRequest",
        description = "Modification par ADMIN. Omettez password pour conserver le mot de passe actuel.")
public class UserUpdateRequest {

    @Schema(example = "Moussa Ndiaye", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(example = "moussa.ndiaye@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
    private String email;

    @Schema(description = "USER ou ADMIN", example = "ADMIN", requiredMode = Schema.RequiredMode.REQUIRED)
    private Role role;

    @Schema(description = "Facultatif. Si présent : non null, 8 à 72 caractères.",
            example = "NouveauMotDePasse-1", format = "password", minLength = 8, maxLength = 72,
            requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    @JsonIgnore
    private boolean passwordProvided;

    public UserUpdateRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
        this.passwordProvided = true;
    }

    @JsonIgnore
    public boolean isPasswordProvided() {
        return passwordProvided;
    }

    @Override
    public String toString() {
        return "UserUpdateRequest[name=" + name + ", email=" + email + ", role=" + role
                + ", password=" + (passwordProvided ? "***" : "(absent)") + "]";
    }
}
