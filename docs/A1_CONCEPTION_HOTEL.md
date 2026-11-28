# A1 — Conception du service hôtel

Statut : contribution de Mohammed au contrat commun, à valider avec Mohamed MESTI. Ce document prolonge la v0.1 de `CONTRAT_API_PROPOSITION.md`. Il décrit le service hôtel avant son implémentation. Les choix d’interface de l’agence restent à intégrer dans le contrat commun.

## 1. Ressources et relations

Les URI commencent par `/api/v1`. Les collections utilisent le pluriel. Le chemin identifie une ressource, les paramètres de requête filtrent une collection et la méthode HTTP indique l’opération.

| Ressource | URI | Pourquoi cette adresse |
|---|---|---|
| Collection d’offres | `/api/v1/offres` | L’agence peut consulter le catalogue ou demander une vue filtrée par ville, période et nombre de personnes. |
| Offre | `/api/v1/offres/{id}` | Une offre a un identifiant stable dans son hôtel et peut être consultée indépendamment d’une recherche. |
| Photo | `/api/v1/offres/{id}/photo` | L’image appartient à une offre et peut être récupérée séparément avec ses propres en-têtes. |
| Collection de réservations | `/api/v1/reservations` | L’agence soumet une demande à la collection. L’hôtel attribue la référence à la création. |
| Réservation | `/api/v1/reservations/{ref}` | La référence permet de relire, modifier ou annuler la réservation. |

L’offre expose un lien vers sa photo. La réservation expose un lien vers son offre et sa propre URI. Les identifiants d’offre et références de réservation sont locaux à une instance d’hôtel. L’agence peut les rendre uniques dans son API en ajoutant l’identifiant de l’hôtel.

## 2. Matrice HTTP du service hôtel

Les chemins ci-dessous sont relatifs à `/api/v1`.

| Méthode et chemin | Sens | Sûre ? | Idempotente ? | Succès et en-têtes | Refus principaux |
|---|---|---|---|---|---|
| `GET /offres` | Consulter la collection, éventuellement filtrée | Oui | Oui | `200`, enveloppe même si la liste est vide | `400` paramètre illisible, `422` critères incohérents |
| `GET /offres/{id}` | Consulter une offre | Oui | Oui | `200`, représentation JSON | `404` offre inconnue |
| `GET /offres/{id}/photo` | Charger le JPEG de l’offre | Oui | Oui | `200` avec `Content-Type: image/jpeg`, `Content-Length` et `ETag` | `404` photo ou offre inconnue, `406` si le client refuse le JPEG |
| `POST /reservations` | Créer une réservation | Non | Non par nature. Rejeu garanti pour la même agence, la même clé et les mêmes données. | `201` à la création, `200` au rejeu, avec `Location` et `ETag` | `400` JSON illisible ou clé absente, `401` accès non authentifié, `409` offre occupée, `415` format envoyé non pris en charge, `422` contenu refusé |
| `GET /reservations/{ref}` | Relire la réservation, y compris son état annulé | Oui | Oui | `200` avec `ETag` | `401`, `403` autre agence propriétaire, `404` référence inconnue |
| `PATCH /reservations/{ref}` | Modifier les coordonnées fictives du client ou le nombre de personnes | Non | Oui pour les opérations d’affectation prévues ici. Rejouer la même requête après modification avec le même ancien `If-Match` donne `412`. | `200` avec l’`ETag` courant | `400` requête illisible, `401`, `403`, `404`, `409` réservation annulée, `412` version périmée, `415`, `422`, `428` précondition absente |
| `DELETE /reservations/{ref}` | Annuler la réservation et libérer la chambre | Non | Oui. Répéter la demande ne libère rien de plus. | `204` sans corps, y compris après une première annulation | `401`, `403`, `404` |

Une méthode non prise en charge sur une ressource existante renvoie `405` et un `Allow` qui correspond aux méthodes effectivement supportées. Les refus A3 sont centralisés et utilisent `application/problem+json` avec `type`, `title`, `status`, `detail` et `instance`. Exemples de catégories stables : `offre-inconnue`, `offre-deja-prise`, `cle-idempotence-reutilisee`, `version-perimee`. Pour les routes JSON, vérifier également le comportement quand le client demande un type incompatible. La lecture conditionnelle avec `If-None-Match` peut être conservée si le binôme le décide. Le `ETag` de la photo reste requis dans le socle.

## 3. Représentations et règles du métier

- **Recherche.** Les filtres sont `ville`, `arrivee`, `depart` et `personnes`. Les dates ISO vont par paire et `arrivee < depart`. Un format de date illisible relève du `400`, une période de durée nulle ou des dates incomplètes du `422`. Une recherche sans résultat renvoie `200` et `elements: []`. La v0.1 propose les champs `page`, `taille`, `total` et `liens`. Décider ensemble si la pagination sera mise en œuvre ou si l’enveloppe restera minimale pour A2.
- **Offre.** La représentation contient `id`, `hotel` (identifiant, nom, ville, étoiles), `chambre`, `capacite`, `prixParNuit`, `devise` et `liens.self`/`liens.photo`. Elle contient `prixTotal` dans une recherche datée. Avec la convention v0.1, les montants sont des chaînes décimales à deux chiffres et la devise est `EUR`.
- **Réservation.** Le corps de création contient `offreId`, `arrivee`, `depart`, `personnes` et `client` (nom et prénom fictifs). La réponse ajoute `reference`, `statut` (`CONFIRMEE` ou `ANNULEE`), `prixTotal`, `devise` et `liens`. Le client peut suivre le `Location` du `201`.
- **Photo.** Le JSON transporte le lien. Le corps binaire du `GET /offres/{id}/photo` transporte le JPEG.
- **Données internes.** La clé primaire JPA, la version interne, le secret d’agence et la clé d’idempotence ne figurent pas dans les représentations JSON. Le domaine, les DTO HTTP et les entités de persistance restent séparés.

Exemple de réponse à `GET /api/v1/offres?ville=Montpellier&arrivee=2026-12-01&depart=2026-12-03&personnes=2`. La période couvre deux nuits. L’exemple conserve l’enveloppe de la v0.1 le temps de valider la pagination avec le binôme.

```json
{
  "elements": [
    {
      "id": "7",
      "hotel": { "id": "peyrou", "nom": "Hôtel du Peyrou", "ville": "Montpellier", "etoiles": 4 },
      "chambre": "Double vue jardin",
      "capacite": 2,
      "prixParNuit": "120.00",
      "prixTotal": "240.00",
      "devise": "EUR",
      "liens": {
        "self": "http://localhost:8101/api/v1/offres/7",
        "photo": "http://localhost:8101/api/v1/offres/7/photo"
      }
    }
  ],
  "page": 0,
  "taille": 20,
  "total": 1,
  "liens": { "self": "http://localhost:8101/api/v1/offres?ville=Montpellier&arrivee=2026-12-01&depart=2026-12-03&personnes=2&page=0&taille=20" }
}
```

## 4. Réservation, rejeu et concurrence

1. **Authentifier l’agence.** Les routes de réservation demandent `Authorization: Bearer <secret-fictif>`. Un secret absent ou inconnu donne `401` et `WWW-Authenticate: Bearer realm="hotel"`. Une autre agence authentifiée ne peut pas accéder à la réservation et reçoit `403`. Les secrets sont configurables.
2. **Rejouer une demande.** La clé `Idempotency-Key` identifie la demande dans le périmètre d’une agence. Proposition : même clé et même demande logique → `200`, même référence et état courant, avec son `ETag`. L’ordre des champs JSON n’affecte pas l’égalité des données validées. Même clé avec des données différentes → `422`. Le lien entre la clé et la réservation doit survivre au redémarrage si le binôme retient ce comportement au contrat. Le contrôle du rejeu précède le contrôle de disponibilité d’une nouvelle création.
3. **Arbitrer deux demandes différentes.** Deux clés différentes peuvent viser la même chambre sur des périodes qui se chevauchent. Le contrôle de disponibilité et la création doivent former une opération atomique. Une demande obtient `201` et l’autre `409`. Proposition : travailler avec l’intervalle `[arrivée, départ)`, qui autorise une nouvelle arrivée le jour du départ précédent. Une offre inconnue dans le corps de création reçoit `422` dans cette proposition. La lecture directe d’une offre inconnue reçoit `404`.
4. **Protéger la modification.** Le `GET` donne un `ETag`, par exemple `"1"`. Le `PATCH` indique la version lue avec `If-Match`. Un champ absent est conservé. Un champ fourni doit être valide. Les dates restent fixes dans cette proposition. Une modification effective change l’`ETag`. Plusieurs clients utilisant l’ancienne version ne peuvent donc pas s’écraser mutuellement. Une précondition fausse donne `412`. Une précondition absente donne `428` dans cette proposition.
5. **Annuler.** La réservation reste consultable avec l’état `ANNULEE`. L’annulation libère le créneau et fait évoluer la version une seule fois. La répétition du `DELETE` ne change plus ni l’état ni la version.

## 5. Pourquoi éviter les trois POST d’action de l’énoncé

- `POST /chercherOffres` donne moins d’informations au client et aux intermédiaires sur le caractère sûr de l’opération. Avec `GET /offres?...`, l’adresse contient les critères et peut être partagée ou mise en signet. La méthode est adaptée aux mécanismes de cache HTTP.
- `POST /reserverChambre` nomme une action. `POST /reservations` indique explicitement la collection où l’hôtel crée une réservation. Le `201` et le `Location` indiquent la ressource créée. La clé d’idempotence est nécessaire si l’appel doit pouvoir être rejoué après une réponse perdue.
- `POST /annulerReservation` ne donne aucune garantie de rejeu par sa méthode seule. `DELETE /reservations/{ref}` identifie l’objet à annuler et rend l’effet attendu du rejeu explicite. Un `POST` d’action reste défendable pour une opération métier qui déclenche un traitement sans correspondre naturellement à la lecture, au remplacement ou à la suppression d’une ressource existante, par exemple soumettre un lot de demandes à valider.

## 6. Vérifications à exécuter pendant l’implémentation

| Étape | Scénario | Résultat attendu |
|---|---|---|
| A2 | Liste filtrée vide, puis détail d’une offre absente | `200` avec enveloppe et liste vide, puis `404` |
| A2 | Lire le lien photo publié par l’offre, puis demander la même URI avec `Accept: application/json` | JPEG avec type, longueur et version, puis `406` |
| A3 | Requête illisible, ressource inconnue, méthode non supportée, offre occupée, mauvais média envoyé, données invalides | `400`, `404`, `405` avec `Allow`, `409`, `415`, `422` avec relevés HTTP |
| A5 | Authentification avec secret erroné, puis création avec le bon secret et lecture de `Location` | `401` avec challenge, puis `201` et lecture `200` |
| A5 | Rejouer le `POST` avec les mêmes données et la même clé, puis changer les données en gardant la clé | `200` et même référence sans doublon, puis `422` |
| A5 | Envoyer deux créations en parallèle pour le même créneau avec deux clés différentes | Un `201` et un `409` |
| A5 | Lire l’`ETag`, modifier, puis rejouer le `PATCH` avec la version ancienne | `200` avec nouvelle version, puis `412` |
| A5 | Annuler deux fois puis consulter la réservation | Deux `204`, puis `200` avec `ANNULEE`. Le créneau est à nouveau disponible. |
| A8 | Réserver, redémarrer l’hôtel, suivre la même URI de réservation | `200` avec la réservation conservée par JPA/H2 |

## 7. À fusionner avec le contrat commun

Valider la forme des réponses de réservation de l’agence, la propagation de la clé, le relais photo si l’agence publie un lien, les opérations de modification accessibles depuis l’agence et la traduction des erreurs distantes. Confirmer également les choix proposés sur la pagination, les statuts et le corps du rejeu. Après cette validation, la première implémentation côté hôtel est **A2 en mémoire**, avec le catalogue, les filtres, la lecture d’une offre et le JPEG. A3, A5 et JPA/H2 suivent dans cet ordre.
