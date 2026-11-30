package sn.isep.tprest.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.isep.tprest.dto.auth.RegisterRequest;
import sn.isep.tprest.dto.user.UserCreateRequest;
import sn.isep.tprest.dto.user.UserResponse;
import sn.isep.tprest.dto.user.UserUpdateRequest;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.DatabaseErrors;
import sn.isep.tprest.exception.EmailAlreadyUsedException;
import sn.isep.tprest.exception.ResourceNotFoundException;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.validation.FieldErrors;
import sn.isep.tprest.validation.InputRules;

/**
 * Règles métier des comptes : normalisation, validation, unicité de l'email, hachage BCrypt.
 * Le mot de passe reçu est validé puis haché une seule fois ; il n'est jamais modifié ni journalisé.
 */
@Service
public class UserService {

    private static final String PASSWORD_REQUIRED = "Le mot de passe est obligatoire";
    private static final String PASSWORD_NOT_NULL =
            "Le mot de passe ne peut pas être null : omettez le champ pour conserver le mot de passe actuel";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /** Inscription publique : le serveur attribue toujours USER. */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        return UserResponse.from(createAccount(request.name(), request.email(), request.password(), Role.USER));
    }

    /** Création par ADMIN, avec le rôle choisi (USER ou ADMIN). */
    @Transactional
    public UserResponse create(UserCreateRequest request) {
        return UserResponse.from(createAccount(request.name(), request.email(), request.password(), request.role()));
    }

    /** Création du premier ADMIN (profil bootstrap) : mêmes validations et même hachage. */
    @Transactional
    public User createInitialAdmin(String name, String email, String password) {
        return createAccount(name, email, password, Role.ADMIN);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return users.findAll(Sort.by("id")).stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return UserResponse.from(load(id));
    }

    /**
     * Modification par ADMIN. name, email et role sont obligatoires.
     * password omis : hachage conservé ; fourni : non null et valide, puis haché.
     * En cas d'erreur, rien n'est modifié (validation complète avant toute écriture).
     */
    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request) {
        User user = load(id);

        String name = InputRules.normalizeName(request.getName());
        String email = InputRules.normalizeEmail(request.getEmail());
        FieldErrors errors = new FieldErrors();
        InputRules.checkName(errors, "name", name);
        InputRules.checkEmail(errors, email);
        InputRules.checkRole(errors, request.getRole());
        if (request.isPasswordProvided()) {
            InputRules.checkPassword(errors, request.getPassword(), PASSWORD_NOT_NULL);
        }
        errors.throwIfAny();

        // Le compte peut garder son propre email ; l'email d'un autre compte donne 409.
        if (users.existsByEmailAndIdNot(email, id)) {
            throw new EmailAlreadyUsedException();
        }

        user.setName(name);
        user.setEmail(email);
        user.setRole(request.getRole());
        if (request.isPasswordProvided()) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }
        return UserResponse.from(saveAndFlush(user));
    }

    @Transactional
    public void delete(Long id) {
        if (!users.existsById(id)) {
            throw ResourceNotFoundException.user(id);
        }
        users.deleteById(id);
    }

    // ------------------------------------------------------------------

    private User createAccount(String rawName, String rawEmail, String rawPassword, Role role) {
        String name = InputRules.normalizeName(rawName);
        String email = InputRules.normalizeEmail(rawEmail);
        FieldErrors errors = new FieldErrors();
        InputRules.checkName(errors, "name", name);
        InputRules.checkEmail(errors, email);
        InputRules.checkPassword(errors, rawPassword, PASSWORD_REQUIRED);
        InputRules.checkRole(errors, role);
        errors.throwIfAny();

        // Contrôle lisible côté service ; la contrainte uk_users_email couvre les écritures concurrentes.
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyUsedException();
        }
        User user = new User(name, email, passwordEncoder.encode(rawPassword), role);
        return saveAndFlush(user);
    }

    private User load(Long id) {
        return users.findById(id).orElseThrow(() -> ResourceNotFoundException.user(id));
    }

    private User saveAndFlush(User user) {
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (DatabaseErrors.isUniqueViolation(ex, User.EMAIL_UNIQUE_CONSTRAINT)) {
                throw new EmailAlreadyUsedException();
            }
            throw ex;
        }
    }
}
