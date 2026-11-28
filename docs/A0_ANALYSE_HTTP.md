# A0 - Observer et comprendre HTTP avant de coder

Date des relevés : 23 novembre 2026.

## 1. État de l'étape

La partie `curl` est réalisée et les réponses brutes sont conservées dans `releves/A0/`.

La partie Postman doit encore être reproduite par les deux étudiants. Elle ne doit pas être remplacée par une simple capture préparée par une autre personne : chacun doit savoir retrouver la méthode, l'URI, les en-têtes, le statut et le corps.

## 2. Structure d'un échange HTTP

Une requête contient notamment :

- une méthode, par exemple `GET` ;
- une URI ;
- des en-têtes, par exemple `Accept` ou `If-None-Match` ;
- éventuellement un corps, surtout avec `POST`, `PUT` ou `PATCH`.

Une réponse contient :

- une ligne de statut, par exemple `HTTP/1.1 200 OK` ;
- des en-têtes, par exemple `Content-Type`, `Content-Length` et `ETag` ;
- une ligne vide ;
- éventuellement un corps.

Le statut ne décrit pas seulement un problème technique. Il résume ce que le serveur a compris et décidé à propos de la requête.

## 3. IGN Géoplateforme

### 3.1 Recherche correcte

Commande :

```powershell
curl.exe -i "https://data.geopf.fr/geocodage/search/?q=montpellier&limit=1"
```

Résultat observé :

- méthode : `GET` ;
- statut : `200 OK` ;
- `Content-Type: application/json; charset=utf-8` ;
- `Content-Length: 491` lors du relevé ;
- présence d'un `ETag` ;
- corps JSON contenant le résultat de géocodage.

Un `200` signifie que la requête a été comprise et traitée avec succès. La représentation reçue est du JSON, comme l'indique `Content-Type`.

### 3.2 Ce que `curl` envoie réellement

Commande de principe :

```powershell
curl.exe -v "https://data.geopf.fr/geocodage/search/?q=montpellier&limit=1"
```

Le relevé `02_recherche_verbose_trace.txt` montre notamment :

```text
GET /geocodage/search/?q=montpellier&limit=1 HTTP/1.1
Host: data.geopf.fr
User-Agent: curl/8.21.0
Accept: */*
```

`Accept: */*` signifie que le client accepte n'importe quel type de représentation. Cela sera important pour la photo de l'étape A2 : un client qui envoie seulement `Accept: application/json` ne déclare pas accepter une image.

### 3.3 Paramètre obligatoire absent

Commande :

```powershell
curl.exe -i "https://data.geopf.fr/geocodage/search/?limit=1"
```

Résultat observé :

```text
HTTP/1.1 400 Bad Request
```

Le corps indique :

```json
{"code":400,"message":"Failed parsing query","detail":["q: required param"]}
```

Ce corps est utile : il ne dit pas seulement « erreur », il indique au client que le paramètre `q` est obligatoire.

### 3.4 Requête conditionnelle

Après avoir relevé l'`ETag` de la première réponse, il est renvoyé exactement, y compris ses guillemets et son éventuel préfixe faible `W/` :

```powershell
curl.exe -i -H 'If-None-Match: W/"valeur-relevee"' `
  "https://data.geopf.fr/geocodage/search/?q=montpellier&limit=1"
```

Résultat observé :

```text
HTTP/1.1 304 Not Modified
```

La réponse ne possède pas de corps. Le serveur indique que la représentation déjà détenue par le client est encore valable. Le client peut donc réutiliser sa copie au lieu de télécharger une seconde fois les mêmes données.

L'`ETag` est une valeur opaque : le client ne doit pas essayer de lui donner un sens métier. Il doit simplement la conserver et la renvoyer telle quelle.

## 4. API GitHub

### 4.1 Dépôt Spring Boot

Commande :

```powershell
curl.exe -i `
  -H "Accept: application/vnd.github+json" `
  -H "X-GitHub-Api-Version: 2022-11-28" `
  "https://api.github.com/repos/spring-projects/spring-boot"
```

Résultat observé :

- `200 OK` ;
- `Cache-Control: public, max-age=60, s-maxage=60` ;
- présence d'un `ETag` ;
- présence des en-têtes `X-RateLimit-*` ;
- corps JSON décrivant le dépôt.

Interprétation :

- `Cache-Control` indique les règles de cache ;
- `ETag` permet une validation conditionnelle ;
- `X-RateLimit-Limit` indique le quota ;
- `X-RateLimit-Remaining` indique le nombre d'appels restant ;
- `X-RateLimit-Reset` indique quand le quota sera réinitialisé.

Le renvoi de l'`ETag` dans `If-None-Match` a produit `304 Not Modified` sans corps.

### 4.2 Dépôt inexistant

La demande d'un dépôt volontairement inexistant a produit :

```text
HTTP/1.1 404 Not Found
```

avec un corps JSON contenant notamment :

```json
{"message":"Not Found"}
```

Le `404` signifie que la ressource identifiée par l'URI n'a pas été trouvée. Ce même principe sera utilisé pour une offre ou une réservation inexistante dans notre application.

## 5. httpbingo

Les cinq méthodes ont été envoyées sur les points d'accès correspondants :

| Méthode envoyée | Point d'accès | Statut observé | Ce que renvoie httpbingo |
|---|---|---|---|
| `GET` | `/get` | `200` | la requête reçue |
| `POST` | `/post` | `200` | méthode, en-têtes et corps JSON |
| `PUT` | `/put` | `200` | méthode, en-têtes et corps JSON |
| `PATCH` | `/patch` | `200` | méthode, en-têtes et corps JSON |
| `DELETE` | `/delete` | `200` | la requête DELETE reçue |

Exemple : avec `POST`, `PUT` et `PATCH`, httpbingo a confirmé le corps :

```json
{"message":"TP3 REST"}
```

Les points d'accès de statut ont produit volontairement :

| URI | Statut |
|---|---|
| `/status/409` | `409 Conflict` |
| `/status/422` | `422 Unprocessable Entity` |
| `/status/503` | `503 Service Unavailable` |

Ces appels montrent qu'un statut peut être étudié indépendamment du corps. Dans notre API, en revanche, chaque statut devra correspondre à une situation concrète et les erreurs devront fournir un `ProblemDetail` utile.

## 6. Travail Postman à reproduire

Importer la collection :

```text
postman/HAI704I_TP3_A0.postman_collection.json
```

Exécuter au minimum les trois requêtes suivantes :

1. IGN - recherche Montpellier ;
2. GitHub - dépôt inexistant ;
3. httpbingo - POST avec corps JSON.

Pour chaque requête, retrouver et expliquer :

- la liste déroulante de la méthode ;
- l'URI ;
- les paramètres dans l'onglet `Params` ;
- les en-têtes de requête dans `Headers` ;
- le corps envoyé dans `Body`, mode `raw` et type `JSON` ;
- le statut de la réponse ;
- les en-têtes de réponse ;
- le corps de réponse.

Il faut également déplier les en-têtes cachés ajoutés automatiquement par Postman et les comparer à la trace `curl -v`.

Conserver une capture lisible par requête ou un court relevé écrit indiquant où chaque élément a été retrouvé.

## 7. Ce qu'il faut savoir expliquer à l'oral

À la fin de A0, chacun doit pouvoir répondre sans réciter :

1. Quelle différence existe entre `Content-Type` et `Accept` ?
2. Pourquoi un `304` ne contient-il normalement pas de corps ?
3. Pourquoi faut-il renvoyer l'`ETag` exactement ?
4. Quelle différence existe entre `400` et `404` dans les relevés obtenus ?
5. Que montrent les lignes préfixées par `>` et `<` dans `curl -v` ?
6. Pourquoi httpbingo est-il utile pour observer ce que le client a réellement envoyé ?
7. Pourquoi un statut seul ne suffit-il pas toujours à aider le client à corriger sa demande ?

## 8. Preuves conservées

```text
releves/A0/
|-- ign/
|   |-- 01_recherche_montpellier_200.txt
|   |-- 02_recherche_verbose_response.txt
|   |-- 02_recherche_verbose_trace.txt
|   |-- 03_parametre_q_absent.txt
|   `-- 04_requete_conditionnelle_304.txt
|-- github/
|   |-- 01_spring_boot_200.txt
|   |-- 02_spring_boot_conditionnelle.txt
|   `-- 03_depot_inexistant_404.txt
`-- httpbingo/
    |-- 01_get.txt
    |-- 02_post.txt
    |-- 03_put.txt
    |-- 04_patch.txt
    |-- 05_delete.txt
    |-- 06_status_409.txt
    |-- 07_status_422.txt
    `-- 08_status_503.txt
```

## 9. Validation A0

- [x] `200` obtenu sur une ressource publique.
- [x] `400` obtenu avec un corps indiquant comment corriger la requête.
- [x] `404` obtenu avec un corps JSON.
- [x] `304` obtenu en renvoyant un `ETag`.
- [x] `GET`, `POST`, `PUT`, `PATCH` et `DELETE` observés.
- [x] `409`, `422` et `503` provoqués volontairement.
- [x] En-tête `Accept` de `curl` retrouvé dans la trace.
- [ ] Au moins trois appels reproduits et compris dans Postman.
- [ ] Explications relues par les deux étudiants.
