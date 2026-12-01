# TP REST – API sécurisée avec Spring Boot

API REST JSON de gestion des **produits** et des **utilisateurs**, persistée dans **PostgreSQL**,
sécurisée par **Spring Security**, **JWT HS256** (validité 900 s) et **BCrypt**, documentée avec **Swagger UI**.

- `USER` : consulte les produits.
- `ADMIN` : gère les produits et les comptes utilisateurs.

---

## 1. Versions utilisées

| Composant | Version |
|---|---|
| Java (JDK) | 21 |
| Spring Boot | 4.2.0 |
| Maven | 3.9.11 (fourni par le wrapper `./mvnw`) |
| Spring Web (Spring MVC) | 7.1.0 |
| Sécurité : Spring Security | 7.2.0 |
| JPA : Spring Data JPA / Hibernate ORM | Hibernate 7.4.15.Final |
| Validation : Hibernate Validator | 9.1.6.Final |
| PostgreSQL (serveur testé / pilote JDBC) | 16 / 42.7.14 |
| JWT : JJWT (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`) | 0.13.0 |
| Documentation : springdoc-openapi (Swagger UI 5.35.1) | 3.2.1 |

Les versions de JJWT et springdoc sont déclarées dans `pom.xml` (`jjwt.version`, `springdoc.version`) ;
les autres sont gérées par le parent Spring Boot 4.2.0.

Vérifier que Maven utilise bien le JDK 21 :

```bash
./mvnw -v
```

---

## 2. Organisation du projet

```
src/main/java/sn/isep/tprest
├── controller/   AuthController, ProductController, UserController (HTTP uniquement)
├── service/      AuthService, ProductService, UserService (règles métier)
├── repository/   UserRepository, ProductRepository (accès aux données)
├── entity/       User, Product, Role (mapping JPA)
├── dto/          DTO de requête / réponse, ApiError (les entités ne sortent jamais des services)
├── validation/   normalisation (trim, email en minuscules) et contraintes personnalisées
├── security/     SecurityConfig, JwtService, JwtAuthenticationFilter, gestion JSON des 401/403
├── exception/    exceptions métier + GlobalExceptionHandler (format d'erreur commun)
└── config/       OpenAPI/Swagger, durcissement Jackson, création du premier ADMIN (profil bootstrap)
```

### Routes de l'API

| Méthode | Chemin | Fonction | Accès | Succès |
|---|---|---|---|---|
| POST | `/api/auth/register` | Inscrire un compte USER | Public | 201 |
| POST | `/api/auth/login` | Authentifier et émettre un JWT | Public | 200 |
| GET | `/api/products` | Lister les produits | USER ou ADMIN | 200 |
| GET | `/api/products/{id}` | Consulter un produit | USER ou ADMIN | 200 |
| POST | `/api/products` | Créer un produit | ADMIN | 201 |
| PUT | `/api/products/{id}` | Modifier un produit | ADMIN | 200 |
| DELETE | `/api/products/{id}` | Supprimer un produit | ADMIN | 204 |
| GET | `/api/users` | Lister les utilisateurs | ADMIN | 200 |
| GET | `/api/users/{id}` | Consulter un utilisateur | ADMIN | 200 |
| POST | `/api/users` | Créer un utilisateur et son rôle | ADMIN | 201 |
| PUT | `/api/users/{id}` | Modifier un utilisateur | ADMIN | 200 |
| DELETE | `/api/users/{id}` | Supprimer un utilisateur | ADMIN | 204 |

Les routes `/api/users/**` sont réservées à ADMIN, **y compris** lorsqu'un USER veut consulter son propre compte.
Les créations renvoient le DTO et un en-tête `Location` ; les suppressions renvoient 204 sans corps ;
un PUT ne crée jamais de ressource absente (404).

### Formats

- Réponse utilisateur : `{id, name, email, role}` — jamais de `password` ni de hachage.
- Réponse produit : `{id, name, description, price}`.
- Inscription : `{name, email, password}` (un champ `role` → 400, aucune création).
- Création par ADMIN : `{name, email, password, role}`.
- Modification utilisateur : `{name, email, role}` + `password` facultatif (omis → hachage conservé ; `null` ou invalide → 400).
- Connexion : `{email, password}` → `{accessToken, tokenType: "Bearer", expiresIn: 900}`.
- Erreur : `{"status":400,"message":"Données invalides","errors":{"price":"Le prix doit être strictement positif"},"path":"/api/products","timestamp":"..."}`.

### Règles de validation

| Champ | Règle |
|---|---|
| `name` (utilisateur, produit) | obligatoire, espaces aux extrémités supprimés **avant** le contrôle, 2 à 100 caractères, valeur nettoyée stockée |
| `email` | obligatoire, trim + minuscules (`Locale.ROOT`) avant validation, format valide, ≤ 254 caractères, unique |
| `password` | obligatoire à la création, 8 à 72 caractères Unicode, contenu conservé tel quel (espaces compris), haché BCrypt |
| `role` | `USER` ou `ADMIN`, stocké par son libellé (`EnumType.STRING`) ; un entier ou une valeur inconnue → 400 |
| `description` | facultative, ≤ 1000 caractères, jamais tronquée |
| `price` | obligatoire, `BigDecimal`, > 0, au plus 2 décimales **telles qu'écrites** (`1.230` est refusé, pas arrondi), stocké en `numeric(12,2)` |

> Remarque : BCrypt ne prend en compte que 72 **octets**. Un mot de passe de 72 caractères contenant des
> caractères accentués dépasserait cette limite ; il est donc aussi refusé au-delà de 72 octets UTF-8
> (message explicite) plutôt que d'être tronqué silencieusement.

---

## 3. Installation de PostgreSQL

Prérequis : JDK 21, PostgreSQL 14+ (testé en 16), Git. Maven n'a pas besoin d'être installé (`./mvnw`).

Avec un compte d'**administration** PostgreSQL (par ex. `postgres`), créez le rôle `tp_api` et les bases.
Le script est fourni dans [`scripts/init-db.sql`](scripts/init-db.sql) :

```bash
sudo -u postgres psql -v app_password="'<mot_de_passe_local_a_definir>'" -f scripts/init-db.sql
```

Il exécute :

```sql
-- Rôle de connexion : ni superutilisateur, ni création de bases, ni création de rôles
CREATE ROLE tp_api LOGIN PASSWORD '<mot_de_passe_local_a_definir>' NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT;

-- tp_api est propriétaire de la base de démonstration et de la base de tests (séparée)
CREATE DATABASE tp_rest OWNER tp_api;
CREATE DATABASE tp_rest_test OWNER tp_api;

-- Droits sur le schéma public (dans chaque base)
\connect tp_rest
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO tp_api;
\connect tp_rest_test
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO tp_api;
```

Spring Boot se connecte **uniquement** avec `tp_api`, jamais avec le compte d'administration.

### Pourquoi `ddl-auto=update` (profil `tp` uniquement)

- `create` / `create-drop` suppriment et recréent les tables à chaque démarrage (ou à l'arrêt) : les données seraient perdues.
- `update` crée les tables manquantes et ajoute les colonnes manquantes **sans rien supprimer** : les données sont conservées entre deux démarrages.
- Limites : `update` ne remplace pas des migrations (Flyway/Liquibase). Il ne supprime pas les colonnes obsolètes et ne corrige pas nécessairement une contrainte déjà présente (longueur, nullabilité, unicité modifiée). Le schéma obtenu a été inspecté (`\d users`, `\d products`) : clé primaire `identity`, contrainte `uk_users_email` UNIQUE, `CHECK` sur le rôle, `price numeric(12,2)`. Aucun complément SQL n'a été nécessaire.
- Hors profil `tp`, `spring.jpa.hibernate.ddl-auto=none` : aucune mise à jour automatique. Les migrations de production ne sont pas demandées.

---

## 4. Variables d'environnement

Aucun secret n'est écrit dans le code ni dans les fichiers de configuration versionnés. Les propriétés
n'ont **pas de valeur par défaut** : si une variable indispensable manque, l'application **refuse de démarrer**.

| Variable | Exemple (fictif) | Usage |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/tp_rest` | URL JDBC (`spring.datasource.url`) |
| `DB_USERNAME` | `tp_api` | Identifiant PostgreSQL (`spring.datasource.username`) |
| `DB_PASSWORD` | `<mot_de_passe_local_a_definir>` | Secret PostgreSQL (`spring.datasource.password`) |
| `JWT_SECRET_BASE64` | `<cle_base64_generee_localement>` | Clé de signature HS256 (≥ 32 octets décodés) |
| `JWT_TTL_SECONDS` | `900` | Validité du token (15 minutes) |
| `SPRING_PROFILES_ACTIVE` | `tp` | Profil d'exécution du TP |
| `TEST_DB_URL` / `TEST_DB_USERNAME` / `TEST_DB_PASSWORD` | `jdbc:postgresql://localhost:5432/tp_rest_test` / `tp_api` / `<...>` | Base **séparée** des tests d'intégration |

### Générer la clé JWT

32 octets aléatoires encodés en Base64 (une phrase choisie à la main ne convient pas) :

```bash
openssl rand -base64 32
```

Vérifier sa taille après décodage (doit afficher 32 ou plus) :

```bash
echo -n '<cle_base64_generee_localement>' | base64 -d | wc -c
```

L'application vérifie aussi cette taille au démarrage et refuse une clé trop courte.

### Fichier `.env`

Un modèle sans secret est fourni : [`.env.example`](.env.example). Le fichier `.env` réel est exclu de Git (`.gitignore`).

```bash
cp .env.example .env
```

Remplacez les marqueurs dans `.env`. **Spring Boot ne lit pas `.env` automatiquement** : chargez-le dans le shell avant de lancer l'application :

```bash
set -a; source .env; set +a
```

(`set -a` exporte automatiquement chaque variable définie par `source`.)

---

## 5. Démarrage

```bash
./mvnw clean package -DskipTests
```

```bash
set -a; source .env; set +a
java -jar target/tp-rest-0.0.1-SNAPSHOT.jar
```

(ou `./mvnw spring-boot:run` après avoir chargé `.env`).

---

## 6. Créer le premier ADMIN (profil `bootstrap`)

Aucun endpoint public d'initialisation ni mot de passe par défaut n'existe. Le profil `bootstrap`,
désactivé par défaut, crée le premier ADMIN au démarrage à partir de trois variables **temporaires**.
Lancez cette opération avec **une seule instance** de l'application.

```bash
set -a; source .env; set +a
export SPRING_PROFILES_ACTIVE=tp,bootstrap
export BOOTSTRAP_ADMIN_NAME="Admin Principal"
export BOOTSTRAP_ADMIN_EMAIL="admin@example.com"
read -rs -p "Mot de passe ADMIN : " BOOTSTRAP_ADMIN_PASSWORD; export BOOTSTRAP_ADMIN_PASSWORD; echo
java -jar target/tp-rest-0.0.1-SNAPSHOT.jar
```

(`read -s` évite que le mot de passe apparaisse à l'écran et dans l'historique du shell.)

Comportement :
- les mêmes normalisations, validations et le même hachage BCrypt que les autres créations sont appliqués ;
- **aucun ADMIN n'existe** → le compte est créé (log : `Bootstrap : premier ADMIN cree ...`) ;
- **un ADMIN existe déjà** → aucun compte n'est modifié ;
- aucun ADMIN mais **email déjà pris** → arrêt explicite, sans promouvoir le compte existant ni changer son mot de passe ;
- variables invalides → arrêt avec la liste des règles non respectées (sans afficher le mot de passe).

Après réussite : **arrêtez l'application (Ctrl+C), retirez le profil et les variables**, puis redémarrez avec `tp` seul :

```bash
unset BOOTSTRAP_ADMIN_NAME BOOTSTRAP_ADMIN_EMAIL BOOTSTRAP_ADMIN_PASSWORD
export SPRING_PROFILES_ACTIVE=tp
java -jar target/tp-rest-0.0.1-SNAPSHOT.jar
```

### Créer un USER de test

Par l'inscription publique (Swagger ou curl) :

```bash
curl -i -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"name":"Awa Diop","email":"awa.diop@example.com","password":"<mot_de_passe_local_a_definir>"}'
```

Réponse `201` avec `"role":"USER"`. Les emails sont fictifs ; choisissez les mots de passe localement.

---

## 7. Utiliser Swagger UI

Adresse (à adapter au port et au contexte) : **http://localhost:8080/swagger-ui/index.html**
(`/swagger-ui.html` redirige vers cette page). Document OpenAPI : `/v3/api-docs` (et `/v3/api-docs.yaml`).

Swagger n'est activé qu'avec le profil `tp`. La documentation est accessible sans token ; les routes métier gardent leurs règles d'accès.

Parcours de démonstration :
1. Ouvrir Swagger sans token. `POST /api/auth/register` → le rôle retourné est `USER`.
2. `POST /api/auth/login` avec ce compte → copier la valeur `accessToken`.
3. Cliquer **Authorize**, coller le JWT **seul** (sans guillemets ni `Bearer` : Swagger ajoute le préfixe), valider, fermer.
4. `GET /api/products` → 200 ; `POST /api/products` → 403 ; `GET /api/users` → 403.
5. **Logout** dans Authorize, se connecter avec l'ADMIN, coller le nouveau token. Créer, consulter, modifier, supprimer un produit ; mêmes opérations sur un utilisateur.
6. Logout : `GET /api/products/{id}` → 401. Avec un compte autorisé : une erreur de validation (ex. `price: 0` → 400) et un conflit d'email (→ 409).

Dans les outils réseau du navigateur, une seule en-tête `Authorization: Bearer <token>` doit apparaître.
Masquez le token et les mots de passe sur les captures ; ne remettez pas d'export réseau brut.

---

## 8. Choix de sécurité

- **Sans état** : `SessionCreationPolicy.STATELESS`, pas de formulaire de connexion, pas de HTTP Basic, pas de logout serveur. Aucune session ni cookie n'est créé.
- **CSRF désactivé** : l'attaque CSRF exploite un cookie envoyé automatiquement par le navigateur. Ici le token passe **uniquement** par l'en-tête `Authorization`, qu'un site tiers ne peut pas ajouter ; aucun cookie d'authentification n'existe.
- **JWT HS256** : contient `sub` (identifiant stable de l'utilisateur), `iat`, `exp` ; ni mot de passe ni hachage ni rôle. À chaque requête, la signature, l'algorithme (HS256 uniquement) et l'expiration sont vérifiés ; les tokens non signés (`alg: none`), modifiés, signés avec une autre clé ou mal formés sont refusés (401 JSON).
- **Rôle relu en base à chaque requête** : un compte supprimé → 401 ; un compte rétrogradé perd ses droits ADMIN dès la requête suivante. Correspondance : `Role.USER` → autorité `ROLE_USER`, `Role.ADMIN` → `ROLE_ADMIN` ; `hasRole("ADMIN")` ajoute lui-même le préfixe `ROLE_`.
- **Connexion** : email normalisé, mot de passe comparé sans modification. Email inconnu et mauvais mot de passe donnent le **même** message 401 (un hachage factice égalise aussi le temps de réponse).
- **BCrypt** à chaque création ou changement de mot de passe ; une valeur déjà hachée n'est jamais re-hachée.
- **Limites de révocation retenues pour le TP** : pas de refresh token ni de liste de révocation. Un token déjà émis reste valide jusqu'à son expiration (15 min max) après un changement de mot de passe, mais les droits actuels et l'existence du compte sont contrôlés à chaque requête.
- **Journaux** : ni token ni mot de passe ni hachage ne sont journalisés ; les erreurs 500 ne renvoient aucun détail technique.

### Codes d'erreur

| Statut | Situation |
|---|---|
| 400 | Donnée invalide, rôle inconnu, champ non autorisé, identifiant mal formé, JSON illisible |
| 401 | Connexion incorrecte ; token absent, invalide ou expiré ; compte supprimé |
| 403 | Token valide mais rôle insuffisant |
| 404 | Produit ou utilisateur inexistant (pour un appelant autorisé) |
| 409 | Email normalisé déjà utilisé (inscription, création, modification) |

---

## 9. Tests

118 tests (JUnit 5, MockMvc, configuration de sécurité **réelle**) :

| Classe | Contenu |
|---|---|
| `unit/ValidatorsTest` | normalisation (indépendante de la langue du système), mot de passe Unicode, décimales du prix |
| `unit/JwtServiceTest` | expiration avec horloge contrôlée, mauvaise clé, contenu du token, clé trop courte |
| `integration/AuthIntegrationTest` | inscription USER, rôle refusé, 409, connexion, 401 identiques, JSON mal formé |
| `integration/SecurityIntegrationTest` | tokens absents/altérés/non signés/autre clé/autre algorithme/expirés, droits USER vs ADMIN, compte supprimé, changement de rôle, changement de mot de passe, doc publique, absence de session |
| `integration/ProductIntegrationTest` | CRUD, 403 USER sans modification de la base, 404, 400 id mal formé, PUT invalide, précision du prix |
| `integration/UserIntegrationTest` | CRUD, 409 après normalisation, conservation de son email, password omis/fourni/null, 404 |
| `integration/ValidationIntegrationTest` | tableau des cas valides/limites/invalides sur POST et PUT, avec vérification que la base n'a pas changé |
| `integration/PostgresPersistenceTest` | PostgreSQL : doublon d'email refusé en contournant le service, mapping, contraintes, précision |
| `integration/AdminBootstrapTest` | règles du premier ADMIN |

Les tests d'intégration utilisent la base **`tp_rest_test`** (jamais la base de démonstration), schéma recréé à chaque exécution ;
la clé JWT de test est générée aléatoirement à l'exécution.

```bash
set -a; source .env; set +a
./mvnw test
```

---

## 10. Vérification de la persistance

1. Démarrer avec `tp`, créer un produit (ADMIN).
2. Arrêter l'application (Ctrl+C) puis la relancer.
3. `GET /api/products` : le produit est toujours présent (`ddl-auto=update` ne supprime rien).
