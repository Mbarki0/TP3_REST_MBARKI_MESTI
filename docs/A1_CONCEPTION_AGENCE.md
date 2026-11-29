# A1 — Conception de l'agence et du comparateur

Statut : contribution de Mohamed MESTI au contrat commun, **à valider avec Mohammed Mbarki**. Ce document complète [A1_CONCEPTION_HOTEL.md](A1_CONCEPTION_HOTEL.md) pour le niveau agence et le comparateur. Il décrit l'API réellement implémentée dans `source/agence`, vérifiée par les relevés de `releves/A4`, `releves/A6` et `releves/A7`. La section 7 liste les décisions proposées au binôme.

## 1. Ressources de l'agence

Les URI commencent par `/api/v1`. L'agence reprend les noms de l'hôtel. Elle publie les **mêmes notions vues depuis l'agence** : prix avec marge, identifiants non ambigus, URI de l'agence.

| Ressource | URI | Pourquoi elle mérite un nom |
|---|---|---|
| Collection d'offres agrégées | `/api/v1/offres` | Le comparateur consulte une vue filtrable des offres de tous les hôtels de l'agence. C'est une lecture de collection, qu'on peut mettre en signet et rejouer sans risque. |
| Offre | `/api/v1/offres/{hotel}:{offre}` | Une offre de l'agence se consulte seule. L'identifiant composite (`peyrou:7`) reste unique quand deux hôtels emploient le même identifiant local (`7`). |
| Photo | `/api/v1/offres/{hotel}:{offre}/photo` | Sous-ressource binaire relayée. Le comparateur n'a pas à connaître l'adresse des hôtels. |
| Collection de réservations | `/api/v1/reservations` | Le comparateur y soumet une demande, et l'agence la transmet à l'hôtel désigné. |
| Réservation | `/api/v1/reservations/{hotel}:{ref}` | On relit, modifie et annule une réservation par sa référence composite. Le préfixe dit à l'agence quel hôtel interroger. |

**Ce qui n'est pas une ressource.** La marge, le secret de l'agence et la clé d'idempotence ne sont pas des ressources. La marge est une règle de calcul interne, et le prix publié l'incorpore. Le secret est un justificatif entre l'agence et l'hôtel, qui ne circule jamais vers le comparateur. La clé d'idempotence est une métadonnée de la *requête* : elle voyage dans un en-tête, pas dans une URI. Un « incident » n'est pas non plus une ressource adressable. C'est une partie du *résultat* d'une recherche, qui n'a pas d'existence propre ni de durée de vie au-delà de la réponse.

**L'agence ne stocke rien.** Les réservations vivent chez l'hôtel, qui les persiste en JPA/H2 et mémorise les clés d'idempotence. L'agence relaie, ajoute son secret, applique sa marge et compose ses identifiants. Elle n'a donc ni base ni état à synchroniser. Le rejeu reste sûr à travers elle parce que la clé est transmise sans modification jusqu'à l'hôtel.

## 2. Matrice HTTP de l'agence

| Méthode et chemin | Sens | Sûre | Idempotente | Succès et en-têtes | Refus et défaillances |
|---|---|---|---|---|---|
| `GET /offres?ville&arrivee&depart&personnes` | Recherche agrégée sur tous les hôtels configurés | Oui | Oui | `200`, enveloppe avec `elements`, `total`, `partiel`, `incidents`, `liens.self` | `400` paramètre illisible, `422` critères incohérents (vérifiés **avant** tout appel aux hôtels), `502` aucun hôtel exploitable, `504` tous les hôtels ont dépassé le délai |
| `GET /offres/{id}` | Une offre, prix avec marge | Oui | Oui | `200` | `404` identifiant mal formé, hôtel inconnu ou offre absente, `502`/`504` hôtel indisponible |
| `GET /offres/{id}/photo` | Relais du JPEG de l'hôtel | Oui | Oui | `200`, `Content-Type: image/jpeg`, `Content-Length` et `ETag` repris de l'hôtel | `404`, `406` si `Accept` exclut le JPEG, `502`/`504` |
| `POST /reservations` | Créer, ou rejouer, une réservation chez l'hôtel désigné | Non | Rendue idempotente par `Idempotency-Key` | `201` + `Location` (URI agence) + `ETag` ; rejeu : `200` + `Idempotent-Replay: true`, même référence | `400` JSON illisible ou clé absente, `409` chambre prise, `415`, `422` demande invalide, offre inconnue ou clé réutilisée pour une autre demande, `502` hôtel indisponible **ou secret de l'agence refusé**, `504` hôtel trop lent |
| `GET /reservations/{ref}` | Relire (y compris `ANNULEE`) | Oui | Oui | `200` + `ETag` | `404` référence inconnue **ou appartenant à une autre agence**, `502`/`504` |
| `PATCH /reservations/{ref}` | Modifier personnes et/ou client | Non | Oui pour ces affectations ; un rejeu avec l'ancien `If-Match` donne `412` | `200` + nouvel `ETag` | `404`, `409` réservation annulée, `412` version périmée, `422`, `428` `If-Match` absent (vérifié par l'agence), `502`/`504` |
| `DELETE /reservations/{ref}` | Annuler | Non | Oui | `204`, y compris à la répétition | `404`, `502`/`504` |

Toutes les erreurs sortent en `application/problem+json` (RFC 9457) avec `type`, `title`, `status`, `detail` et `instance`. Les `502`/`504` ajoutent une propriété `incidents` qui nomme chaque hôtel en échec et sa cause. Un `405` porte `Allow`, fourni par Spring MVC ([A7/14](../releves/A7/14-methode-405.http)).

## 3. Représentations

**Offre** (`GET /offres`, `GET /offres/{id}`) :

```json
{
  "id": "peyrou:7",
  "hotel": { "id": "peyrou", "nom": "Hôtel du Peyrou", "ville": "Montpellier", "etoiles": 4 },
  "chambre": "Double vue jardin",
  "capacite": 2,
  "prixParNuit": "132.00",
  "prixTotal": "264.00",
  "devise": "EUR",
  "liens": {
    "self": "http://localhost:8201/api/v1/offres/peyrou:7",
    "photo": "http://localhost:8201/api/v1/offres/peyrou:7/photo"
  }
}
```

Ce qui ne circule pas : le prix de base de l'hôtel (240 €), l'adresse de l'hôtel (`localhost:8101`) et le secret. Les liens pointent vers l'agence. `prixTotal` n'apparaît que pour une recherche datée.

**Enveloppe de recherche**, avec un résultat partiel ([A6/01](../releves/A6/01-partiel-hotel-lent.http)) :

```json
{
  "agence": "atlas",
  "elements": [ "…offres classées par prixTotal, puis prixParNuit…" ],
  "total": 2,
  "partiel": true,
  "incidents": [
    { "fournisseur": "antigone", "cause": "DELAI_LECTURE",
      "detail": "connecté, mais pas de réponse dans le délai fixé" }
  ],
  "liens": { "self": "http://localhost:8201/api/v1/offres?…" }
}
```

Causes d'incident : `INJOIGNABLE` (connexion refusée ou hôte inconnu), `DELAI_CONNEXION`, `DELAI_LECTURE`, `ERREUR_FOURNISSEUR` (l'hôtel a répondu 5xx) et `REPONSE_INVALIDE` (corps illisible ou statut inattendu).

**Réservation** : `reference` et `offreId` composites, `hotel`, dates, `personnes`, `client {nom, prenom}`, `prixTotal` **avec marge**, `devise`, `liens.self` et `liens.offre` (URI agence). La demande de création reprend le corps de l'hôtel, avec l'offre en identifiant composite.

## 4. Composition et pannes partielles (A6)

1. **Liste configurable.** Les hôtels se déclarent dans `agence.hotels[i].id/url`, avec un `secret` facultatif par hôtel (sinon `agence.secret-hotel`). Ajouter un hôtel ne demande aucune recompilation.
2. **Interrogation parallèle, échec isolé.** Chaque hôtel est interrogé dans sa propre tâche. Le `try/catch` est *par hôtel* : un échec devient un `Incident` nommé et n'emporte pas les autres. La recherche dure donc le temps du plus lent, borné par son délai, et non la somme des délais.
3. **Pagination.** L'agence lit **toutes** les pages utiles de chaque hôtel (`taille=50`, au plus 5 pages) avant d'agréger et de trier. Elle publie la liste complète sans paginer à son tour. Le nombre d'offres reste faible ici, et l'enveloppe permettra d'ajouter `page`/`taille` sans casser le comparateur.
4. **Décision finale.**
   - Au moins un hôtel a répondu, même avec `elements: []` : `200`, avec les offres et les incidents.
   - Aucun hôtel exploitable et **tous** les échecs sont des délais : `504 Gateway Timeout`.
   - Aucun hôtel exploitable dans les autres cas : `502 Bad Gateway`.

   Dans les trois cas, le problème est désigné **en amont**. Un `500` de l'agence voudrait dire que l'agence elle-même est fautive.
5. **Délais.** Vers les hôtels, 1 s de connexion et 2 s de lecture. Vers les agences, le comparateur attend 1 s pour la connexion et **5 s** pour la lecture. Une recherche d'agence dure au plus environ 3 s par page (hôtels en parallèle), et le comparateur doit attendre plus longtemps que l'agence, sinon un seul hôtel lent lui ferait perdre toute l'agence au lieu d'un résultat partiel.

## 5. Refus métier ou défaillance : la traduction

| Réponse de l'hôtel | Vocabulaire de l'agence | Statut publié par l'agence | Pourquoi |
|---|---|---|---|
| `409 offre-deja-prise` | `RefusMetier(OFFRE_DEJA_PRISE)` | `409` | Décision de l'hôtel, conservée telle quelle |
| `409 reservation-annulee` | `RefusMetier(RESERVATION_ANNULEE)` | `409` | Idem |
| `412` | `VERSION_PERIMEE` | `412` | L'`ETag` est relayé de bout en bout |
| `422` (`cle-idempotence-reutilisee`, `offre-inconnue`, autre) | `CLE_REUTILISEE`, `OFFRE_INCONNUE`, `DEMANDE_INVALIDE` | `422` | Demande lisible mais inacceptable |
| `404` sur une réservation | `RESERVATION_INCONNUE` | `404` | |
| `403` (réservation d'une autre agence) | `RESERVATION_INCONNUE` | `404`, détail neutre | Vue de cette agence, la réservation n'existe pas. Ne pas révéler l'existence d'une réservation tierce |
| `401` (secret refusé) | `AGENCE_NON_AUTORISEE` | `502` | Le comparateur n'y peut rien, et s'authentifier ne changerait rien. C'est un défaut entre l'agence et son amont |
| `5xx` | `FournisseurIndisponible(ERREUR_FOURNISSEUR)` | `502` | Défaillance du fournisseur, pas de l'agence |
| Connexion refusée | `INJOIGNABLE` | `502` | |
| Délai dépassé | `DELAI_CONNEXION` / `DELAI_LECTURE` | `504` | |

Ce découpage est fait à un seul endroit, `client/ClientHotel.appeler`. Le métier (`domaine/ServiceAgence`) ne voit que `RefusMetier` et `FournisseurIndisponible`, et n'importe rien de Spring Web.

## 6. Le comparateur

Le comparateur est un projet indépendant, sans serveur web, avec une CLI. Il interroge les agences de `comparateur.agences[i]` en parallèle. Une agence absente devient un incident (`agence zenith : agence injoignable`), et les incidents d'hôtels signalés par une agence remontent aussi (`agence atlas → hôtel antigone`). Le tri se fait par `prixTotal`, ce qui explique que la CLI **exige les dates**. Il n'y a donc jamais d'offre sans prix total dans le classement. Les offres sans prix, si une agence en publiait, iraient en fin de liste.

**Idempotence de bout en bout.** C'est le comparateur qui choisit la clé, parce que c'est lui qui sait si l'utilisateur *réessaie* ou exprime une *nouvelle* intention (`IntentionsReservation`). La même intention réutilise la même clé, une intention différente reçoit une nouvelle clé (UUID). La clé suit le chemin comparateur → agence (`Idempotency-Key`) → hôtel (même en-tête, même valeur), et l'agence y ajoute son `Authorization: Bearer`. Après un délai dépassé ou une agence injoignable, la CLI propose de réessayer avec la même clé, sans risque de doublon. Preuve : [A7/05](../releves/A7/05-creation.http) et [A7/06](../releves/A7/06-rejeu-meme-cle.http), même référence, `201` puis `200` avec `Idempotent-Replay: true`.

**Référence donnée à l'utilisateur** : `agence:hôtel:réf` (ex. `atlas:peyrou:R-b08b…`). Elle suffit à retrouver la réservation depuis une nouvelle session, par exemple après un redémarrage.

## 7. Décisions proposées au binôme (à valider)

1. **Marge.** Prix agence = prix hôtel × (1 + taux), arrondi au centime, `HALF_UP`, appliqué séparément à `prixParNuit` et `prixTotal`. Exemple : 240 € → 264 € (10 %), 300 € (25 %).
2. **Format des résultats partiels.** `partiel` + `incidents[{fournisseur, cause, detail}]` dans l'enveloppe `200`, et la même liste dans le `problem+json` des `502`/`504`.
3. **Règle d'échec total.** `504` si tous les échecs sont des délais, `502` sinon (proposition de la v0.1, retenue).
4. **`403` → `404`** à l'agence, et **`401` → `502`**.
5. **Pas de pagination côté agence** pour le socle.
6. **Générateur de pannes côté hôtel.** J'ai ajouté `configuration/InjectionPannes` dans `source/hotel` : un filtre **inactif par défaut**, réglé par `--hotel.latence-ms=…` et `--hotel.panne-500=true`. Il ne touche ni au métier, ni aux contrôleurs, ni au dépôt. **À relire par Mohammed.**
7. **Encodage.** `hotel.nom` est passé en `Hôtel du Peyrou` dans `application.properties` de l'hôtel, que Spring Boot lit en ISO-8859-1 (avant : « HÃ´tel » dans le JSON). **À relire par Mohammed.**

## 8. Écarts et limites connus

- Le comparateur ne s'authentifie pas auprès de l'agence : n'importe quel client peut lire une réservation s'il connaît sa référence. La référence contient un UUID, mais ce n'est pas une protection. Une amélioration serait un secret par client du comparateur.
- Si la marge d'une agence change, la relecture d'une réservation affiche le prix avec la nouvelle marge, puisque l'agence ne stocke pas le prix publié à la création. Il faudrait que l'hôtel conserve un « prix agence », ou que l'agence ait son propre dépôt.
- La pagination côté agence et le cache (`If-None-Match`) ne sont pas mis en œuvre.
