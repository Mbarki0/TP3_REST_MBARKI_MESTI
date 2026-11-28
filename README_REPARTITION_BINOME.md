# HAI704I - TP3 REST - Organisation du binôme

Ce document sert d'accord de travail avant le début de l'implémentation du TP3.
Il doit être relu, complété et validé par les deux étudiants.

## 1. Membres du binôme

| Rôle dans ce document | Nom et prénom | Numéro étudiant | Parcours |
|---|---|---|---|
| Étudiant 1 | Mohammed Mbarki | À compléter | À compléter |
| Étudiant 2 | Mohamed MESTI | À compléter | À compléter |

Les deux étudiants restent responsables de l'ensemble du rendu, même si chaque lot possède un responsable principal.

## 2. Principe de répartition retenu

Nous ne découpons pas le TP en deux blocs successifs du type « A0 à A4 » et « A5 à A8 ».
Un tel découpage couperait le contrat hôtel-agence au milieu, concentrerait les réservations et la persistance sur une seule personne et retarderait l'intégration.

La répartition est faite par composants cohérents :

- Mohammed est responsable principal du service hôtel et du cycle de vie d'une réservation.
- L'étudiant 2 est responsable principal de la consommation et de la composition des services : agence, comparateur et CLI.
- A1, l'intégration, la vérification finale et les décisions qui traversent plusieurs projets sont communes.

« Responsable principal » signifie : concevoir le détail, implémenter, tester, documenter et expliquer le lot. Cela ne signifie pas travailler sans revue de l'autre étudiant.

## 3. Répartition détaillée

### 3.1 Travail commun obligatoire

Les éléments suivants sont réalisés et validés ensemble :

- lecture du sujet, des annexes et du barème ;
- A1 : ressources, URI, méthodes, sûreté, idempotence, statuts, représentations et relations ;
- matrice commune des statuts HTTP et des en-têtes ;
- formats JSON échangés entre hôtel, agence et comparateur ;
- convention des identifiants d'offre et de réservation ;
- configuration des ports, adresses, marges, délais et secrets fictifs ;
- propagation de la clé d'idempotence du comparateur jusqu'à l'hôtel ;
- stratégie de défaillance partielle ;
- intégrations intermédiaires et chaîne de bout en bout ;
- revue croisée du code ;
- répétition de la démonstration finale ;
- vérification de la cohérence entre code, compte-rendu, README, relevés HTTP et vidéo ;
- déclaration honnête de l'utilisation de Codex et de Claude.

La conception A1 doit être écrite et acceptée par les deux étudiants avant de figer les contrôleurs ou les clients HTTP.

### 3.2 Mohammed - lot Hôtel, HTTP et persistance

Mohammed est responsable principal des éléments suivants :

#### A2 - API de lecture de l'hôtel

- projet Spring Boot `hotel` ;
- collection d'offres filtrable et placée dans une enveloppe ;
- consultation d'une offre et gestion du 404 ;
- séparation représentation / domaine / persistance ;
- sous-ressource photo ;
- `Content-Type`, `Content-Length`, `ETag` et lien depuis l'offre ;
- démonstration du 406 lorsque le client n'accepte que du JSON.

#### A3 - Sémantique HTTP des erreurs

- `@RestControllerAdvice` ;
- `ProblemDetail` et `application/problem+json` ;
- distinction entre corps illisible et demande sémantiquement invalide ;
- situations réelles produisant 400, 404, 405, 409, 415 et 422 ;
- en-tête `Allow` sur le 405 ;
- relevés `curl` A3.

#### A5 - Réservations

- création avec 201 et `Location` ;
- consultation de l'URI annoncée ;
- authentification de l'agence et en-tête HTTP exigé ;
- distinction entre offre inexistante et offre déjà prise ;
- stockage et rejeu de la clé d'idempotence ;
- même réservation rendue sans doublon lors du rejeu ;
- `ETag`, `If-Match` et refus d'une modification périmée ;
- annulation à effet idempotent ;
- relevés `curl` A5.

#### A8.1 - Persistance

- interface de dépôt ;
- première réalisation en mémoire pour la mise au point ;
- seconde réalisation Spring Data JPA/H2 ;
- aucune entité JPA exposée par les contrôleurs ;
- persistance des réservations après redémarrage ;
- tests métier du service hôtel, sans réseau ni base.

#### Documentation associée

- rédaction initiale des sections A2, A3, A5 et A8.1 du compte-rendu ;
- explication de la frontière représentation / domaine / entité ;
- relevés HTTP de l'hôtel ;
- procédure de remise à zéro de H2 et configuration du service hôtel dans le README final.

### 3.3 Étudiant 2 - lot Agence, comparateur et CLI

L'étudiant 2 est responsable principal des éléments suivants :

#### A0 - Observation du protocole

- appels IGN avec `curl -i` et `curl -v` ;
- erreur due à l'absence de `q` ;
- `ETag`, `If-None-Match` et 304 ;
- appels GitHub et observation des en-têtes de cache et de limitation ;
- appels GET, POST, PUT, PATCH et DELETE sur httpbingo ;
- production volontaire de 409, 422 et 503 ;
- au moins trois appels reproduits dans Postman ;
- classement des relevés A0.

Mohammed relit les relevés et doit être capable de les expliquer.

#### A4 - Client REST explicite

- projet Spring Boot `agence` ;
- `RestClient` injecté par constructeur ;
- lecture des statuts et des en-têtes ;
- séparation entre transport HTTP et métier ;
- délais explicites ;
- distinction entre refus métier, hôtel lent, hôtel injoignable et réponse 500 ;
- absence de `Thread.sleep`, d'adresse statique modifiable et de `System.exit` dans les beans.

#### A6 - Composition de plusieurs hôtels

- liste configurable des hôtels ;
- interrogation de plusieurs fournisseurs ;
- résultat partiel contenant offres et incidents nommés ;
- traitement distinct d'un hôtel lent, arrêté ou répondant 500 ;
- réponse honnête lorsque tous les fournisseurs échouent.

#### A7 - API de l'agence et comparateur

- publication de l'API REST de l'agence ;
- application de la marge sans fuite du prix de base ;
- identifiants d'offre non ambigus entre hôtels ;
- projet `comparateur` ;
- interrogation de plusieurs agences et tri des offres ;
- deux agences avec des marges différentes ;
- maintien d'un résultat partiel lorsqu'une agence est absente.

#### A8.2 - CLI et parcours utilisateur

- CLI interactive ;
- recherche et consultation d'offres ;
- choix d'une offre ;
- réservation et récupération d'une réservation ;
- aucune URL ni aucun statut HTTP connu par la console ;
- arrêt propre ;
- tests métier de l'agence et du comparateur sans réseau ;
- préparation du scénario de démonstration de bout en bout.

#### Documentation associée

- rédaction initiale des sections A0, A4, A6, A7 et A8.2 du compte-rendu ;
- rédaction initiale du README d'exploitation : compilation, ports, ordre de lancement et CLI ;
- préparation du scénario et de la checklist de la vidéo.

## 4. Équilibre de la charge

Le lot de Mohammed concentre la profondeur HTTP du service hôtel : erreurs, authentification, idempotence, concurrence et persistance.

Le lot de l'étudiant 2 concentre le raisonnement distribué : client REST, délais, pannes partielles, composition, plusieurs agences et interaction CLI.

L'équilibre ne se mesure pas au nombre d'étapes. A5 représente à lui seul plusieurs responsabilités importantes, tandis que A4, A6 et A7 exigent plusieurs processus et beaucoup d'intégration.

Si un lot prend un retard significatif, le binôme redistribue des tâches précises sans changer la propriété générale des composants.

## 5. Contrat commun à figer avant l'implémentation

Le binôme doit produire un document de contrat partagé contenant au minimum :

- URI des collections, ressources et sous-ressources ;
- méthodes HTTP ;
- paramètres de recherche ;
- représentations JSON avec exemples ;
- statuts de succès et d'échec ;
- en-têtes `Location`, `ETag`, `If-Match`, `If-None-Match`, `Idempotency-Key`, `WWW-Authenticate` et `Allow` ;
- format des `ProblemDetail` ;
- format d'un résultat partiel et d'un incident fournisseur ;
- format des identifiants composites ;
- propriétés de configuration et valeurs de démonstration ;
- délais du client HTTP ;
- règles de propagation du secret et de la clé d'idempotence.

Une modification de ce contrat doit être discutée avant d'être fusionnée, car elle peut casser le travail de l'autre étudiant.

## 6. Jalons d'intégration

| Jalon | Résultat vérifiable | Responsables |
|---|---|---|
| J0 | Identités, dépôt Git, règles de travail et A1 validés | Les deux |
| J1 | Hôtel : lecture des offres, photo et erreurs | Mohammed, revue étudiant 2 |
| J2 | Agence : consommation réelle d'un hôtel avec délais | Étudiant 2, revue Mohammed |
| J3 | Réservation de bout en bout avec secret et clé d'idempotence | Les deux |
| J4 | Trois hôtels, incidents partiels, deux agences et comparateur | Les deux |
| J5 | JPA/H2, persistance, CLI interactive et tests | Les deux |
| J6 | Rapport, README, relevés, vidéo et archive vérifiés | Les deux |

Il ne faut pas attendre que chaque étudiant ait terminé tout son lot avant la première intégration.

## 7. Organisation Git proposée

- Une branche principale toujours compilable.
- Des branches courtes par fonctionnalité, par exemple :
  - `hotel/offres-photo` ;
  - `hotel/problem-details` ;
  - `hotel/reservations-idempotence` ;
  - `agence/client-rest` ;
  - `agence/defaillances-partielles` ;
  - `comparateur/agregation` ;
  - `cli/parcours-utilisateur` ;
  - `docs/rapport-readme`.
- Aucun gros dépôt unique à la fin de la semaine.
- Chaque fusion doit inclure :
  - une construction Maven réussie ;
  - les tests concernés ;
  - les commandes de vérification ;
  - une revue de l'autre étudiant lorsque le contrat HTTP change.
- Les commits doivent décrire une fonctionnalité ou une correction précise.

## 8. Utilisation de Codex et Claude

L'utilisation des deux assistants est autorisée par le sujet, mais elle doit être déclarée et contrôlée.

### Règles communes

- Mohammed utilise principalement Codex ; l'étudiant 2 utilise principalement Claude.
- Aucun code engendré n'est accepté sans lecture, adaptation et test par son responsable.
- Chaque étudiant doit pouvoir expliquer le code qu'il propose.
- Une proposition d'assistant qui modifie le contrat HTTP doit être validée par les deux étudiants.
- Les assistants ne décident pas seuls de l'architecture A1.
- Une réponse techniquement fonctionnelle mais contraire au sujet doit être rejetée.
- Les deux étudiants effectuent une revue croisée afin d'éviter deux solutions incompatibles produites séparément.
- Aucun secret réel, donnée de paiement réelle ou information personnelle inutile ne doit être envoyé aux assistants ou placé dans le dépôt.

### Journal minimal d'utilisation de l'IA

Chaque étudiant conserve un tableau de ce type pour préparer la section IA du rapport :

| Date | Outil | Tâche demandée | Influence réelle | Vérification et adaptation | Auteur final |
|---|---|---|---|---|---|
| À compléter | Codex ou Claude | Exemple : comprendre une erreur de délai | À compléter | Test, documentation ou revue utilisée | À compléter |

Il n'est pas demandé de remettre l'historique complet des conversations. Le tableau sert à produire une déclaration honnête et précise.

### Revue croisée liée aux assistants

- Le code hôtel proposé avec Codex est relu par l'étudiant 2.
- Le code agence/comparateur proposé avec Claude est relu par Mohammed.
- Toute incohérence est tranchée à partir du sujet, de l'annexe et du contrat commun, pas selon l'autorité supposée d'un assistant.

## 9. Répartition des livrables

### Compte-rendu

- Chaque responsable rédige d'abord les sections correspondant à son lot.
- A1, la synthèse, le regard critique et la section IA sont relus et validés ensemble.
- Chaque décision doit être justifiée et reliée à une validation réelle.
- Aucun étudiant ne livre une section qu'il ne comprend pas.

### README final en PDF

- L'étudiant 2 prépare la première version des commandes, ports, ordre de lancement et utilisation de la CLI.
- Mohammed complète la configuration de l'hôtel, JPA/H2 et la remise à zéro de la base.
- Les deux étudiants rejouent ensuite le README sur une construction propre.

### Relevés HTTP

- A0 : étudiant 2 ;
- A3 et A5 : Mohammed ;
- classement, annotation et contrôle final : les deux.

### Vidéo

- Le scénario est écrit ensemble.
- L'étudiant 2 conduit le parcours interactif dans la CLI.
- Mohammed prépare les états hôtel nécessaires : secret erroné, rejeu, panne partielle et redémarrage avec persistance.
- Les deux vérifient que les exigences du sujet sont visibles à l'écran.

### Archive finale

Un étudiant est désigné responsable de la fabrication de l'archive, mais l'autre doit vérifier son contenu avant dépôt.

Responsable de l'archive : **à décider**.

## 10. Définition commune de « terminé »

Une tâche n'est terminée que si :

- le code compile en ligne de commande avec Maven ;
- les tests concernés passent ;
- le comportement a été observé par un appel réel lorsque HTTP est concerné ;
- les statuts et en-têtes sont conformes au contrat ;
- la configuration n'est pas écrite en dur ;
- aucun secret réel n'est présent ;
- le responsable sait expliquer le chemin complet de l'appel ;
- les informations nécessaires au rapport et au README sont conservées ;
- l'autre étudiant peut récupérer la branche et reproduire le résultat.

## 11. Risques à surveiller

- commencer le code avant d'avoir terminé A1 ;
- laisser les deux assistants inventer deux contrats incompatibles ;
- intégrer trop tard ;
- partager des classes Java entre les projets au lieu de communiquer par HTTP ;
- coder les URL, ports, marges, délais ou secrets en dur ;
- confondre entité JPA, domaine et représentation HTTP ;
- masquer les statuts et en-têtes dans le client REST ;
- oublier les relevés A0, A3 ou A5 ;
- réaliser la vidéo après avoir démonté l'environnement de démonstration ;
- produire un rapport qui ne correspond plus au code final ;
- laisser un seul étudiant capable d'expliquer le système complet.

## 12. Points à compléter avant le premier développement

- [ ] Nom, numéro étudiant et parcours de l'étudiant 2.
- [ ] Numéro étudiant et parcours de Mohammed.
- [ ] Date limite et espace Moodle correspondant au parcours.
- [ ] URL du dépôt Git partagé.
- [ ] Noms définitifs des projets et des paquetages.
- [ ] Ports de démonstration.
- [ ] Propriétés de configuration.
- [ ] Tableau A1 complet et approuvé.
- [ ] Responsable de l'archive finale.
- [ ] Calendrier des jalons J0 à J6.

## 13. Accord du binôme

En validant ce document, nous acceptons :

- la répartition par composants ;
- la responsabilité commune de la conception et du rendu ;
- les revues croisées ;
- les intégrations régulières ;
- la déclaration transparente de l'utilisation de Codex et Claude ;
- l'obligation pour chacun de comprendre et de pouvoir défendre le travail final.

| Étudiant | Accord | Date |
|---|---|---|
| Mohammed Mbarki | Confirmé | 23 novembre 2026 |
| Étudiant 2 | À confirmer | À compléter |
