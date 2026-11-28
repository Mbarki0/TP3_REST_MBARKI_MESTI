# Service hôtel — HAI704I TP3

Ce projet Maven correspond au processus hôtel. Le catalogue est modélisé en
Java dans le paquetage `domaine`. Il sépare les critères de recherche et les
données d'une offre. La recherche couvre la ville, la capacité et, lorsque les
dates sont indiquées, la disponibilité. Les dates servent aussi à calculer
le prix total du séjour.

## Compiler et vérifier le métier

Depuis ce dossier, avec un JDK 17 ou supérieur et Maven 3.9 ou supérieur :

```powershell
mvn clean verify
```

Les tests du catalogue s'exécutent sans serveur et sans base de données. Pour
lancer le JAR après la compilation :

```powershell
java -jar target/hotel.jar --server.port=8101
```

Vérification du 28 novembre 2026 avec Maven 3.9.16 et JDK 22.0.1, compilation
ciblant Java 17 : cinq tests réussis et démarrage du JAR confirmé avec
`--server.port=0` pour laisser le système choisir un port libre.

## Vérifier l'API de lecture (A2)

Le contrôleur traduit les requêtes HTTP en critères du catalogue et construit
des représentations JSON dans `api/vue`. La liste utilise l'enveloppe proposée
en A1 (`elements`, `page`, `taille`, `total`, `liens`). Le champ `prixTotal`
est présent lorsque la recherche comporte une période. Le lien `photo` désigne
une sous-ressource binaire. Les illustrations JPEG de démonstration sont
générées au démarrage. Leur `ETag` correspond au SHA-256 des octets servis.

Dans un deuxième terminal PowerShell, une fois le service lancé sur 8101 :

```powershell
curl.exe -i "http://localhost:8101/api/v1/offres?ville=Montpellier&arrivee=2026-12-01&depart=2026-12-03&personnes=2"
curl.exe -i "http://localhost:8101/api/v1/offres?ville=Nantes"
curl.exe -i "http://localhost:8101/api/v1/offres/7"
curl.exe -i "http://localhost:8101/api/v1/offres/999"
curl.exe -D - -o photo.jpg "http://localhost:8101/api/v1/offres/7/photo"
curl.exe -i -H "Accept: application/json" "http://localhost:8101/api/v1/offres/7/photo"
```

Résultats observés le 28 novembre 2026 :

| Vérification | Résultat |
|---|---|
| Recherche pour deux personnes et deux nuits | `200`, offre 7, prix total `"240.00"` |
| Ville sans offre | `200` avec `elements: []` |
| Deuxième page avec `taille=1` | `200`, offre 7 et total de deux offres |
| Détail d'une offre connue, puis inconnue | `200`, puis `404` |
| Lien photo suivi | `200`, `image/jpeg`, 10 174 octets dans ce relevé. La longueur et l'empreinte concordent avec les en-têtes. |
| Photo inconnue, puis demande de la photo 7 en JSON | `404`, puis `406` |
| Date illisible, puis couple de dates incomplet | `400`, puis `422` |

Les propriétés `hotel.id`, `hotel.nom`, `hotel.ville` et `hotel.etoiles`
peuvent être surchargées au lancement. Par exemple, ajouter
`--hotel.id=comedie --server.port=8102` pour distinguer une deuxième instance.
La spécification commune de l'interface hôtel–agence reste à valider avec le
binôme.

## Vérifier les erreurs (A3)

`GestionErreurs` centralise la traduction des erreurs en
`application/problem+json`. Les [commandes et les réponses relevées](../../releves/A3/README.md)
couvrent les erreurs de lecture et les refus de création de réservation.

## Réserver et annuler (A5)

L'hôtel expose `POST /api/v1/reservations` puis `GET`, `PATCH` et `DELETE`
sur l'URI annoncée par `Location`. Chaque appel fournit le secret configuré
dans l'en-tête `Authorization: Bearer …`. Pour les essais, les identifiants
fictifs sont `demo-atlas` et `demo-zenith`. Les variables `SECRET_ATLAS` et
`SECRET_ZENITH` permettent de les surcharger au lancement.

Le `POST` attend `Idempotency-Key`. Le `PATCH` attend `If-Match` avec la
version lue. Les dates sont fixes après création. Une réservation annulée
reste lisible et libère le créneau. Le [parcours curl A5](../../releves/A5/README.md)
explique les choix et renvoie aux réponses brutes.

Les règles de réservation vivent dans `ServiceReservations`. Celui-ci
dépend de l'interface `DepotReservations`.

## Conserver les réservations (A8.1)

Par défaut, le service utilise Spring Data JPA et H2 en mode fichier. La
version vérifiée utilise Spring Data JPA 4.1.1, Hibernate 7.4.5.Final et
H2 2.4.240, avec Maven 3.9.16 et JDK 22.0.1 (cible Java 17). La
commande de lancement habituelle ouvre `jdbc:h2:file:./donnees/peyrou`. Le
fichier `.mv.db` se trouve sous `donnees/`, relativement au dossier de lancement.
Chaque valeur de `hotel.id` donne un fichier différent. Pour retrouver les
réservations après arrêt, relancer avec le même identifiant depuis le même
dossier. Pour un essai vierge, choisir un nouvel identifiant.

Le profil `memoire` sélectionne l'ancienne réalisation du dépôt et désactive
la source de données. Pour l'activer :

```powershell
java -jar target/hotel.jar --spring.profiles.active=memoire
```

Le [parcours A8.1](../../releves/A8/README.md) détaille la procédure de
redémarrage et les vérifications du rejeu.
