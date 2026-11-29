# Compte-rendu — sections A4, A6, A7 et A8.2 (lot de Mohamed MESTI)

> Brouillon à intégrer dans `Compte-Rendu.pdf`. Chaque section suit le même plan : ce qui est réalisé, les choix et leur justification, la preuve. Les preuves renvoient à des relevés réels (`releves/A4`, `A6`, `A7`, `A8.2`), produits par `scripts/releves-agence.sh` et rejouables. **Avant le rendu, les rejouer sur notre machine** et vérifier que le texte correspond toujours aux fichiers.

## Architecture d'ensemble

```mermaid
flowchart LR
  CLI["comparateur (CLI)<br/>processus 4"] -- HTTP --> A1["agence atlas :8201<br/>marge 10 %"]
  CLI -- HTTP --> A2["agence zenith :8202<br/>marge 25 %"]
  A1 -- HTTP + Bearer demo-atlas --> H1["hôtel peyrou :8101"]
  A1 --> H2["hôtel saint-roch :8102"]
  A1 --> H3["hôtel antigone :8103 (lent)"]
  A2 -- HTTP + Bearer demo-zenith --> H1
  A2 --> H2
  A2 --> H3
  H1 --- D1[("H2 donnees/peyrou.mv.db")]
  H2 --- D2[("H2 saint-roch")]
  H3 --- D3[("H2 antigone")]
```

Il y a trois projets Maven indépendants, `source/hotel`, `source/agence` et `source/comparateur`. Ils ne partagent ni code ni base : chacun a ses propres DTO de transport. Chaque niveau ne parle qu'au niveau immédiatement inférieur, et uniquement en HTTP.

Dans l'agence comme dans le comparateur, la même structure en trois couches se répète :

| Couche | Agence | Comparateur | Dépend de Spring Web ? |
|---|---|---|---|
| Métier | `domaine/ServiceAgence` + port `FournisseurHotel` | `domaine/Comparateur` + port `Agence` | **Non** |
| Transport sortant | `client/ClientHotel` (RestClient) | `client/ClientAgence` (RestClient) | Oui, et c'est le seul endroit |
| Entrée | `api/*Controleur` + `GestionErreurs` | `console/Console` (sans URL ni statut) | Contrôleurs : oui ; console : non |

---

## A4 — L'agence : un client REST explicite

**Réalisé.**
- Projet `source/agence` (Spring Boot 4.1.1, `spring-boot-starter-webmvc`, `-validation`, `-restclient`).
- Un `ClientHotel` par hôtel configuré. `RestClient.Builder` est injecté par Spring dans `ConfigurationAgence` puis cloné : il n'est jamais construit avec `new`.
- Délais explicites (`HttpClientSettings.defaults().withTimeouts(connexion, lecture)`), lus dans la configuration (`agence.delais.*`).

**Lire le protocole, pas seulement le corps.** Toutes les lectures passent par `.retrieve().toEntity(...)`, qui rend le statut **et** les en-têtes. À la création, le client lit :
- le statut : `201` pour une création, `200` pour un rejeu ;
- `Idempotent-Replay` ;
- `Location`, conservée pour la trace (l'agence publie ses propres URI) ;
- `ETag`, relayé comme version.

**Distinguer refus métier et défaillance.** Toute exception de Spring Web est interceptée dans une seule méthode, `ClientHotel.appeler`, qui la traduit en deux familles du métier :

| Ce qui arrive | Famille | Cause ou motif |
|---|---|---|
| L'hôtel répond 4xx | `RefusMetier` : l'hôtel a *décidé* | motif lu dans le statut et le `type` du `problem+json` : `OFFRE_DEJA_PRISE`, `DEMANDE_INVALIDE`, `VERSION_PERIMEE`… |
| L'hôtel répond 5xx | `FournisseurIndisponible` | `ERREUR_FOURNISSEUR` |
| Connexion refusée | `FournisseurIndisponible` | `INJOIGNABLE` |
| Délai dépassé | `FournisseurIndisponible` | `DELAI_CONNEXION` ou `DELAI_LECTURE` |

Les causes sont distinguées en parcourant la chaîne des exceptions (`HttpConnectTimeoutException`, `HttpTimeoutException`/`SocketTimeoutException`, `ConnectException`), parce que le délai dépassé et la connexion impossible arrivent tous deux par `ResourceAccessException` (piège 4 de l'annexe 1).

**Choix et justification.**
- Le métier (`domaine/`) n'importe rien de Spring. On peut le vérifier : aucune classe du dossier n'importe `org.springframework`. Cette séparation permet de tester la composition et les pannes avec des hôtels factices, sans réseau.
- Le client ne rend pas les statuts invisibles : il les convertit en motifs et causes nommés, en gardant le `detail` de l'hôtel. L'agence peut ainsi republier le bon code (A7) et la CLI afficher la vraie raison.
- Il n'y a ni `Thread.sleep` côté client, ni `System.exit`, ni adresse statique : tout passe par `ProprietesAgence`.
- Un `401` de l'hôtel (secret refusé) n'est pas renvoyé tel quel au comparateur : il devient `502`, parce que le défaut est entre l'agence et son amont et que le comparateur ne peut pas le corriger en s'authentifiant.

**Preuve.** Voir [releves/A4](../releves/A4/README.md) : recherche réussie (`01`), refus réels `409` (`03`) et `422` (`04`), hôtel arrêté (`05`, `502` immédiat, incident nommé, sans trace d'exception), secret erroné (`06`, `502 agence-non-autorisee`, rien n'est réservé). `ClientHotelTest` démontre en plus le délai dépassé : le faux hôtel attend 1,6 s, le client abandonne à 400 ms et classe l'échec en `DELAI_LECTURE`, et non en `INJOIGNABLE`.

---

## A6 — Plusieurs hôtels : composer et survivre aux défaillances

**Réalisé.** `ServiceAgence.rechercher` interroge tous les hôtels configurés **en parallèle**, chacun dans sa tâche (`CompletableFuture` sur un `ExecutorService` dédié). Il rassemble deux listes, les offres et les incidents, puis décide.

**Choix et justification.**
1. **Configurable sans recompiler.** Les hôtels se déclarent dans `agence.hotels[i].id/url/secret`, en propriétés ou en arguments. L'identifiant configuré sert de préfixe aux identifiants publiés.
2. **Le `try/catch` est par hôtel, pas autour de la boucle.** Un hôtel en échec devient un `Incident(fournisseur, cause, detail)` et n'emporte pas les autres.
3. **Parallèle plutôt que séquentiel.** Séquentiellement, la recherche durerait la *somme* des délais (avec 3 hôtels à 1 s + 2 s : jusqu'à 9 s). En parallèle, elle dure le délai du plus lent, soit environ 3 s au pire par page. C'est aussi ce qui permet de régler le délai du comparateur (5 s).
4. **Pagination.** L'agence lit toutes les pages utiles de chaque hôtel avant d'agréger et de trier : une offre moins chère en page 2 serait sinon mal classée. Le nombre de pages est borné (`pages-max`) pour borner la durée.
5. **Décision finale.** Au moins une réponse exploitable donne `200` avec les offres et les incidents. **Un `200` avec `elements: []` est un succès** : l'hôtel a répondu « rien ». Sans aucune réponse exploitable : `504` si tous les échecs sont des délais, `502` sinon. Ces deux codes disent que le problème est en amont, alors qu'un `500` accuserait l'agence.
6. **Générateur de pannes.** L'hôtel vérifié n'offrait pas `hotel.latence-ms` ni `hotel.panne-500`. J'ai ajouté le filtre `InjectionPannes`, inactif par défaut, qui ne modifie ni le métier ni les contrôleurs de l'hôtel. La latence est simulée côté *serveur*, ce qui est délibéré : la règle « pas de `Thread.sleep` » vise un client qui attendrait un serveur.

**Preuve.** Voir [releves/A6](../releves/A6/README.md) :
- `01` : avec un hôtel normal, un second normal et un lent, la réponse arrive en environ 2 s et non 5 s, avec les offres des deux hôtels debout et l'incident `antigone / DELAI_LECTURE` ;
- `02` : un `500` et un hôtel arrêté, imputés chacun à leur fournisseur ;
- `03` : `502` quand aucun hôtel n'est exploitable ;
- `04` : `504` quand tous sont trop lents.

Les tests `ServiceAgenceTest` vérifient la même règle sans réseau.

---

## A7 — L'API de l'agence et le comparateur

**Réalisé.** L'agence publie `GET /offres`, `GET /offres/{id}`, `GET /offres/{id}/photo` (relais), `POST /reservations`, `GET`/`PATCH`/`DELETE /reservations/{ref}`. La matrice complète figure dans [A1_CONCEPTION_AGENCE.md](A1_CONCEPTION_AGENCE.md). Le comparateur est un quatrième processus, sans serveur web, avec une CLI.

**Choix et justification.**
- **Identifiants composites** `hotel:local` (`peyrou:7`, `peyrou:R-…`). Deux hôtels emploient les mêmes identifiants locaux. Le préfixe rend l'identifiant unique dans l'agence **et** désigne l'hôtel à qui transmettre la demande, ce qui évite à l'agence de stocker une table de correspondance.
- **Marge.** `Marge.appliquer` calcule `prix × (1 + taux)` en `BigDecimal`, arrondi au centime `HALF_UP`, sur chaque montant reçu. `double` est exclu, car 0,1 n'a pas de représentation binaire exacte. Le prix de l'hôtel ne figure dans **aucune** représentation de l'agence.
- **URI de l'agence partout.** `Location`, `liens.self`, `liens.offre` et `liens.photo` pointent vers l'agence. La photo est relayée, et le comparateur ignore l'adresse des hôtels.
- **Statuts.** Les refus de l'hôtel sont conservés (`409`, `412`, `422`) ; ses défaillances sont traduites (`502`/`504`). Un `403` devient `404` avec un détail neutre, pour ne pas révéler qu'une réservation existe chez une autre agence.
- **Idempotence de bout en bout.** Le comparateur choisit la clé (`IntentionsReservation`) : même intention, même clé ; nouvelle intention, nouvelle clé. L'agence la transmet sans la modifier et y ajoute son `Authorization`. L'hôtel la mémorise et la persiste. L'agence, sans état, n'a rien à mémoriser.
- **Le comparateur survit à une agence absente** comme l'agence survit à un hôtel absent. Même mécanisme : appels parallèles, `try/catch` par agence, incidents nommés. Il remonte aussi les incidents d'hôtels signalés par chaque agence.

**Diagramme de séquence d'une réservation avec réponse perdue :**

```mermaid
sequenceDiagram
  participant U as Utilisateur (CLI)
  participant C as Comparateur
  participant A as Agence atlas
  participant H as Hôtel peyrou
  U->>C: 3 (réserver l'offre n°1)
  C->>C: clé K = UUID (nouvelle intention)
  C->>A: POST /reservations, Idempotency-Key: K
  A->>H: POST /reservations, Idempotency-Key: K, Authorization: Bearer …
  H-->>A: 201, Location, ETag "1"
  A--xC: (réponse perdue, ou délai dépassé)
  C-->>U: « la réservation a pu être faite ou non, choisissez 4 »
  U->>C: 4 (réessayer)
  C->>A: POST /reservations, Idempotency-Key: K (même clé)
  A->>H: POST …, Idempotency-Key: K
  H-->>A: 200, Idempotent-Replay: true (même référence)
  A-->>C: 200, Idempotent-Replay: true, Location agence
  C-->>U: « AUCUNE nouvelle réservation n'a été créée », référence atlas:peyrou:R-…
```

**Preuve.** Voir [releves/A7](../releves/A7/README.md) :
- `01`/`02` : la même chambre `saint-roch:7` coûte 264 € chez atlas et 300 € chez zenith, pour 240 € chez l'hôtel ;
- `05`/`06` : `201` puis `200` + `Idempotent-Replay`, même référence ;
- `08` : `404` neutre ;
- `09`/`10` : `200` puis `412` ;
- `11`/`12` : `204` deux fois.

La trace CLI [A8.2/parcours-cli.txt](../releves/A8.2/parcours-cli.txt) montre deux hôtels, deux agences et une agence absente (« fantome ») : les résultats des autres restent affichés.

---

## A8.2 — La CLI et les tests

**Réalisé.** `console/Console` propose un vrai dialogue :
- rechercher, consulter (avec les prix de la même chambre chez les autres agences) ;
- réserver, réessayer la dernière demande, retrouver (par numéro de session ou par référence complète, par exemple après un redémarrage) ;
- modifier le nombre de personnes (lecture de l'`ETag` puis `If-Match`), annuler (avec confirmation) ;
- quitter.

`Saisie` valide chaque champ : dates ISO ou `JJ/MM/AAAA`, entiers bornés, une ligne vide pour revenir au menu, et la fin d'entrée pour un arrêt propre.

**Choix et justification.**
- La console **ne construit aucune URL et ne connaît aucun code de statut**. Elle n'importe ni Spring ni `client/`, et reçoit des résultats, des `Refus` (affichés « REFUS (offre deja prise) : … ») ou des `Indisponibilite` (affichées « INDISPONIBLE (…) »). La distinction métier/défaillance reste donc visible jusqu'à l'utilisateur.
- **Réessai sûr.** Après une réponse perdue, la CLI propose `4`, qui renvoie la même intention avec la même clé. Une nouvelle intention (autre offre, autres personnes, autre nom) reçoit une nouvelle clé.
- **Arrêt propre.** `0` ou `Ctrl+D` termine la boucle. `main` ferme ensuite le contexte Spring (`SpringApplication.exit`), qui arrête les fils d'appel. Il n'y a pas de `System.exit` dans un bean.
- **Tests sans réseau ni base**, avec des fournisseurs factices :
  - agence : 19 tests métier (marge et arrondi, tri, identifiant composite, pannes partielles, 502/504, liste vide comme succès, clé transmise, rejeu, hôtel inconnu) et 8 tests de transport sur de faux serveurs HTTP locaux ;
  - comparateur : 9 tests métier et 7 tests de la console, avec une saisie scriptée (parcours complet, réponse perdue puis rejeu sans doublon, refus affiché, agence absente, saisies invalides).

**Preuve.**
- `mvn clean verify` passe sur les trois projets : hôtel 10 tests, agence 27, comparateur 16.
- [parcours-cli.txt](../releves/A8.2/parcours-cli.txt) : parcours réel en processus séparés, avec recherche partielle, consultation, réservation, rejeu sans doublon, lecture, modification, annulation et sortie.

---

## Synthèse et regard critique (contribution)

**Ce qui fonctionne.** Trois niveaux en processus séparés ; un résultat partiel utile avec incidents nommés ; les codes `502`/`504` pour l'amont ; la marge par agence ; l'idempotence du comparateur jusqu'à l'hôtel ; la persistance chez l'hôtel, que l'agence relit après redémarrage (`200`, même `ETag`, rejeu reconnu).

**Limites et améliorations.**
- Le comparateur ne s'authentifie pas auprès de l'agence. Il faudrait un secret par client.
- Le prix publié d'une réservation est recalculé avec la marge **courante** : si la marge change, la relecture d'une ancienne réservation change de prix. Il faudrait conserver le prix agence (dépôt de l'agence, ou champ chez l'hôtel).
- Les appels ne sont pas rejoués automatiquement : un rejeu sans intervention, par exemple sur une connexion refusée, serait sûr grâce à la clé. Il n'y a pas non plus de disjoncteur pour ne plus interroger pendant un moment un hôtel qui vient d'échouer.
- La pagination n'est pas réexposée par l'agence, et le cache conditionnel (`If-None-Match`) n'est pas exploité entre agence et hôtels.
- Une liste d'hôtels passée en ligne de commande remplace celle du fichier, ce qui est le comportement de Spring Boot pour les listes. Il faut donc la donner en entier.

## Usage de l'IA (partie de Mohamed, à compléter honnêtement)

> À rédiger par Mohamed avec ses mots. Éléments factuels :
> - Outil : Claude (Anthropic), dans l'application Claude, le 29 novembre 2026.
> - Ce que Claude a produit : le code des projets `agence` et `comparateur` (métier, clients REST, API, gestion d'erreurs, CLI, tests), le filtre `InjectionPannes` et la correction d'encodage côté hôtel, les scripts `scripts/demo.sh` et `scripts/releves-agence.sh`, les relevés A4/A6/A7/A8.2, et les brouillons de [A1_CONCEPTION_AGENCE.md](A1_CONCEPTION_AGENCE.md) et de ce compte-rendu.
> - Vérifications faites par Claude : `mvn clean verify` sur les trois projets, chaîne réelle en processus séparés, relevés rejoués sur bases neuves.
> - **À faire par Mohamed et à déclarer** : relire chaque classe, savoir expliquer chaque choix (en particulier la traduction refus/défaillance, la règle 502/504, l'idempotence de bout en bout), rejouer les scripts sur sa machine, adapter ce qui ne lui convient pas, et indiquer ce qui est de lui.
