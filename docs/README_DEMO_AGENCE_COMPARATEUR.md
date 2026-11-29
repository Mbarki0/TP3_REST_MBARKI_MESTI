# Lancer la chaîne complète et dérouler la démonstration

Contribution au `README.pdf` : commandes agence, comparateur et CLI. Les commandes de l'hôtel et de H2 sont dans [source/hotel/README.md](../source/hotel/README.md).

## Versions

- Java 17 minimum. Chaîne vérifiée avec OpenJDK 21.0.13 et Apache Maven 3.9.11 ; **indiquer ici les versions de la machine de démonstration** (`java -version`, `mvn -v`).
- Spring Boot 4.1.1 dans les trois projets, avec une connexion réseau à la première construction pour Maven Central.

## Construire (depuis une copie propre)

```bash
(cd source/hotel && mvn clean verify)        # 10 tests  -> target/hotel.jar
(cd source/agence && mvn clean verify)       # 27 tests  -> target/agence.jar
(cd source/comparateur && mvn clean verify)  # 16 tests  -> target/comparateur.jar
```

## Ports et rôles

| Processus | Port | Lancement | Rôle dans la démo |
|---|---|---|---|
| Hôtel peyrou | 8101 | `java -jar source/hotel/target/hotel.jar --server.port=8101 --hotel.id=peyrou` | normal |
| Hôtel saint-roch | 8102 | `… --server.port=8102 --hotel.id=saint-roch --hotel.nom="Hôtel Saint-Roch"` | normal |
| Hôtel antigone | 8103 | `… --server.port=8103 --hotel.id=antigone --hotel.nom="Hôtel Antigone" --hotel.latence-ms=5000` | **lent** (5 s, plus que les 2 s de l'agence) |
| Agence atlas | 8201 | `java -jar source/agence/target/agence.jar` | marge 10 %, secret `demo-atlas` |
| Agence zenith | 8202 | `… --server.port=8202 --agence.id=zenith --agence.nom="Zénith Voyages" --agence.marge=0.25 --agence.secret-hotel=demo-zenith` | marge 25 % |
| Comparateur | — | `java -jar source/comparateur/target/comparateur.jar` | CLI, interroge 8201 et 8202 |

Ordre : **hôtels → agences → comparateur**, un terminal par processus, ou `scripts/demo.sh demarrer` (Linux/macOS) qui lance hôtels et agences en arrière-plan avec leurs journaux dans `demo-execution/`. Pour faire tourner un hôtel en `500` : `--hotel.panne-500=true`.

**Données fictives.** Chaque hôtel propose l'offre `1` (simple, 1 personne, 90 €/nuit) et l'offre `7` (double vue jardin, 2 personnes, 120 €/nuit). Les clients sont fictifs (Lovelace Ada, Hopper Grace…). Les secrets d'agence `demo-atlas` et `demo-zenith` sont fictifs, à surcharger par `SECRET_HOTEL` hors démonstration.

**Repartir d'une base vide.** Arrêter les hôtels, puis supprimer `donnees/` dans le dossier d'où ils ont été lancés (`demo-execution/donnees/` avec le script).

**Arrêt propre.** Dans la CLI : `0`, ou `Ctrl+D` (`Ctrl+Z` puis Entrée sous Windows). Pour les services : `Ctrl+C` dans chaque terminal, ou `scripts/demo.sh arreter`, qui envoie SIGTERM et attend la fin réelle de chaque processus. Les services sont configurés en `server.shutdown=graceful`.

## Scénario de la vidéo (cases à cocher du sujet)

| Étape | Action | Ce qu'on voit |
|---|---|---|
| 1. Démarrage | Lancer les trois hôtels, puis les deux agences, puis le comparateur, chacun dans son terminal | « Started … » dans chaque terminal |
| 2. Recherche | CLI `1`, Montpellier, 2026-12-01, 2026-12-03, 2 | 4 lignes : `peyrou:7` et `saint-roch:7` à **264 €** (atlas) et **300 €** (zenith). Résultat PARTIEL : « agence atlas → hôtel antigone : delai lecture » |
| 3. Prix par agence | CLI `2`, offre 1 | « Même chambre chez zenith : 150.00 € par nuit, 300.00 € le séjour » |
| 4. Réservation | CLI `3`, offre 1, Lovelace, Ada | « Réservation confirmée. », référence `atlas:peyrou:R-…` |
| 5. Rejeu | CLI `4` | Même clé affichée, « AUCUNE nouvelle réservation n'a été créée », même référence |
| 6. Refus métier | CLI `3`, l'offre zenith `peyrou:7`, autre nom | « REFUS (offre deja prise) : Cette chambre est déjà réservée… » |
| 7. Secret erroné | Lancer `java -jar source/agence/target/agence.jar --server.port=8203 --agence.id=pirate --agence.secret-hotel=mauvais`, puis `curl -i -X POST localhost:8203/api/v1/reservations -H 'Content-Type: application/json' -H 'Idempotency-Key: p1' -d '{"offreId":"saint-roch:1","arrivee":"2026-12-01","depart":"2026-12-03","personnes":1,"client":{"nom":"Turing","prenom":"Alan"}}'` | `502 agence-non-autorisee` (« l'hôtel a refusé les identifiants de l'agence (401) »). Une nouvelle recherche montre `saint-roch:1` toujours disponible. |
| 8. Défaillance partielle | `Ctrl+C` sur l'agence zenith, puis CLI `1` | Offres d'atlas affichées, « agence zenith : agence injoignable ». Variante : arrêter l'hôtel saint-roch, atlas rend peyrou et nomme saint-roch. |
| 9. Persistance | `Ctrl+C` sur l'hôtel peyrou, le relancer avec la même commande, puis CLI `5` et la référence notée | Même réservation, statut CONFIRMEE. Pendant l'arrêt, la CLI affiche « INDISPONIBLE (hotel indisponible) ». |
| 10. Arrêt propre | CLI `0`, puis `Ctrl+C` sur chaque service | « Au revoir. », arrêt sans trace d'erreur |

Relevés de référence : [releves/A4](../releves/A4/README.md), [A6](../releves/A6/README.md), [A7](../releves/A7/README.md), [A8.2](../releves/A8.2/parcours-cli.txt).
