# Démarrer Smart Campus en local

Ce guide lance toute l'application avec Docker Compose et PostgreSQL local. Aucun compte Neon
n'est nécessaire.

## Prérequis

- Docker Desktop installé et démarré
- PowerShell ouvert à la racine du dépôt (`smart-campus`)
- Ports `3000` (interface) et `8080` (API) disponibles

## 1. Préparer la configuration

Ne remplacez pas un fichier `.env` déjà configuré. Créez-le uniquement s'il n'existe pas :

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

Ouvrez `.env` dans VS Code et vérifiez les variables suivantes :

- `DATABASE_MODE=local`
- `DB_PASSWORD` : mot de passe local de PostgreSQL
- `CAMPUS_BOOTSTRAP_ADMIN_EMAIL`
- `CAMPUS_BOOTSTRAP_ADMIN_FULL_NAME`
- `CAMPUS_BOOTSTRAP_ADMIN_PASSWORD` : au moins 12 caractères avec majuscule, minuscule,
  chiffre et symbole
- `DEMO_SEED_PASSWORD` : mot de passe des trois comptes de démonstration, soumis à la même
  politique
- `DEMO_SEED_CONFIRM=SEED_DEMO_DATA`

Gardez `.env` sur votre ordinateur et ne publiez pas son contenu. Les réglages de ports par
défaut sont `GATEWAY_PORT=8080` et `FRONTEND_PORT=3000`.
Définissez `DEMO_SEED_PASSWORD` avant de créer les comptes : le changer ensuite ne modifie pas
les mots de passe déjà enregistrés.

## 2. Construire et lancer les services

À la racine du dépôt :

```powershell
docker compose up --build -d
docker compose ps
```

Le premier démarrage peut prendre quelques minutes : attendez que les services affichent l'état
`healthy`. PostgreSQL crée les bases locales et conserve les données dans un volume Docker.

- Interface : <http://localhost:3000/login>
- Santé de l'API : <http://localhost:8080/actuator/health>

## 3. Se connecter et tester les rôles

Connectez-vous avec **Se connecter**. Les trois comptes de démonstration utilisent la valeur
`DEMO_SEED_PASSWORD` de `.env` :

| Rôle | Adresse |
| --- | --- |
| Administrateur | `admin.ensas@uca.ac.ma` |
| Enseignant | `prof.aitlahcen@uca.ac.ma` |
| Étudiant | `aya.ennaji@uca.ac.ma` |

L'inscription publique crée uniquement un compte étudiant. Pour tester les espaces enseignant
et administrateur, utilisez les comptes ci-dessus. Déconnectez-vous avant de changer de rôle.

Un code `403 Forbidden` sur une fonctionnalité signifie généralement que le rôle connecté n'a
pas le droit d'effectuer cette action : par exemple, la gestion des comptes est réservée à
l'administrateur.

## 4. Données de démonstration

Le seed peut être relancé sans effacer les données existantes :

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\seed-demo.ps1
```

Le script utilise les paramètres du `.env`, vérifie `DEMO_SEED_CONFIRM` et exige un
`DEMO_SEED_PASSWORD` conforme à la politique. En mode `local`, les écritures vont dans
PostgreSQL du Compose courant.

## Commandes utiles

```powershell
# Voir l'état des conteneurs
docker compose ps

# Suivre les journaux d'un service
docker compose logs -f api-gateway

# Redémarrer toute la stack
docker compose restart

# Arrêter les services sans supprimer les données
docker compose down
```

**N'utilisez pas `docker compose down -v`** si vous souhaitez conserver les données : l'option
`-v` supprime aussi le volume PostgreSQL.

Si un port est déjà utilisé, arrêtez l'application qui l'occupe ou modifiez `FRONTEND_PORT` /
`GATEWAY_PORT` dans `.env`, puis recréez les services avec `docker compose up -d`.
