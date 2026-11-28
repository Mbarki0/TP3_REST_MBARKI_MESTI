# HAI704I - TP3 - Services web REST

Ce dossier est l'espace de travail du binôme pour le TP3.

## État actuel

- Répartition du binôme adoptée.
- Conception A1 de l'hôtel rédigée et en attente de validation commune.
- Relevés `curl` A0 obtenus et classés le 23 novembre 2026.
- Manipulation Postman A0 restant à reproduire par les deux étudiants.
- Les formats du contrat HTTP hôtel–agence sont soumis à la validation du binôme.
- A2 vérifiée sur le service hôtel en mémoire : liste filtrée, détail et image JPEG.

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
- Usage de l'IA à déclarer : Codex a aidé à rédiger la conception A1 côté hôtel
  et à réaliser le projet Maven, le catalogue, ses tests et l'API de lecture.
  Le compte-rendu final précisera les adaptations et les vérifications faites
  par le binôme.
