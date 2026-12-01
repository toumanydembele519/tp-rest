package sn.isep.tprest.config;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import sn.isep.tprest.dto.UserCreateRequest;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.service.UserService;

import java.util.Comparator;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Creation du premier ADMIN, uniquement avec le profil "bootstrap" (desactive par defaut).
 * Lit BOOTSTRAP_ADMIN_NAME / BOOTSTRAP_ADMIN_EMAIL / BOOTSTRAP_ADMIN_PASSWORD, applique les memes
 * normalisations, validations et le meme hachage BCrypt que les autres creations.
 * - Un ADMIN existe deja : aucun compte n'est modifie.
 * - Aucun ADMIN mais email deja pris : arret explicite, sans promouvoir le compte ni changer son mot de passe.
 * Le mot de passe n'est jamais journalise.
 */
@Component
@Profile("bootstrap")
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final UserService userService;
    private final Validator validator;
    private final String name;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository userRepository, UserService userService, Validator validator,
                          @Value("${app.bootstrap.admin.name}") String name,
                          @Value("${app.bootstrap.admin.email}") String email,
                          @Value("${app.bootstrap.admin.password}") String password) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.validator = validator;
        this.name = name;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            log.info("Bootstrap : un ADMIN existe deja, aucun compte n'a ete modifie.");
            return;
        }
        UserCreateRequest request = new UserCreateRequest(name, email, password, Role.ADMIN);
        Set<ConstraintViolation<UserCreateRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String details = violations.stream()
                    .sorted(Comparator.comparing(v -> v.getPropertyPath().toString()))
                    .map(v -> v.getPropertyPath() + " : " + v.getMessage())
                    .collect(Collectors.joining(" ; "));
            throw new IllegalStateException("Bootstrap ADMIN refuse, variables invalides -> " + details);
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new IllegalStateException("Bootstrap ADMIN arrete : l'email " + request.email()
                    + " est deja utilise par un compte existant. Ce compte n'a ete ni promu ni modifie. "
                    + "Choisissez un autre BOOTSTRAP_ADMIN_EMAIL.");
        }
        var admin = userService.create(request);
        log.info("Bootstrap : premier ADMIN cree (id={}, email={}). Arretez l'application, retirez le profil "
                + "bootstrap et ses variables, puis redemarrez avec le profil tp seul.", admin.id(), admin.email());
    }
}
