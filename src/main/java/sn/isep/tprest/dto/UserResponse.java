package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;

/** Representation publique d'un utilisateur : ni mot de passe ni hachage. */
@Schema(description = "Utilisateur")
public record UserResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Awa Diop") String name,
        @Schema(example = "awa.diop@example.com") String email,
        @Schema(example = "USER") Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
