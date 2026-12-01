package sn.isep.tprest.unit;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.security.JwtProperties;
import sn.isep.tprest.security.JwtService;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Horloge controlee pour tester l'expiration sans attendre 15 minutes. */
class JwtServiceTest {

    private static final String KEY = randomKey(32);
    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    private static String randomKey(int bytes) {
        byte[] b = new byte[bytes];
        new SecureRandom().nextBytes(b);
        return Base64.getEncoder().encodeToString(b);
    }

    private static JwtService service(String key, Instant now) {
        return new JwtService(new JwtProperties(key, 900), Clock.fixed(now, ZoneOffset.UTC));
    }

    private static User user() {
        User u = new User("Awa", "awa@example.com", "$2a$10$hash", Role.USER);
        u.setId(42L);
        return u;
    }

    @Test
    void tokenValideJusquA900Secondes() {
        String token = service(KEY, T0).generateToken(user());
        assertThat(service(KEY, T0.plusSeconds(899)).extractUserId(token)).isEqualTo(42L);
        assertThatThrownBy(() -> service(KEY, T0.plusSeconds(901)).extractUserId(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenSigneAvecUneAutreCleRefuse() {
        String token = service(randomKey(32), T0).generateToken(user());
        assertThatThrownBy(() -> service(KEY, T0).extractUserId(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void leTokenNeContientNiMotDePasseNiHachage() {
        String payload = new String(Base64.getUrlDecoder().decode(service(KEY, T0).generateToken(user()).split("\\.")[1]));
        assertThat(payload).contains("\"sub\":\"42\"").contains("iat").contains("exp")
                .doesNotContain("hash").doesNotContain("$2a$").doesNotContain("password");
    }

    @Test
    void cleTropCourteOuInvalideRefuseeAuDemarrage() {
        assertThatThrownBy(() -> service(randomKey(31), T0)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 octets");
        assertThatThrownBy(() -> service("pas du base64 !!!", T0)).isInstanceOf(IllegalStateException.class);
    }
}
