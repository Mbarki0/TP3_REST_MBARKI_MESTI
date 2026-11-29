# A6 — Plusieurs hôtels, défaillances partielles

Relevés `curl -si` du 29 novembre 2026 (`scripts/releves-agence.sh`). L'hôtel lent est lancé avec `--hotel.latence-ms=5000`, au-delà des 2 s de lecture de l'agence. L'hôtel en panne est lancé avec `--hotel.panne-500=true`. L'hôtel « ferme » est configuré sur un port où rien n'écoute (8109).

| Fichier | Hôtels de l'agence | Résultat |
|---|---|---|
| `01-partiel-hotel-lent.http` | peyrou (normal), saint-roch (normal), antigone (lent) | `200` en environ 2 s (et non 5 s) : offres des deux hôtels debout, `partiel: true`, incident `antigone / DELAI_LECTURE` |
| `02-partiel-500-et-arrete.http` | peyrou (normal), lez (`500`), ferme (arrêté) | `200` : offres de peyrou, incidents `lez / ERREUR_FOURNISSEUR` (« l'hôtel a répondu 500 ») et `ferme / INJOIGNABLE`. Le `500` est imputé au fournisseur, pas à l'agence. |
| `03-aucun-hotel-502.http` | lez (`500`), ferme (arrêté) | `502 Bad Gateway`, `problem+json` avec la liste des incidents |
| `04-tous-trop-lents-504.http` | antigone (lent) seul | `504 Gateway Timeout` : tous les échecs sont des délais |

Règle appliquée : au moins une réponse exploitable, même une liste vide, donne `200` avec les offres et les incidents. Sinon, `504` si tous les échecs sont des délais, `502` dans les autres cas.
