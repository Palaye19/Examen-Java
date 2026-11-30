# Compte rendu – TP API REST sécurisée avec Spring Boot

**Étudiant** : <Prénom Nom> — **Formation** : <classe> — **Date de remise** : 03/12/2026
**Dépôt GitHub** : <url_du_depot> (accès donné à ssidibe@ept.edu.sn)

> Toutes les captures ont les tokens et mots de passe **masqués**. Aucun export réseau brut n'est joint.

## 1. Objectif

Concevoir une API REST JSON de gestion des produits et des utilisateurs, avec Spring Boot et MySQL (le sujet prévoyait PostgreSQL), sécurisée par JWT (rôles USER et ADMIN), documentée et démontrée avec Swagger UI.

## 2. Environnement (étape I)

| Composant | Version |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.6 |
| Maven | 3.9.x |
| MySQL / MariaDB (serveur) | <version installée> |
| JJWT | 0.12.6 |
| Springdoc OpenAPI | 2.8.9 |

Vérification : `mvn -version` indique Java 21. Sans variables d'environnement, l'application refuse de démarrer et liste les variables manquantes.

*Capture 1 : `mvn -version`*
*Capture 2 : démarrage refusé sans variables*

## 3. Base de données MySQL (étape II)

- Compte `tp_api` : aucun privilège global (ni administrateur, ni création de bases ou de comptes) ; tous les droits uniquement sur `tp_rest` et `tp_rest_test`.
- Connexion de Spring Boot avec `tp_api` uniquement ; identifiants lus dans `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`.
- `ddl-auto=update` dans le profil `tp` seulement : les tables sont conservées entre deux démarrages (contrairement à `create` / `create-drop`). Les contraintes complémentaires sont appliquées par `sql/02-complements-schema.sql`.
- Vérification II.5 : une entité de test a créé sa table, constatée avec `SHOW TABLES`, puis l'entité et la table ont été supprimées.

*Capture 3 : `SHOW GRANTS FOR 'tp_api'@'localhost'` (droits limités aux deux bases)*
*Capture 4 : `SHOW TABLES` après démarrage*
*Capture 5 : contraintes de la table users (`SHOW CREATE TABLE users`)*

## 4. Architecture (étape III)

Packages : `entity`, `dto`, `repository`, `service`, `controller`, `security`, `exception`, `validation`, `config`, `bootstrap`. Les contrôleurs appellent les services ; les règles métier sont dans les services ; les entités JPA ne sont jamais exposées (DTO en entrée et en sortie).

| Méthode | URI | Accès |
|---|---|---|
| POST | /api/auth/register | Public |
| POST | /api/auth/login | Public |
| GET | /api/products, /api/products/{id} | USER, ADMIN |
| POST, PUT, DELETE | /api/products[/{id}] | ADMIN |
| GET, POST, PUT, DELETE | /api/users[/{id}] | ADMIN |

## 5. Validation (étape IV)

Normalisation avant validation (noms : espaces retirés ; emails : espaces retirés et minuscules `Locale.ROOT`). Mot de passe jamais modifié, 8 à 72 caractères. Prix `BigDecimal` strictement positif, 2 décimales au plus sans arrondi (`1.230` refusé). Unicité de l'email contrôlée dans le service (message lisible) et par la contrainte `uk_users_email` (écritures concurrentes).

*Capture 6 : refus de `"price": 1.230` (400)*

## 6. Utilisateurs et premier ADMIN (étape V)

Inscription publique → USER. CRUD réservé à ADMIN. BCrypt à chaque création ou changement de mot de passe ; `password` omis en PUT → hachage conservé. Premier ADMIN créé par le profil `bootstrap` (variables temporaires), puis profil retiré.

*Capture 7 : journal « premier ADMIN créé »*
*Capture 8 : relance de bootstrap avec un ADMIN existant → aucun compte modifié*
*Capture 9 : `sql/03-verifier-donnees.sql` (préfixe $2a$, longueur 60, sans hachage affiché)*

## 7. JWT et rôles (étape VI)

JWT HS256, `sub` = id utilisateur, `iat`, `exp` (900 s). Clé de 32 octets aléatoires en Base64. Vérification de la signature, de l'algorithme et de l'expiration. Sécurité stateless, sans formulaire ni HTTP Basic ; CSRF désactivé (token uniquement dans l'en-tête). Rôle relu en base à chaque requête : compte supprimé → 401, compte rétrogradé → perte immédiate des droits ADMIN.

Limite retenue : pas de révocation des tokens après changement de mot de passe ; un token reste valide au plus 15 minutes si le compte existe, avec ses droits actuels.

## 8. CRUD produits (étape VII)

*Captures 10 à 13 : création (201 + Location), consultation, modification, suppression (204), puis 404*
*Capture 14 : USER → 403 sur POST, PUT, DELETE*

## 9. Erreurs (étape VIII)

Format commun `{status, message, errors, timestamp, path}` pour les erreurs métier et celles de Spring Security.

*Capture 15 : exemples 400, 401, 403, 404, 409*

## 10. Swagger (étape IX)

URL : http://localhost:8080/swagger-ui/index.html. Schéma `bearerAuth` (HTTP, bearer, JWT) sur les opérations protégées ; inscription et connexion publiques.

*Captures 16 à 21 : les 6 étapes du parcours de démonstration*
*Capture 22 : commande curl générée avec un seul en-tête `Authorization: Bearer ***`*

## 11. Tests (étape X)

| Suite | Résultat |
|---|---|
| Tests unitaires (InputRulesTest, JwtServiceTest) | <n> réussis |
| Tests d'intégration (base MySQL tp_rest_test) | <n> réussis |

*Capture 23 : résultat de `mvn test` (BUILD SUCCESS)*

## 12. Difficultés et solutions

- Distinguer « password absent » de « password: null » en PUT : DTO avec setter qui mémorise la présence du champ.
- Refuser `role` à l'inscription : refus des champs inconnus par Jackson (`fail-on-unknown-properties`).
- Refuser `1.230` sans arrondi : contrôle de l'échelle (`scale()`) du `BigDecimal` reçu.
- <autres difficultés rencontrées>

## 13. Conclusion

<Bilan personnel : ce qui fonctionne, ce qui pourrait être amélioré (migrations Flyway, refresh token, pagination).>
