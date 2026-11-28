# A5 — Cycle de vie d’une réservation côté hôtel

Les réponses `.http` sont des relevés `curl` du service sur l’interface locale,
le 28 novembre 2026. Le test choisit un port libre. Les commandes de
reproduction utilisent le port 8101 et un hôtel démarré avec un dépôt en
mémoire neuf. Le parcours de vérification comprend 20 échanges A5 et 4
échanges complémentaires A3. Les dix tests métier passent avec Maven.

## Reproduire le parcours

Construire l’hôtel comme indiqué dans le [README du service](../../source/hotel/README.md)
et lancer `java -jar target/hotel.jar --spring.profiles.active=memoire` depuis
`source/hotel`. Dans un deuxième terminal PowerShell, utiliser les identifiants fictifs.

```powershell
$api = 'http://localhost:8101/api/v1'
$atlas = 'Authorization: Bearer demo-atlas'
$zenith = 'Authorization: Bearer demo-zenith'
$cle = 'Idempotency-Key: a5-intention-001'
$json = 'Content-Type: application/json'
$demande = '{"offreId":"7","arrivee":"2026-12-01","depart":"2026-12-03","personnes":2,"client":{"nom":"Lovelace","prenom":"Ada"}}'
$modification = '{"personnes":1}'

# Création, puis reprise de Location et de l'ETag
$creation = curl.exe -si -H $atlas -H $cle -H $json --data-binary $demande "$api/reservations"
$creation
$uri = (($creation | Select-String '^Location:' | Select-Object -First 1).Line -split ': ', 2)[1].Trim()
$etag = (($creation | Select-String '^ETag:' | Select-Object -First 1).Line -split ': ', 2)[1].Trim()
curl.exe -i -H $atlas $uri

# Même intention, puis intention distincte sur le même créneau
curl.exe -i -H $atlas -H $cle -H $json --data-binary $demande "$api/reservations"
curl.exe -i -H $zenith -H 'Idempotency-Key: autre-intention' -H $json --data-binary $demande "$api/reservations"

# Modification avec la version lue, puis seconde tentative avec cette version devenue périmée
curl.exe -i -X PATCH -H $atlas -H "If-Match: $etag" -H $json --data-binary $modification $uri
curl.exe -i -X PATCH -H $atlas -H "If-Match: $etag" -H $json --data-binary '{"personnes":2}' $uri

# Annulation répétée, puis lecture de l'état final
curl.exe -i -X DELETE -H $atlas $uri
curl.exe -i -X DELETE -H $atlas $uri
curl.exe -i -H $atlas $uri
```

## Points à commenter dans le compte-rendu

| Situation | Comportement | Relevés |
|---|---|---|
| Secret absent ou inconnu | `401` avec `WWW-Authenticate: Bearer realm="hotel"` | [Absent](02-secret-absent.http), [refusé](01-secret-refuse.http) |
| Offre inconnue dans un `POST` | `422`. Le contenu contient une référence d’offre invalide. | [Offre inconnue](03-offre-inconnue.http) |
| Création puis consultation de `Location` | `201` avec `ETag: "1"`, puis `200` avec la même référence | [Création](05-creation.http), [lecture](06-lecture-location.http) |
| Même clé et même demande logique | `200`, `Idempotent-Replay: true` et même référence. L’ordre des propriétés JSON peut changer. | [Rejeu](07-rejeu.http) |
| Deuxième clé pour une chambre déjà prise | `409`. La vérification du chevauchement et l’écriture sont protégées par le même verrou dans le processus hôtel. | [Conflit](../A3/409-chambre-occupee.http) |
| Même clé et corps différent | `422`. La clé est associée à la demande de création initiale. | [Clé réutilisée](08-cle-reutilisee.http) |
| Réservation d’une autre agence | `403`. L’agence est reconnue, mais la réservation a un autre propriétaire. | [Accès refusé](09-autre-agence.http) |
| Modification conditionnelle | `428` si l’en-tête manque. `200` avec `ETag: "2"` en cas de modification, puis `412` avec l’ancienne version. | [En-tête absent](11-if-match-absent.http), [modification](13-modification.http), [version périmée](14-etag-perime.http), [état conservé](15-etat-apres-refus.http) |
| Annulation répétée | Deux `204`. La réservation reste consultable avec `ANNULEE` et `ETag: "3"`, et la chambre redevient disponible. | [Annulation](16-annulation.http), [second DELETE](17-annulation-rejouee.http), [état final](18-etat-annule.http), [offre libérée](20-offre-liberee.http) |

Le séjour est modélisé par l’intervalle `[arrivée, départ)`. Deux séjours dont
l’un commence le jour où l’autre finit se succèdent. `PATCH` accepte `personnes`
et `client` (nom et prénom complets), et conserve les champs absents. Les
dates sont fixes. La précondition demande des versions explicites entre
guillemets. Une version faible ne satisfait pas `If-Match` et `*` ne désigne
aucune version précise dans ce contrat.

L’hôtel compare la demande validée à celle enregistrée pour `(agence, clé)`.
Le rejeu après modification ou annulation renvoie la réservation dans son état
courant. Le [rejeu après annulation](19-rejeu-apres-annulation.http) permet de
vérifier que la chambre n’est pas réservée de nouveau.

Le dépôt en mémoire perd ses données au redémarrage. Le parcours de
[persistance A8.1](../A8/README.md) utilise le dépôt JPA. La propagation de
la même clé du comparateur à l’hôtel se vérifiera pendant l’intégration avec l’agence.
