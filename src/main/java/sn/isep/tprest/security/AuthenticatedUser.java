package sn.isep.tprest.security;

import sn.isep.tprest.entity.Role;

/** Principal placé dans le contexte de sécurité pour la durée d'une requête (sans mot de passe). */
public record AuthenticatedUser(Long id, String email, Role role) {
}
