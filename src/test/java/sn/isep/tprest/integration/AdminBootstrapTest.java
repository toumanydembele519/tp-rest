package sn.isep.tprest.integration;

import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import sn.isep.tprest.config.AdminBootstrap;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.service.UserService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regles d'initialisation du premier ADMIN (profil bootstrap). */
class AdminBootstrapTest extends IntegrationTestBase {

    @Autowired
    private UserService userService;
    @Autowired
    private Validator validator;

    private AdminBootstrap bootstrap(String name, String email, String password) {
        return new AdminBootstrap(userRepository, userService, validator, name, email, password);
    }

    private List<String> snapshot() {
        return userRepository.findAll().stream()
                .map(u -> u.getId() + u.getName() + u.getEmail() + u.getRole() + u.getPasswordHash()).sorted().toList();
    }

    @Test
    void creeLePremierAdminSiAucunNExiste() {
        userRepository.delete(admin);
        bootstrap("  Premier Admin ", " Root@Example.COM ", "Admin-Fictif-2026").run(null);
        User created = userRepository.findByEmail("root@example.com").orElseThrow();
        assertThat(created.getRole()).isEqualTo(Role.ADMIN);
        assertThat(created.getName()).isEqualTo("Premier Admin");
        assertThat(passwordEncoder.matches("Admin-Fictif-2026", created.getPasswordHash())).isTrue();
    }

    @Test
    void neModifieRienSiUnAdminExisteDeja() {
        List<String> before = snapshot();
        bootstrap("Autre Admin", USER_EMAIL, "Autre-Pass-2026").run(null);
        bootstrap("Autre Admin", "nouveau@example.com", "Autre-Pass-2026").run(null);
        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void arretSiEmailDejaPrisParUnUserSansPromotionNiChangementDeMotDePasse() {
        userRepository.delete(admin);
        List<String> before = snapshot();
        assertThatThrownBy(() -> bootstrap("Admin", " USER@example.com", "Autre-Pass-2026").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("deja utilise")
                .hasMessageNotContaining("Autre-Pass-2026");
        assertThat(snapshot()).isEqualTo(before);
        assertThat(userRepository.existsByRole(Role.ADMIN)).isFalse();
    }

    @Test
    void variablesInvalidesRefuseesAvecLesMemesValidations() {
        userRepository.delete(admin);
        assertThatThrownBy(() -> bootstrap("A", "pas-un-email", "court").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("name").hasMessageContaining("email").hasMessageContaining("password")
                .hasMessageNotContaining("court\"");
        assertThat(userRepository.existsByRole(Role.ADMIN)).isFalse();
    }
}
