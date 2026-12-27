# Smart Campus

Plateforme de gestion intelligente d'un campus universitaire : profils et résultats des étudiants, emplois du temps,
réservation de salles, événements et notifications. Architecture microservices Spring Boot, exécutée localement avec Docker Compose.

Le cahier de développement complet (spécifications, API, sprints, tests) est la référence de l'équipe.

## Structure

```
smart-campus/
├── common/                 # bibliothèque partagée : ErrorResponse, JwtService, EventEnvelope, Topics
├── services/
│   ├── api-gateway/        # port 8080  (routage, validation JWT, CORS, santé)
│   ├── auth-service/       # port 8081  (comptes, JWT RS256, refresh, profil)
│   ├── student-service/    # port 8082  (profils étudiants, filières)
│   ├── teacher-service/    # port 8083  (profils enseignants, cours et emplois du temps)
│   ├── room-service/       # port 8084  (bâtiments, salles, réservations)
│   ├── event-service/      # port 8085  (événements, inscriptions, liste d'attente)
│   └── notification-service/ # port 8086 (notifications, compteur, SSE)
├── frontend/               # React 18, TypeScript, Router, Query, Tailwind
├── deploy/                 # configuration de déploiement
├── monitoring/             # Prometheus, Grafana
├── tests/                  # e2e, performance, contrats
└── docs/                   # ADR, journaux de bord, charte, backlog
```

## Prérequis

- Java 21, Maven 3.9+
- Docker Engine et Docker Compose v2
- Node.js LTS et npm (frontend)

## Démarrer avec PostgreSQL local et Docker

Compose démarre PostgreSQL, Kafka, les six services métier, la gateway et le frontend.
Au premier démarrage, PostgreSQL crée les bases séparées `auth_db`, `student_db`,
`teacher_db`, `room_db`, `event_db` et `notification_db`. Les données restent dans le volume
Docker `postgres_data` et ne sont pas envoyées à Neon.

Pour le guide pas à pas de configuration, connexion aux comptes de test et dépannage, voir
[docs/guide-demarrage.md](./docs/guide-demarrage.md).

```powershell
Copy-Item .env.example .env
# Remplacer DB_PASSWORD dans .env par un mot de passe local fort.
docker compose up --build -d
docker compose ps
```

Ouvrez `http://localhost:3000`. L'API est disponible sur `http://localhost:8080`.
Pour consulter les logs : `docker compose logs -f auth-service`.
Arrêter le stack sans effacer les données : `docker compose down`. Le volume PostgreSQL est
conservé. Neon reste utilisable en configurant `DATABASE_MODE=neon`, `DB_HOST`, `DB_USERNAME`,
`DB_PASSWORD` et `DB_SSLMODE=require` dans `.env` ; les six bases doivent alors exister et le
rôle doit pouvoir créer des tables.

Pour créer le premier administrateur, renseignez `CAMPUS_BOOTSTRAP_ADMIN_EMAIL`,
`CAMPUS_BOOTSTRAP_ADMIN_FULL_NAME` et `CAMPUS_BOOTSTRAP_ADMIN_PASSWORD` dans `.env` avant
le premier démarrage. Le mot de passe doit respecter la politique (12 caractères minimum,
majuscules/minuscules, chiffre et symbole). Le bootstrap crée le compte s'il n'existe pas,
ne rétrograde jamais un compte existant et échoue au démarrage si les paramètres sont partiels
ou si l'adresse existe avec un autre rôle. Conservez ces secrets hors de Git. Un administrateur
peut ensuite lister les comptes, créer des comptes avec un rôle et changer leur rôle via
`/api/v1/users/admin`. L'inscription publique crée toujours uniquement un compte étudiant.

Les images de production peuvent être tirées depuis GHCR en définissant
`IMAGE_REGISTRY=ghcr.io/<propriétaire>` et `IMAGE_TAG=<tag>` dans `.env`, puis en lançant
`docker compose pull` et `docker compose up -d --no-build`. Les mots de passe et variables
d'exploitation doivent être fournis par l'environnement de déploiement, jamais commités.

## Démarrer

```bash
# compiler et tester tout le monorepo
mvn -B verify

# compiler seulement un service et ses dépendances
mvn -B -pl services/api-gateway -am verify

# lancer auth-service en local (H2 en mémoire)
mvn -pl services/auth-service spring-boot:run

# dans un second terminal, lancer la gateway
mvn -pl services/api-gateway spring-boot:run

# ou lancer student-service pour tester son API directement
mvn -pl services/student-service spring-boot:run

# profils enseignants
mvn -pl services/teacher-service spring-boot:run

# bâtiments, salles et réservations
mvn -pl services/room-service spring-boot:run

# événements, inscriptions et liste d'attente
mvn -pl services/event-service spring-boot:run

# notifications (Kafka optionnel en développement)
mvn -pl services/notification-service spring-boot:run

# depuis un autre terminal, démarrer l'interface (http://127.0.0.1:3000)
cd frontend
npm install
# facultatif : cp .env.example .env.local puis modifier CAMPUS_API_URL
npm run dev
```

Le frontend utilise la gateway sur `http://localhost:8080` via le proxy Vite. Dans `frontend/`,
copiez `.env.example` vers `.env.local` et modifiez `CAMPUS_API_URL` si la gateway est démarrée ailleurs.
L'interface couvre l'inscription et la connexion, les tableaux de bord par rôle, la découverte/inscription
aux événements, le profil, les réservations, les notifications, le catalogue de cours et la création de
séances. L'espace ADMIN permet également de créer et consulter les comptes, filières, bâtiments et salles.

Prometheus est disponible sur `http://localhost:9090` et Grafana sur `http://localhost:3002`
lorsque `GRAFANA_ADMIN_PASSWORD` est renseigné dans `.env`. Les bases Kubernetes se trouvent dans
`deploy/kubernetes` et le chart Helm minimal dans `deploy/helm/smart-campus`.
Pour produire les ressources statiques : `npm run build`.

Variables d'environnement de la gateway (voir `.env.example`) :

| Variable | Défaut | Rôle |
| --- | --- | --- |
| `AUTH_SERVICE_URL` | `http://localhost:8081` | adresse d'auth-service |
| `JWK_SET_URI` | `http://localhost:8081/api/v1/auth/.well-known/jwks.json` | clés publiques pour valider les JWT |
| `JWT_ISSUER` | `smart-campus` | émetteur attendu (identique dans auth-service) |
| `FRONTEND_ORIGINS` | `http://localhost:3000,http://127.0.0.1:3000` | origines autorisées par CORS, séparées par des virgules |

## CI/CD

Le workflow GitHub Actions `CI` exécute `mvn -B verify`, vérifie build/lint/audit du frontend,
valide la configuration Compose et construit les images Docker sans se connecter à Neon.
Le workflow `Publish images` publie les huit images versionnées dans GitHub Container Registry
sur les pushes vers `main` et les tags `v*`. Le déploiement automatique sur un serveur ou un
cluster n'est pas activé : il faut d'abord choisir la cible et configurer ses secrets GitHub.

### Authentification (première version)

Le service auth démarre sur le port 8081.
La clé RS256 de développement est générée au démarrage et n'est donc pas persistante. En profil `prod`, configurez
`CAMPUS_AUTH_RSA_PRIVATE_JWK` avec une clé privée RSA au format JWK et la datasource via `DB_URL`, `DB_USERNAME`
et `DB_PASSWORD`. Ne réutilisez jamais la clé de développement en production. Compose utilise
les six bases PostgreSQL locales par défaut.

Endpoints disponibles : `POST /api/v1/auth/register`, `POST /api/v1/auth/login`,
`POST /api/v1/auth/refresh`, `POST /api/v1/auth/logout`,
`GET /api/v1/auth/.well-known/jwks.json`, `GET /api/v1/users/me` et
`POST /api/v1/auth/password/change`. Les comptes créés par inscription ont toujours le rôle `ETUDIANT`.

Le student-service démarre sur le port 8082 avec H2 local. Il expose les filières via
`/api/v1/departments`, le profil du compte via `GET /api/v1/students/me`, et les opérations
d'administration via `/api/v1/students`. Le consommateur Kafka de `campus.user.created` est
désactivé par défaut ; configurez `CAMPUS_KAFKA_ENABLED=true` et `KAFKA_BOOTSTRAP_SERVERS`
lorsque le broker est disponible.

Le teacher-service démarre sur le port 8083. Il consomme les créations d'utilisateurs de rôle
`ENSEIGNANT`, expose les profils via `/api/v1/teachers`, le catalogue de cours via
`/api/v1/courses`, les séances via `/api/v1/timetable`, les demandes d'inscription via
`/api/v1/enrollments` et les résultats via `/api/v1/grades`. Les étudiants demandent une
inscription, l'enseignant responsable ou l'administration la valide, puis l'enseignant peut
saisir une note sur 20. Les annonces de cours sont diffusées aux étudiants inscrits via Kafka.
L'administration peut attribuer un cours à un enseignant actif. Les conflits de créneau enseignant/salle
détectés par l'API sont refusés.

Le room-service démarre sur le port 8084. Les administrateurs gèrent bâtiments et salles, consultent
toutes les réservations et les approuvent ou rejettent ; étudiants et enseignants peuvent demander,
consulter et annuler leurs propres réservations. Les conflits d'horaires sont refusés même lors de
demandes simultanées pour une même salle.

Le event-service démarre sur le port 8085. Les enseignants créent des événements en brouillon,
les administrateurs les publient et les étudiants s'y inscrivent. La capacité est
respectée sous concurrence ; les inscriptions suivantes entrent en liste d'attente et sont promues
automatiquement lors d'une annulation.

Le notification-service démarre sur le port 8086. Il propose un flux de notifications par utilisateur,
un compteur de notifications non lues et une connexion SSE. Les annonces de cours sont adressées aux
étudiants inscrits au cours ; le consommateur Kafka doit être activé pour les recevoir.

Les groupes pédagogiques distincts des cohortes filière/année, les inscriptions annuelles et les
exports de résultats restent à développer.

## Données de démonstration

Le seed ci-dessous écrit dans les bases auxquelles Compose est connecté. Utilisez-le uniquement sur
un environnement de démonstration. Configurez le compte bootstrap ADMIN, un `DEMO_SEED_PASSWORD`
robuste et `DEMO_SEED_CONFIRM=SEED_DEMO_DATA` dans `.env`. En mode Neon, renouvelez le secret
Neon et définissez aussi `DATABASE_MODE=neon` et `NEON_CREDENTIAL_ROTATED=YES`. Démarrez les
services et attendez qu'ils soient sains avant :

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\seed-demo.ps1
```

Le script ajoute trois comptes de démonstration ENSA Safi (`admin.ensas@uca.ac.ma`,
`prof.aitlahcen@uca.ac.ma`, `aya.ennaji@uca.ac.ma`), une filière,
un bâtiment et une salle, un cours et une séance, une inscription validée, une note, une annonce,
un événement, une réservation et des notifications. Le mot de passe commun n'est jamais affiché :
il reste dans `.env` sous `DEMO_SEED_PASSWORD`. Le script n'efface aucune donnée et s'arrête si
les garde-fous de confirmation ne sont pas définis. Ne l'exécutez jamais sur une base de production.

## Utiliser `common` dans un nouveau service

1. Ajouter la dépendance `ma.smartcampus:common` dans le `pom.xml` du service.
2. Dans un service servlet, le filtre `X-Correlation-Id` et le gestionnaire d'erreurs sont activés
   automatiquement (auto-configuration). Lever `ApiException.conflict("CODE", "message")` pour produire une
   réponse au format commun.
3. Publier un événement Kafka avec `EventEnvelope.of(type, "mon-service", correlationId, payload)` et un nom de
   topic de `Topics`.
4. auth-service signe avec `JwtService.issue(...)` et publie `JwtService.publicJwks()` ; les autres services
   vérifient avec `JwtService.verify(...)` ou la configuration `resource-server` de Spring Security.

## Règles d'équipe

- Branches : `main` (protégée), `develop`, `feature/<service>-<ticket>`, `fix/...`.
- Commits conventionnels : `feat(room): add reservation conflict check`.
- Une PR par ticket, 1 relecture minimum (2 pour la sécurité et les contrats), CI verte, squash merge.
- Definition of Done : voir `.github/PULL_REQUEST_TEMPLATE.md`.
