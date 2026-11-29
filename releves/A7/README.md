# A7 — API de l'agence : marge, identifiants, rejeu propagé

Relevés `curl -si` du 29 novembre 2026 (`scripts/releves-agence.sh`). La chambre `peyrou:7` a été réservée en A4 pour ces dates : elle n'apparaît donc plus dans `01` et `02`, et `saint-roch:7` sert d'exemple.

| Fichier | Ce qu'il montre |
|---|---|
| `01-atlas-marge-10.http`, `02-zenith-marge-25.http` | La **même chambre** `saint-roch:7`, à 240 € chez l'hôtel, coûte **264 €** chez atlas et **300 €** chez zenith. Le prix de base n'apparaît pas. |
| `03-offre-composite.http` | `GET /offres/saint-roch:7` : identifiant composite, liens vers l'agence |
| `04-photo-relayee.http` | Photo relayée par l'agence : `image/jpeg`, `Content-Length`, `ETag` de l'hôtel |
| `05-creation.http`, `06-rejeu-meme-cle.http` | Même `Idempotency-Key` : `201`, puis `200` + `Idempotent-Replay: true`, **même référence**. La clé est passée telle quelle à l'hôtel. |
| `07-lecture-location.http` | `GET` sur la `Location` : `200` + `ETag` |
| `08-autre-agence-404.http` | Atlas lit une réservation de zenith : `404` à détail neutre (l'hôtel avait répondu `403`) |
| `09-modification.http`, `10-version-perimee-412.http` | `PATCH` avec `If-Match: "1"` : `200`, `ETag: "2"`. Le même `If-Match` rejoué donne `412`. |
| `11-annulation.http`, `12-annulation-rejouee.http` | `204` deux fois : l'effet ne se produit qu'une fois |
| `13-criteres-incoherents-422.http` | Critères refusés par l'agence elle-même, sans appel aux hôtels |
| `14-methode-405.http` | `405` avec `Allow: GET` |

La chaîne vue par l'utilisateur, CLI comprise, est tracée dans [A8.2/parcours-cli.txt](../A8.2/parcours-cli.txt).
