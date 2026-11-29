# Service agence

L'agence est **serveur** pour le comparateur et **client** des hôtels. Elle interroge plusieurs hôtels en parallèle, applique sa marge, publie des identifiants composites (`peyrou:7`) et relaie les réservations en y ajoutant son secret. Elle ne dépend d'aucune classe du projet `hotel` et ne stocke rien : les réservations vivent chez l'hôtel. Le contrat HTTP est décrit dans [A1_CONCEPTION_AGENCE.md](../../docs/A1_CONCEPTION_AGENCE.md).

## Organisation

```text
src/main/java/fr/umontpellier/hai704i/agence/
|-- AgenceApplication.java
|-- domaine/          métier, SANS Spring : ServiceAgence, Marge, IdentifiantComposite,
|                     CriteresRecherche, Incident, RefusMetier, FournisseurIndisponible,
|                     FournisseurHotel (le port vers un hôtel)
|-- client/           transport vers les hôtels : ClientHotel (RestClient) + dto/
|-- api/              API publiée : OffresControleur, ReservationsControleur,
|                     GestionErreurs (problem+json), vue/ (représentations)
`-- configuration/    ProprietesAgence (agence.*), ConfigurationAgence (assemblage)
```

Le métier ne voit que l'interface `FournisseurHotel`. `ClientHotel` est le seul endroit qui connaît les URI, statuts et en-têtes de l'hôtel, et il les traduit en `RefusMetier` (l'hôtel a répondu non) ou en `FournisseurIndisponible` (pas de décision : panne, délai, 5xx).

## Construire et lancer

Java 17 minimum, Maven 3.9 minimum, Spring Boot 4.1.1. Les hôtels doivent tourner avant les agences.

```bash
cd source/agence
mvn clean verify                       # compile, 27 tests, produit target/agence.jar
java -jar target/agence.jar            # agence « atlas », port 8201, marge 10 %
java -jar target/agence.jar --server.port=8202 --agence.id=zenith --agence.nom="Zénith Voyages" \
     --agence.marge=0.25 --agence.secret-hotel=demo-zenith
```

Arrêt propre : `Ctrl+C` (arrêt « graceful » : les requêtes en cours se terminent).

## Configuration (`src/main/resources/application.properties`)

| Propriété | Défaut | Rôle |
|---|---|---|
| `server.port` | `8201` | Port de l'agence |
| `agence.id`, `agence.nom` | `atlas`, `Atlas Voyages` | Identité |
| `agence.marge` | `0.10` | Taux de marge (0.25 = 25 %), arrondi au centime `HALF_UP` |
| `agence.secret-hotel` | `${SECRET_HOTEL:demo-atlas}` | Secret **fictif** présenté aux hôtels (`Authorization: Bearer`). Il doit figurer dans `hotel.agences[]` de chaque hôtel. |
| `agence.hotels[i].id` / `.url` / `.secret` | peyrou:8101, saint-roch:8102, antigone:8103 | Hôtels interrogés. `secret` est facultatif (par défaut, `agence.secret-hotel`). |
| `agence.delais.connexion` / `.lecture` | `1s` / `2s` | Délais vers chaque hôtel |
| `agence.pagination.taille` / `.pages-max` | `50` / `5` | Lecture des pages de l'hôtel |
| `agence.appels-simultanes` | `8` | Fils d'appel parallèles aux hôtels |

**Ajouter ou retirer un hôtel sans recompiler.** Passer la liste complète en ligne de commande : une liste fournie sur la ligne de commande *remplace* celle du fichier, elle ne la complète pas.

```bash
java -jar target/agence.jar \
  --agence.hotels[0].id=peyrou --agence.hotels[0].url=http://localhost:8101 \
  --agence.hotels[1].id=lez    --agence.hotels[1].url=http://localhost:8104
```

Autre possibilité : un fichier externe, avec `--spring.config.additional-location=file:./agence-zenith.properties`.

## Exemples

```bash
curl -i "http://localhost:8201/api/v1/offres?ville=Montpellier&arrivee=2026-12-01&depart=2026-12-03&personnes=2"
curl -i -X POST http://localhost:8201/api/v1/reservations -H 'Content-Type: application/json' \
     -H 'Idempotency-Key: essai-001' \
     -d '{"offreId":"peyrou:7","arrivee":"2026-12-01","depart":"2026-12-03","personnes":2,"client":{"nom":"Lovelace","prenom":"Ada"}}'
```

Sous Windows PowerShell, écrire `curl.exe` au lieu de `curl`. Les relevés complets se trouvent dans [releves/A4](../../releves/A4), [A6](../../releves/A6) et [A7](../../releves/A7).

## Tests

- `domaine/ServiceAgenceTest`, `ValeursTest` : métier **sans réseau ni base**, avec des hôtels factices. Ils couvrent la marge et l'arrondi, le tri, l'identifiant composite, les pannes partielles, la règle 502/504, la transmission de la clé et le rejeu.
- `client/ClientHotelTest` : transport, face à de faux hôtels HTTP locaux (serveur du JDK). Il couvre le succès, le port fermé, le délai dépassé (sans attente au-delà du délai), le `500`, le `409` traduit, le `401` sans fuite du secret, la création et le rejeu lus dans le statut et les en-têtes.
