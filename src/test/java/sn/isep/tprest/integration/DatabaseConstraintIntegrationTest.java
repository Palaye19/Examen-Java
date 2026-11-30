package sn.isep.tprest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.DatabaseErrors;
import sn.isep.tprest.support.IntegrationTestBase;

/**
 * Suite MySQL distincte du contrôle de l'API : mapping, unicité et persistance.
 * Le contrôle préalable du service est volontairement contourné (repository / SQL direct).
 */
class DatabaseConstraintIntegrationTest extends IntegrationTestBase {

    private String column(String table, String column, String info) {
        return jdbc.queryForObject("select " + info + " as v from information_schema.columns "
                        + "where table_schema = database() and table_name = ? and column_name = ?",
                String.class, table, column);
    }

    @Test
    void databaseRefusesDuplicateNormalizedEmailEvenWithoutServiceCheck() {
        userRepository.saveAndFlush(new User("Premier", "doublon@example.com", "hash-1", Role.USER));

        assertThatThrownBy(() ->
                userRepository.saveAndFlush(new User("Second", "doublon@example.com", "hash-2", Role.USER)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(DatabaseErrors.isUniqueViolation(ex, User.EMAIL_UNIQUE_CONSTRAINT)).isTrue());
    }

    @Test
    void duplicateRefusedAlsoByDirectSql() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into users (name, email, password_hash, role) values ('X Y', ?, 'h', 'USER')", USER_EMAIL))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void otherIntegrityErrorsAreNotEmailConflicts() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into users (name, email, password_hash, role) values (null, 'z@example.com', 'h', 'USER')"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(DatabaseErrors.isUniqueViolation(ex, User.EMAIL_UNIQUE_CONSTRAINT)).isFalse());
    }

    @Test
    void mappingMatchesExpectedSchema() {
        assertThat(column("users", "email", "data_type")).isEqualToIgnoringCase("varchar");
        assertThat(column("users", "email", "character_maximum_length")).isEqualTo("254");
        assertThat(column("users", "name", "character_maximum_length")).isEqualTo("100");
        assertThat(column("products", "description", "character_maximum_length")).isEqualTo("1000");
        assertThat(column("products", "price", "data_type")).isEqualToIgnoringCase("decimal");
        assertThat(column("products", "price", "numeric_scale")).isEqualTo("2");
        // Rôle stocké par son libellé : enum('ADMIN','USER') ou varchar selon le dialecte, jamais un entier
        assertThat(column("users", "role", "data_type").toLowerCase()).isIn("enum", "varchar");

        Integer uniqueCount = jdbc.queryForObject("""
                select count(*) from information_schema.table_constraints
                where table_schema = database() and table_name = 'users'
                  and constraint_type = 'UNIQUE' and constraint_name = 'uk_users_email'""", Integer.class);
        assertThat(uniqueCount).isEqualTo(1);
    }

    @Test
    void valuesArePersistedExactly() {
        Product saved = productRepository.saveAndFlush(new Product("Écran", null, new BigDecimal("1234567890.12")));
        BigDecimal stored = jdbc.queryForObject("select price from products where id = ?", BigDecimal.class, saved.getId());
        assertThat(stored).isEqualByComparingTo("1234567890.12");
        assertThat(jdbc.queryForObject("select name from products where id = ?", String.class, saved.getId()))
                .isEqualTo("Écran");
        assertThat(jdbc.queryForObject("select role from users where id = ?", String.class, user.getId())).isEqualTo("USER");
    }
}
