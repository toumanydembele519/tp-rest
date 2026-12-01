package sn.isep.tprest.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifie directement dans PostgreSQL (base tp_rest_test) le mapping, l'unicite et la persistance.
 */
class PostgresPersistenceTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void laBaseUtiliseeEstPostgresqlDeTest() {
        assertThat(jdbc.queryForObject("select version()", String.class)).startsWith("PostgreSQL");
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("tp_rest_test");
    }

    @Test
    void postgresqlRefuseUnDoublonDEmailEnContournantLeService() {
        // Appel direct du repository : le controle prealable du service est contourne
        assertThatThrownBy(() -> userRepository.saveAndFlush(
                new User("Doublon", USER_EMAIL, passwordEncoder.encode("MotDePasse-1"), Role.USER)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasStackTraceContaining(User.EMAIL_UNIQUE_CONSTRAINT);
        assertThat(jdbc.queryForObject("select count(*) from users where email = ?", Long.class, USER_EMAIL)).isEqualTo(1);
    }

    @Test
    void leRoleEstStockeParSonLibelleEtLeMotDePasseHache() {
        String role = jdbc.queryForObject("select role from users where id = ?", String.class, admin.getId());
        String hash = jdbc.queryForObject("select password_hash from users where id = ?", String.class, admin.getId());
        assertThat(role).isEqualTo("ADMIN");
        assertThat(hash).startsWith("$2").hasSize(60).doesNotContain(ADMIN_PASSWORD);
    }

    @Test
    void schemaEtContraintes() {
        assertThat(jdbc.queryForObject(
                "select count(*) from information_schema.table_constraints where table_name='users' and constraint_name=? and constraint_type='UNIQUE'",
                Long.class, User.EMAIL_UNIQUE_CONSTRAINT)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select numeric_precision || ',' || numeric_scale from information_schema.columns where table_name='products' and column_name='price'",
                String.class)).isEqualTo("12,2");
        assertThat(jdbc.queryForObject(
                "select is_nullable from information_schema.columns where table_name='products' and column_name='description'",
                String.class)).isEqualTo("YES");
    }

    @Test
    void prixPersisteExactement() {
        Product saved = productRepository.saveAndFlush(new Product("Précis", null, new BigDecimal("12.34")));
        BigDecimal raw = jdbc.queryForObject("select price from products where id = ?", BigDecimal.class, saved.getId());
        assertThat(raw).isEqualTo(new BigDecimal("12.34"));
    }
}
