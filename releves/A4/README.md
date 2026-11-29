# A4 — L'agence, client REST explicite

Ces relevés sont des réponses `curl -si` de l'agence, produits le 29 novembre 2026 par `scripts/releves-agence.sh` sur des bases H2 neuves. Configuration : hôtels peyrou (8101), saint-roch (8102), antigone lent (8103), agences atlas (8201, 10 %) et zenith (8202, 25 %). Les secrets sont fictifs.

| Fichier | Situation | Ce qu'il montre |
|---|---|---|
| `01-recherche-reussie.http` | Recherche datée | `200`, offres `peyrou:7` et `saint-roch:7` à 264 € (240 € chez l'hôtel + 10 %), incident nommé pour antigone |
| `02-creation.http` | Création | `201`, `Location` **de l'agence** (`/api/v1/reservations/peyrou:R-…`), `ETag: "1"` relayé |
| `03-refus-409-chambre-prise.http` | Même chambre, autre clé | **Refus métier** : le `409` de l'hôtel est conservé, avec son `detail` |
| `04-refus-422-capacite.http` | 5 personnes pour une chambre de 2 | **Refus métier** `422` relayé |
| `05-hotel-arrete-502.http` | Agence dont le seul hôtel est arrêté | **Panne**, et non refus : `502`, `incidents[{fournisseur:"peyrou", cause:"INJOIGNABLE"}]`, réponse immédiate, aucune trace d'exception |
| `06-secret-errone-502.http` | Agence lancée avec un mauvais secret | L'hôtel répond `401` à l'agence, l'agence publie `502 agence-non-autorisee`. Rien n'est réservé. |

Pour reproduire : `scripts/demo.sh demarrer`, puis `scripts/releves-agence.sh`. Le délai dépassé est couvert par [A6](../A6/README.md) et par `ClientHotelTest`.
