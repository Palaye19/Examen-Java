package sn.isep.tprest.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * Refuse le démarrage si un réglage indispensable n'est pas fourni.
 * <p>
 * Exécuté après le chargement des fichiers de configuration : chaque propriété
 * listée doit pouvoir être résolue (sinon la variable d'environnement correspondante
 * est absente). Aucune valeur n'est affichée, seulement le nom des variables manquantes.
 */
public class RequiredSettingsCheck implements EnvironmentPostProcessor, Ordered {

    private static final Map<String, String> REQUIRED = new LinkedHashMap<>();

    static {
        REQUIRED.put("spring.datasource.url", "DB_URL");
        REQUIRED.put("spring.datasource.username", "DB_USERNAME");
        REQUIRED.put("spring.datasource.password", "DB_PASSWORD");
        REQUIRED.put("app.jwt.secret-base64", "JWT_SECRET_BASE64");
        REQUIRED.put("app.jwt.ttl-seconds", "JWT_TTL_SECONDS");
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        List<String> missing = new ArrayList<>();
        REQUIRED.forEach((property, variable) -> {
            String value;
            try {
                value = environment.getProperty(property);
            } catch (IllegalArgumentException unresolvedPlaceholder) {
                value = null;
            }
            if (value == null || value.isBlank()) {
                missing.add(variable);
            }
        });
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "Démarrage refusé : variable(s) d'environnement manquante(s) : "
                            + String.join(", ", missing)
                            + ". Consultez le README (section « Variables d'environnement »).");
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
