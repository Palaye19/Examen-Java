package sn.isep.tprest.bootstrap;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.EmailAlreadyUsedException;
import sn.isep.tprest.exception.ValidationException;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.service.UserService;

/**
 * Initialisation du premier ADMIN (profil bootstrap, à activer avec tp : SPRING_PROFILES_ACTIVE=tp,bootstrap).
 * <ul>
 *   <li>Un ADMIN existe déjà : aucun compte n'est créé ni modifié.</li>
 *   <li>Aucun ADMIN, email libre : création avec les mêmes validations et le même hachage BCrypt.</li>
 *   <li>Aucun ADMIN, email déjà pris : arrêt explicite, sans promotion ni changement de mot de passe.</li>
 * </ul>
 * Aucun endpoint d'initialisation et aucun mot de passe par défaut. À lancer avec une seule instance.
 */
@Component
@Profile("bootstrap")
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    static final String NAME_VAR = "BOOTSTRAP_ADMIN_NAME";
    static final String EMAIL_VAR = "BOOTSTRAP_ADMIN_EMAIL";
    static final String PASSWORD_VAR = "BOOTSTRAP_ADMIN_PASSWORD";

    private final UserRepository users;
    private final UserService userService;
    private final Environment environment;

    public AdminBootstrapRunner(UserRepository users, UserService userService, Environment environment) {
        this.users = users;
        this.userService = userService;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.ADMIN)) {
            log.info("Bootstrap : un compte ADMIN existe déjà. Aucun compte n'a été créé ni modifié. "
                    + "Retirez le profil bootstrap et les variables BOOTSTRAP_ADMIN_*.");
            return;
        }

        String name = environment.getProperty(NAME_VAR);
        String email = environment.getProperty(EMAIL_VAR);
        String password = environment.getProperty(PASSWORD_VAR);

        List<String> missing = new ArrayList<>();
        if (name == null || name.isBlank()) {
            missing.add(NAME_VAR);
        }
        if (email == null || email.isBlank()) {
            missing.add(EMAIL_VAR);
        }
        if (password == null || password.isEmpty()) {
            missing.add(PASSWORD_VAR);
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Bootstrap interrompu : variable(s) manquante(s) : " + String.join(", ", missing));
        }

        try {
            User admin = userService.createInitialAdmin(name, email, password);
            log.info("Bootstrap : premier ADMIN créé (id={}, email={}). Arrêtez maintenant l'application, "
                            + "retirez le profil bootstrap et les variables BOOTSTRAP_ADMIN_*, puis redémarrez avec tp seul.",
                    admin.getId(), admin.getEmail());
        } catch (EmailAlreadyUsedException e) {
            throw new IllegalStateException("Bootstrap interrompu : l'email fourni dans " + EMAIL_VAR
                    + " est déjà utilisé par un compte existant. Aucun compte n'a été promu ni modifié. "
                    + "Choisissez un autre email.");
        } catch (ValidationException e) {
            // Les messages décrivent les règles non respectées, jamais les valeurs (pas de mot de passe).
            throw new IllegalStateException("Bootstrap interrompu : valeurs invalides " + e.getErrors());
        }
    }
}
