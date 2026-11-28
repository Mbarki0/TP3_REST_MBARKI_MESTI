# A3 — Erreurs HTTP du service hôtel

Les fichiers `.http` contiennent les réponses capturées avec `curl.exe -i` sur
le JAR hôtel, le 28 novembre 2026, sur l’interface locale. Le test utilise un
port libre choisi à l’exécution. Les commandes ci-dessous reprennent les mêmes
requêtes avec le port de démonstration 8101.

## Reproduire les échanges

Dans un terminal, depuis `source/hotel`, construire et lancer le service.

```powershell
mvn clean verify
java -jar target/hotel.jar --server.port=8101
```

Dans un autre terminal PowerShell :

```powershell
$api = 'http://localhost:8101/api/v1'
curl.exe -i -H 'Accept: application/json' "$api/offres?arrivee=demain"
curl.exe -i -H 'Accept: application/json' "$api/offres/999"
curl.exe -i -H 'Accept: image/jpeg' "$api/offres/999/photo"
curl.exe -i -H 'Accept: application/json' "$api/absente"
curl.exe -i -X POST -H 'Accept: application/json' "$api/offres"
curl.exe -i -H 'Accept: application/json' "$api/offres/7/photo"
curl.exe -i -H 'Accept: application/json' "$api/offres?arrivee=2026-12-01"
curl.exe -i -H 'Accept: application/json' "$api/offres?taille=0"
```

## Lecture des relevés

| Statut | Situation et raison | Relevé |
|---|---|---|
| `400` | Spring ne peut pas convertir `demain` en date ISO. Le détail identifie le paramètre. | [Paramètre illisible](400-parametre-illisible.http) |
| `404` | L’identifiant 999 désigne une offre absente. La tentative de lecture de sa photo produit le même type de problème, même si le client demande du JPEG. | [Offre](404-offre-inconnue.http), [photo](404-photo-inconnue.http) |
| `404` | L’URI `/api/v1/absente` est inconnue. Le type du problème distingue ce cas d’une offre introuvable. | [Route](404-route-inconnue.http) |
| `405` | `/offres` existe et accepte la lecture. Spring rejette `POST` et fournit `Allow: GET` dans ce relevé. Le gestionnaire central conserve cet en-tête. | [Méthode](405-methode-non-permise.http) |
| `406` | Le client demande du JSON dans `Accept`, alors que la photo est servie en JPEG. Le code signale un désaccord sur le format **de réponse**. | [Format de réponse](406-format-non-acceptable.http) |
| `422` | La date ISO et le nombre 0 sont lisibles. Les règles de la recherche exigent une paire de dates et une taille de page positive. | [Période](422-dates-incompletes.http), [pagination](422-pagination-invalide.http) |

Le type de média des réponses d’erreur est `application/problem+json`. Le corps
contient `type` pour identifier la catégorie, `title` pour la résumer, `status`
pour le statut, `detail` pour le diagnostic et `instance` pour le chemin.

## Relevés à compléter avec les réservations (A5)

- `400` avec un corps JSON réellement illisible et `422` avec un corps JSON
  lisible mais invalide. Les relevés ci-dessus établissent déjà cette
  distinction pour les paramètres de recherche.
- `409` après une tentative de réservation d’un créneau déjà occupé.
- `415` après l’envoi d’un corps dans un format non accepté par le point
  d’accès de création de réservation. Le serveur juge ici le format
  **de la requête**, indiqué par `Content-Type`.

Ces relevés doivent provenir du point d’accès A5 et seront ajoutés à ce dossier
avant de déclarer le point de contrôle A3 entièrement franchi.
