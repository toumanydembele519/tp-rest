package sn.isep.tprest.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.EnumFeature;

/**
 * Durcissement de la lecture JSON :
 * - un entier ne peut pas designer un role par son rang ("role": 1 deviendrait ADMIN sinon) ;
 * - un champ inconnu (ex. "role" a l'inscription, "id") est refuse ;
 * - les nombres decimaux sont lus en BigDecimal pour conserver exactement l'ecriture du prix.
 */
@Configuration
public class JacksonConfig {

    @Bean
    public JsonMapperBuilderCustomizer strictJsonCustomizer() {
        return builder -> builder
                .enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    }
}
