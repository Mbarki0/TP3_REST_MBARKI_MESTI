# HAI704I - TP3 - Services web REST

L'espace de travail de notre groupe binôme (Mohammed M'BARKI && Mohamed MESTI) pour le TP3.

## État actuel

- Répartition du binôme adoptée.
- Conception A1 de l'hôtel rédigée et en attente de validation commune.
- Relevés `curl` A0 obtenus et classés le 23 novembre 2026.
- Manipulation Postman A0 restant à reproduire par les deux étudiants.
- Les formats du contrat HTTP hôtel–agence sont soumis à la validation du binôme.
- A2 vérifiée sur le service hôtel en mémoire : liste filtrée, détail et image JPEG.
- A3 vérifiée : six statuts minimum, `Allow` sur le `405` et réponses
  `application/problem+json`.
- A5 côté hôtel vérifiée en mémoire : création, rejeu, modification
  conditionnelle et annulation. Propagation de la clé à vérifier en intégration.
- A8.1 : dépôt JPA/H2 en fichier par défaut. Réservation, version et rejeu
  retrouvés après redémarrage. Le profil `memoire` sert aux essais isolés.

## Organisation initiale

```text
HAI704I_TP3_REST/
|-- README.md
|-- docs/
|   |-- A0_ANALYSE_HTTP.md
|   `-- A1_CONCEPTION_HOTEL.md
|-- postman/
|-- releves/
|   `-- A0/
`-- source/
    `-- hotel/
```

Le document détaillé de répartition se trouve dans `README_REPARTITION_BINOME.md`.
Le dossier `releves/A0/` contient les captures brutes locales. Avant de partager un
relevé, masquer les adresses IP de connexion qui figurent dans certaines réponses
et traces, en conservant la méthode, le statut, les en-têtes utiles et le corps
pertinent.

## Règle de progression

Chaque étape doit fournir :

1. un résultat observable ;
2. les commandes permettant de le reproduire ;
3. une explication compréhensible par les deux étudiants ;
4. les preuves à conserver pour le compte-rendu et la vidéo.

## Notes pour le compte-rendu

- A1 : conserver la conception initiale de l'hôtel et consigner les décisions
  prises lors de la validation du contrat commun.
- A2 : le catalogue Java est isolé du transport. Les tests du métier vérifient
  les critères, la recherche et le prix du séjour. Les commandes et les
  résultats HTTP se trouvent dans le [README du service hôtel](source/hotel/README.md).
- A3 : le [dossier des relevés](releves/A3/README.md) explique les refus de
  lecture et de création, et les statuts correspondants.
- A5 : le [parcours de réservation](releves/A5/README.md) distingue le rejeu,
  la concurrence sur un créneau et la précondition de modification.
- A8.1 : le [parcours de persistance](releves/A8/README.md) expose la frontière
  du dépôt et la comparaison avant/après redémarrage.
- Usage de l'IA à déclarer : Codex a aidé à rédiger la conception A1 côté hôtel
  et à réaliser le projet Maven, le catalogue, les API de lecture et de
  réservation, le gestionnaire d'erreurs, le dépôt JPA et les tests. Le
  compte-rendu final précisera les adaptations et les vérifications faites
  par le binôme.
