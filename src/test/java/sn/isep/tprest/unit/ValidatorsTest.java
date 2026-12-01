package sn.isep.tprest.unit;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import sn.isep.tprest.dto.ProductRequest;
import sn.isep.tprest.dto.RegisterRequest;
import sn.isep.tprest.validation.Normalizer;

import java.math.BigDecimal;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests unitaires cibles : normalisation et contraintes, sans Spring ni base. */
class ValidatorsTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private final Locale defaultLocale = Locale.getDefault();

    @AfterEach
    void restoreLocale() {
        Locale.setDefault(defaultLocale);
    }

    @Test
    void normalisationEmailIndependanteDeLaLangueDuSysteme() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR")); // en turc, "I".toLowerCase() donne un i sans point
        assertThat(Normalizer.email("  ILYAS@EXAMPLE.COM ")).isEqualTo("ilyas@example.com");
    }

    @Test
    void lesDtoNormalisentAvantValidation() {
        RegisterRequest r = new RegisterRequest("  Clavier  ", " A@B.COM ", " secret ");
        assertThat(r.name()).isEqualTo("Clavier");
        assertThat(r.email()).isEqualTo("a@b.com");
        assertThat(r.password()).isEqualTo(" secret ");
    }

    @Test
    void motDePasseCompteLesCaracteresUnicode() {
        // 8 emojis = 8 caracteres Unicode (16 unites UTF-16, 32 octets)
        assertThat(validator.validate(new RegisterRequest("Nom", "a@b.com", "🔐".repeat(8)))).isEmpty();
        assertThat(validator.validate(new RegisterRequest("Nom", "a@b.com", "🔐".repeat(7)))).hasSize(1);
        assertThat(validator.validate(new RegisterRequest("Nom", "a@b.com", "p".repeat(72)))).isEmpty();
        assertThat(validator.validate(new RegisterRequest("Nom", "a@b.com", "p".repeat(73)))).hasSize(1);
        // 72 caracteres mais 144 octets : refuse a cause de la limite BCrypt de 72 octets
        assertThat(validator.validate(new RegisterRequest("Nom", "a@b.com", "é".repeat(72)))).hasSize(1);
    }

    @Test
    void prixScaleSansArrondi() {
        assertThat(validator.validate(new ProductRequest("Clavier", null, new BigDecimal("1.23")))).isEmpty();
        assertThat(validator.validate(new ProductRequest("Clavier", null, new BigDecimal("1.230")))).hasSize(1);
        assertThat(validator.validate(new ProductRequest("Clavier", null, new BigDecimal("1.234")))).hasSize(1);
        assertThat(validator.validate(new ProductRequest("Clavier", null, new BigDecimal("0")))).hasSize(1);
    }
}
