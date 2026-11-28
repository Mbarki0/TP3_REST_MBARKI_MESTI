# Service hôtel — HAI704I TP3

Ce projet Maven correspond au processus hôtel. Le catalogue est modélisé en
Java dans le paquetage `domaine`. Il sépare les critères de recherche et les
données d'une offre. La recherche couvre déjà la ville et la capacité. Les
dates valides servent à calculer le prix total. Le filtrage par disponibilité
dépendra des réservations de l'étape A5.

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
couvrent les erreurs de lecture. Les refus de création de réservation seront
vérifiés avec l'étape A5.
