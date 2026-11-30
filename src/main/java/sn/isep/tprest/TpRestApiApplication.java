package sn.isep.tprest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Point d'entrée de l'API.
 * <p>
 * UserDetailsServiceAutoConfiguration est exclue : l'authentification passe uniquement
 * par JWT, aucun utilisateur en mémoire ni mot de passe généré ne doit exister.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class TpRestApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TpRestApiApplication.class, args);
    }
}
