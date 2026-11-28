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

## Relevés de création obtenus avec A5

| Statut | Situation et raison | Relevé |
|---|---|---|
| `400` | La syntaxe du JSON est incomplète. Le serveur ne peut pas lire le corps. | [Corps illisible](400-corps-illisible.http) |
| `409` | Une demande distincte vise un créneau déjà occupé. Le conflit dépend de l'état actuel de l'hôtel. | [Chambre occupée](409-chambre-occupee.http) |
| `415` | Le corps est envoyé avec `Content-Type: text/plain` alors que le `POST` attend du JSON. Ce code concerne le format de la requête. | [Corps texte](415-corps-texte.http) |
| `422` | Le JSON est lisible. Il demande trois personnes pour une offre de capacité deux. | [Corps invalide](422-corps-invalide.http) |

Pour reproduire le `409`, suivre la création puis la demande distincte du
[parcours A5](../A5/README.md). Pour les trois autres cas, reprendre les variables
`$api`, `$atlas`, `$json` et `$demande` de ce parcours, avant la première création.

```powershell
curl.exe -i -H $atlas -H $json -H 'Idempotency-Key: syntaxe' --data-binary '{"offreId":' "$api/reservations"
curl.exe -i -H $atlas -H 'Content-Type: text/plain' -H 'Idempotency-Key: media' --data-binary $demande "$api/reservations"
curl.exe -i -H $atlas -H $json -H 'Idempotency-Key: validation' --data-binary ($demande.Replace('"personnes":2','"personnes":3')) "$api/reservations"
```

Les relevés couvrent maintenant les six statuts minimum d’A3 et l’en-tête
`Allow` du `405`.
