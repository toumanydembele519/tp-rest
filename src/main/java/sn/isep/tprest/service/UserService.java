package sn.isep.tprest.service;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.isep.tprest.dto.RegisterRequest;
import sn.isep.tprest.dto.UserCreateRequest;
import sn.isep.tprest.dto.UserResponse;
import sn.isep.tprest.dto.UserUpdateRequest;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.EmailAlreadyUsedException;
import sn.isep.tprest.exception.ResourceNotFoundException;
import sn.isep.tprest.repository.UserRepository;

import java.util.List;

/**
 * Regles metier des utilisateurs. Les valeurs recues sont deja normalisees (trim, email en minuscules)
 * et validees (Bean Validation) lorsqu'elles arrivent ici.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Inscription publique : le role est TOUJOURS USER, quel que soit le contenu de la requete. */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        return create(request.name(), request.email(), request.password(), Role.USER);
    }

    /** Creation par un ADMIN, qui choisit le role USER ou ADMIN. */
    @Transactional
    public UserResponse create(UserCreateRequest request) {
        return create(request.name(), request.email(), request.password(), request.role());
    }

    @Transactional
    public UserResponse create(String name, String email, String rawPassword, Role role) {
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyUsedException();
        }
        User user = new User(name, email, passwordEncoder.encode(rawPassword), role);
        return UserResponse.from(saveAndFlush(user));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAll(org.springframework.data.domain.Sort.by("id")).stream()
                .map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return UserResponse.from(getUser(id));
    }

    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request) {
        User user = getUser(id);
        // Un utilisateur peut conserver son propre email ; l'email d'un AUTRE compte entraine 409.
        if (userRepository.existsByEmailAndIdNot(request.email(), id)) {
            throw new EmailAlreadyUsedException();
        }
        user.setName(request.name());
        user.setEmail(request.email());
        user.setRole(request.role());
        if (request.password() != null) {
            // Nouveau mot de passe deja valide : on hache la valeur recue (jamais l'ancien hachage).
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        // password omis : le hachage existant est conserve tel quel.
        return UserResponse.from(saveAndFlush(user));
    }

    @Transactional
    public void delete(Long id) {
        User user = getUser(id);
        userRepository.delete(user);
    }

    private User getUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
    }

    /**
     * Le controle prealable (existsByEmail) donne un message lisible ; la contrainte unique de PostgreSQL
     * couvre les ecritures concurrentes. Seule la violation de uk_users_email devient un 409 :
     * les autres erreurs d'integrite sont propagees telles quelles.
     */
    private User saveAndFlush(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (isEmailConstraint(ex)) {
                throw new EmailAlreadyUsedException();
            }
            throw ex;
        }
    }

    static boolean isEmailConstraint(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && cve.getConstraintName() != null
                    && cve.getConstraintName().toLowerCase(java.util.Locale.ROOT).contains(User.EMAIL_UNIQUE_CONSTRAINT)) {
                return true;
            }
        }
        return false;
    }
}
