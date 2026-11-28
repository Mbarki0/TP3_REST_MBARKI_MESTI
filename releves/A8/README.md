# A8.1 — Persistance des réservations

Le dépôt `DepotReservationsJpa` réalise la même interface `DepotReservations` que le dépôt en mémoire. Le service métier, les contrôleurs et les représentations restent identiques. L’entité JPA convertit le modèle métier en données persistées et effectue la conversion inverse à la lecture.

Une même transaction enregistre la réservation et la demande initiale. Le couple `(agence, clé d’idempotence)` est unique en base. Les modifications portent sur l’état courant et sa version. La demande d’origine reste disponible pour reconnaître un rejeu, même après une modification.

## Reproduire la persistance

Depuis `source/hotel`, construire et lancer le service avec un identifiant dédié.

```powershell
mvn clean verify
java -jar target/hotel.jar --hotel.id=demo-persistance --server.port=8101
```

Dans un deuxième terminal PowerShell, créer puis modifier une réservation.

```powershell
$api = 'http://localhost:8101/api/v1'
$atlas = 'Authorization: Bearer demo-atlas'
$cle = 'Idempotency-Key: preuve-persistance'
$json = 'Content-Type: application/json'
$demande = '{"offreId":"7","arrivee":"2026-12-01","depart":"2026-12-03","personnes":2,"client":{"nom":"Lovelace","prenom":"Ada"}}'
$creation = curl.exe -si -H $atlas -H $cle -H $json --data-binary $demande "$api/reservations"
$creation
$uri = (($creation | Select-String '^Location:' | Select-Object -First 1).Line -split ': ', 2)[1].Trim()
$etag = (($creation | Select-String '^ETag:' | Select-Object -First 1).Line -split ': ', 2)[1].Trim()
curl.exe -i -X PATCH -H $atlas -H "If-Match: $etag" -H $json --data-binary '{"personnes":1,"client":{"nom":"Lovelace","prenom":"Augusta"}}' $uri
```

Arrêter l’hôtel avec `Ctrl+C`, puis relancer la même commande Java depuis le
même dossier avec le même identifiant. Dans le terminal des requêtes, relire la
réservation et rejouer la demande initiale.

```powershell
curl.exe -i -H $atlas $uri
curl.exe -i -H $atlas -H $cle -H $json --data-binary $demande "$api/reservations"
```

La lecture doit rendre la référence initiale, l’ETag `"2"` et l’état
modifié. Le `POST` doit rendre `200`, `Idempotent-Replay: true` et ce même
état courant. Le fichier est `donnees/demo-persistance.mv.db`.

Pour repartir d’une base neuve, arrêter l’hôtel et choisir un nouvel identifiant
`--hotel.id`. Ce choix crée un fichier distinct. Le README du service explique
également comment démarrer en mémoire.

## Vérifications

Les neuf échanges ci-dessous ont été obtenus avec `curl` le 28 novembre 2026.
L’essai utilise un répertoire temporaire dans `target/`, trois processus Java
successifs et des ports libres sur l’interface locale. Le premier arrêt du test
est forcé après confirmation du `PATCH`. La preuve porte sur la conservation
des écritures confirmées. Pour la vidéo, utiliser l’arrêt interactif avec
`Ctrl+C`.

| Échange | Résultat observé | Relevés |
|---|---|---|
| Création et modification avant arrêt | `201` avec ETag `"1"`, puis `200` avec ETag `"2"` | [Création](01-creation-avant-arret.http), [modification](02-modification-avant-arret.http) |
| Lecture après redémarrage | `200`, référence, prix et état modifié conservés | [Lecture](03-lecture-apres-redemarrage.http) |
| Rejeu de la demande initiale | `200`, même référence et ETag `"2"`, en-tête `Idempotent-Replay: true` | [Rejeu](04-rejeu-apres-redemarrage.http) |
| Nouvelle clé pour le créneau déjà occupé | `409` | [Conflit](05-conflit-apres-redemarrage.http) |
| Annulation et recherche suivante | `204`, puis offre disponible dans la liste | [Annulation](06-annulation-apres-redemarrage.http), [disponibilité](07-disponibilite-apres-annulation.http) |
| Profil `memoire` | `404` sur la réservation JPA, `201` à la création, empreinte du fichier H2 inchangée | [Lecture](08-profil-memoire.http), [création](09-creation-profil-memoire.http) |
