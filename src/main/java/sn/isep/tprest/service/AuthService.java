package sn.isep.tprest.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.isep.tprest.dto.LoginRequest;
import sn.isep.tprest.dto.LoginResponse;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.InvalidCredentialsException;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.security.JwtService;

import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    /** Hachage factice : un email inconnu coute le meme temps BCrypt qu'un mauvais mot de passe. */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        // L'email est deja normalise (trim + minuscules) ; le mot de passe est compare sans modification.
        Optional<User> user = userRepository.findByEmail(request.email());
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = safeMatches(request.password(), hash);
        if (user.isEmpty() || !matches) {
            throw new InvalidCredentialsException();
        }
        return LoginResponse.bearer(jwtService.generateToken(user.get()), jwtService.getTtlSeconds());
    }

    private boolean safeMatches(String raw, String hash) {
        try {
            return passwordEncoder.matches(raw, hash);
        } catch (IllegalArgumentException ex) {
            // ex. mot de passe de plus de 72 octets : simple echec d'authentification
            return false;
        }
    }
}
