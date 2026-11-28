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

A2 reste en cours. Les routes HTTP, la représentation JSON et la photo seront
vérifiables après le raccordement du contrôleur au catalogue et la validation
du contrat hôtel–agence.
