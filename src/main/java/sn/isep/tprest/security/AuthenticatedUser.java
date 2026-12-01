package sn.isep.tprest.security;

import sn.isep.tprest.entity.Role;

/** Principal place dans le SecurityContext : informations relues en base, sans secret. */
public record AuthenticatedUser(Long id, String email, Role role) {
}
