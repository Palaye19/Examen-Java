package sn.isep.tprest.service;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.isep.tprest.dto.auth.LoginRequest;
import sn.isep.tprest.dto.auth.TokenResponse;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.InvalidCredentialsException;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.security.JwtService;
import sn.isep.tprest.validation.FieldErrors;
import sn.isep.tprest.validation.InputRules;

/**
 * Connexion : email normalisé, mot de passe comparé tel quel au hachage BCrypt.
 * Email inconnu et mauvais mot de passe produisent la même réponse 401.
 */
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    /** Hachage factice : le temps de réponse est comparable que l'email existe ou non. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        FieldErrors errors = new FieldErrors();
        if (request.email() == null || request.email().isBlank()) {
            errors.add("email", "L'email est obligatoire");
        }
        if (request.password() == null || request.password().isEmpty()) {
            errors.add("password", "Le mot de passe est obligatoire");
        }
        errors.throwIfAny();

        String email = InputRules.normalizeEmail(request.email());
        String rawPassword = request.password();
        Optional<User> user = users.findByEmail(email);

        boolean withinBcryptLimit =
                rawPassword.getBytes(StandardCharsets.UTF_8).length <= InputRules.BCRYPT_MAX_BYTES;
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = withinBcryptLimit && passwordEncoder.matches(rawPassword, hash);

        if (user.isEmpty() || !matches) {
            throw new InvalidCredentialsException();
        }
        return new TokenResponse(jwtService.generateToken(user.get()), "Bearer", jwtService.getTtlSeconds());
    }
}
