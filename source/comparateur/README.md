# Comparateur (CLI)

Le comparateur est une application **non web** avec une console interactive. Il interroge plusieurs agences, agrège et classe leurs offres par prix du séjour, et permet de réserver, retrouver, modifier et annuler. Il ne dépend d'aucun autre projet et ne connaît pas les hôtels en tant que services.

## Organisation

```text
src/main/java/fr/umontpellier/hai704i/comparateur/
|-- ComparateurApplication.java   ferme le contexte proprement quand la console rend la main
|-- domaine/       SANS Spring : Comparateur (agrégation, tri, agences absentes),
|                  IntentionsReservation (choix de la clé d'idempotence),
|                  ReferenceComparateur, Modele, Echecs, Agence (port)
|-- client/        ClientAgence (RestClient) + dto/ : URI, statuts, en-têtes
|-- console/       Console, Saisie (validation), LanceurConsole (stdin/stdout)
`-- configuration/ ConfigurationComparateur (comparateur.*)
```

La **console ne construit aucune URL et ne connaît aucun code de statut**. Elle appelle `Comparateur` et reçoit des résultats, des `Refus` (l'agence a répondu non, avec sa raison) ou des `Indisponibilite` (pas de décision).

## Construire et lancer

À faire après le démarrage des hôtels puis des agences, dans un terminal à part :

```bash
cd source/comparateur
mvn clean verify                 # 16 tests, produit target/comparateur.jar
java -jar target/comparateur.jar
```

| Propriété | Défaut | Rôle |
|---|---|---|
| `comparateur.agences[i].id` / `.url` | atlas → 8201, zenith → 8202 | Agences interrogées. Une liste passée en ligne de commande remplace celle du fichier. |
| `comparateur.delais.connexion` / `.lecture` | `1s` / `5s` | La lecture doit dépasser la durée maximale d'une recherche d'agence (environ 3 s) |
| `comparateur.console.active` | `true` | `false` : démarrage sans console |

## Utiliser la CLI

```text
1. Rechercher des offres
2. Consulter une offre de la dernière recherche
3. Réserver une offre de la dernière recherche
4. Réessayer la dernière réservation (même intention, même clé)
5. Retrouver une réservation
6. Modifier le nombre de personnes d'une réservation
7. Annuler une réservation
0. Quitter
```

Conventions de saisie :
- les dates s'écrivent `AAAA-MM-JJ` ou `JJ/MM/AAAA` et sont obligatoires, puisque le classement se fait par prix du séjour ;
- une valeur invalide est redemandée ;
- une ligne vide sur un champ obligatoire ramène au menu ;
- les crochets indiquent la valeur par défaut, par exemple `Personnes [2]`.

Un parcours type :
1. Choisir `1`, saisir une ville, les dates et le nombre de personnes. La liste est numérotée, avec agence, offre, hôtel, prix par nuit et prix du séjour, puis un « Résultat PARTIEL » qui nomme ce qui n'a pas répondu.
2. Choisir `2` puis un numéro pour consulter l'offre. Les prix de la même chambre chez les autres agences s'affichent.
3. Choisir `3`, un numéro, puis un nom et un prénom fictifs. La CLI affiche la référence `agence:hôtel:réf`, à noter.
4. Choisir `4` pour renvoyer la même demande avec la même clé. Résultat : « AUCUNE nouvelle réservation n'a été créée », avec la même référence.
5. Choisir `5` puis un numéro de la session, ou coller une référence complète, par exemple après un redémarrage.
6. Choisir `6` pour modifier le nombre de personnes. La CLI relit la réservation, puis présente sa version (`If-Match`).
7. Choisir `7` pour annuler, après confirmation.
8. Quitter avec `0`, ou `Ctrl+D` (`Ctrl+Z` puis Entrée sous Windows). Le contexte se ferme proprement.

Après une réponse perdue (délai dépassé, agence injoignable), la CLI l'indique et propose `4`. La même clé est renvoyée, et l'hôtel ne réserve pas deux fois.

## Tests

- `domaine/ComparateurTest` (sans réseau, agences factices) : même chambre à deux prix et tri, agence absente, incidents d'hôtels relayés, aucune agence disponible, clé transmise à la bonne agence, rejeu, référence complète, règle des clés (même intention → même clé).
- `console/ConsoleTest` : dialogue joué avec une saisie scriptée. Il couvre le parcours complet, le réessai après réponse perdue sans doublon, l'affichage d'un refus métier et d'une agence absente, les saisies invalides redemandées et la fin d'entrée propre. La démonstration, elle, est interactive.
