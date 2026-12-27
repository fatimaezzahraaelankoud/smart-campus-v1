# Smart Campus — Frontend

Application web Smart Campus : authentification étudiante, événements du campus et profil.

## Démarrer en local

```bash
npm install
npm run dev
```

L'interface est disponible à `http://localhost:3000`. La gateway doit être accessible sur
`http://localhost:8080`. Pour modifier cette adresse, copiez `.env.example` en `.env.local`
et changez `CAMPUS_API_URL`.

## Vérification

```bash
npm run build
npm run lint
```
