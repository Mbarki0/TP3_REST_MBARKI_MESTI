#!/usr/bin/env bash
# =====================================================================
#  Relevés HTTP de l'agence (A4, A6, A7), rejoués avec curl -si.
#  Prérequis : scripts/demo.sh demarrer (bases H2 neuves conseillées :
#  supprimer demo-execution/donnees/ avant de démarrer).
#  Les réponses sont écrites dans releves/A4, releves/A6 et releves/A7.
#  Les secrets utilisés sont FICTIFS (demo-atlas, demo-zenith).
# =====================================================================
set -euo pipefail

RACINE="$(cd "$(dirname "$0")/.." && pwd)"
AGENCE="$RACINE/source/agence/target/agence.jar"
EXEC="$RACINE/demo-execution"
JSON='Content-Type: application/json'
Q='ville=Montpellier&arrivee=2026-12-01&depart=2026-12-03&personnes=2'
mkdir -p "$RACINE/releves/A4" "$RACINE/releves/A6" "$RACINE/releves/A7"

releve() { # fichier, arguments curl...
  local fichier="$1"; shift
  curl -s -i "$@" > "$RACINE/releves/$fichier"
  echo "  $fichier : $(head -1 "$RACINE/releves/$fichier" | tr -d '\r')"
}

agence_temporaire() { # nom, port, arguments...
  local nom="$1" port="$2"; shift 2
  (cd "$EXEC"; nohup java -jar "$AGENCE" --server.port="$port" --agence.id="$nom" "$@" > "$nom.log" 2>&1 & echo $! > "$EXEC/$nom.pid")
  for _ in $(seq 1 60); do grep -q Started "$EXEC/$nom.log" 2>/dev/null && return; sleep 1; done
  echo "agence $nom non démarrée"; exit 1
}

arreter() { # fichier pid : arrêt propre, et attente de la fin réelle du processus
  local pid; pid="$(cat "$1")"
  kill "$pid" 2>/dev/null || true
  for _ in $(seq 1 30); do kill -0 "$pid" 2>/dev/null || break; sleep 1; done
  rm -f "$1"
}

echo "A4 — client explicite : succès, refus métier, panne"
releve A4/01-recherche-reussie.http "http://localhost:8201/api/v1/offres?$Q"
DEMANDE='{"offreId":"peyrou:7","arrivee":"2026-12-01","depart":"2026-12-03","personnes":2,"client":{"nom":"Lovelace","prenom":"Ada"}}'
releve A4/02-creation.http -X POST -H "$JSON" -H 'Idempotency-Key: a4-ada-001' --data-binary "$DEMANDE" http://localhost:8201/api/v1/reservations
releve A4/03-refus-409-chambre-prise.http -X POST -H "$JSON" -H 'Idempotency-Key: a4-grace-001' \
  --data-binary "${DEMANDE/Lovelace/Hopper}" http://localhost:8201/api/v1/reservations
releve A4/04-refus-422-capacite.http -X POST -H "$JSON" -H 'Idempotency-Key: a4-capacite' \
  --data-binary "${DEMANDE/\"personnes\":2/\"personnes\":5}" http://localhost:8201/api/v1/reservations
agence_temporaire seule 8221 --agence.hotels[0].id=peyrou --agence.hotels[0].url=http://localhost:8101 --agence.secret-hotel=demo-atlas
arreter "$EXEC/peyrou.pid"
releve A4/05-hotel-arrete-502.http "http://localhost:8221/api/v1/offres?$Q"
(cd "$EXEC"; nohup java -jar "$RACINE/source/hotel/target/hotel.jar" --server.port=8101 --hotel.id=peyrou > peyrou.log 2>&1 & echo $! > "$EXEC/peyrou.pid")
for _ in $(seq 1 60); do grep -q Started "$EXEC/peyrou.log" 2>/dev/null && break; sleep 1; done
arreter "$EXEC/seule.pid"

echo "A6 — composition et pannes partielles"
releve A6/01-partiel-hotel-lent.http "http://localhost:8201/api/v1/offres?$Q"
(cd "$EXEC"; nohup java -jar "$RACINE/source/hotel/target/hotel.jar" --server.port=8104 --hotel.id=lez --hotel.panne-500=true > lez.log 2>&1 & echo $! > "$EXEC/lez.pid")
for _ in $(seq 1 60); do grep -q Started "$EXEC/lez.log" 2>/dev/null && break; sleep 1; done
agence_temporaire essai 8209 --agence.secret-hotel=demo-atlas \
  --agence.hotels[0].id=peyrou --agence.hotels[0].url=http://localhost:8101 \
  --agence.hotels[1].id=lez --agence.hotels[1].url=http://localhost:8104 \
  --agence.hotels[2].id=ferme --agence.hotels[2].url=http://localhost:8109
releve A6/02-partiel-500-et-arrete.http "http://localhost:8209/api/v1/offres?$Q"
agence_temporaire panne 8210 --agence.secret-hotel=demo-atlas \
  --agence.hotels[0].id=lez --agence.hotels[0].url=http://localhost:8104 \
  --agence.hotels[1].id=ferme --agence.hotels[1].url=http://localhost:8109
releve A6/03-aucun-hotel-502.http "http://localhost:8210/api/v1/offres?$Q"
agence_temporaire lente 8211 --agence.secret-hotel=demo-atlas \
  --agence.hotels[0].id=antigone --agence.hotels[0].url=http://localhost:8103
releve A6/04-tous-trop-lents-504.http "http://localhost:8211/api/v1/offres?$Q"
agence_temporaire pirate 8212 --agence.secret-hotel=mauvais-secret
releve A4/06-secret-errone-502.http -X POST -H "$JSON" -H 'Idempotency-Key: a4-secret' \
  --data-binary '{"offreId":"saint-roch:1","arrivee":"2026-12-01","depart":"2026-12-03","personnes":1,"client":{"nom":"Turing","prenom":"Alan"}}' \
  http://localhost:8212/api/v1/reservations
for n in essai panne lente pirate lez; do arreter "$EXEC/$n.pid"; done

echo "A7 — API de l'agence : marge, identifiants, rejeu propagé"
releve A7/01-atlas-marge-10.http "http://localhost:8201/api/v1/offres?$Q"
releve A7/02-zenith-marge-25.http "http://localhost:8202/api/v1/offres?$Q"
releve A7/03-offre-composite.http http://localhost:8202/api/v1/offres/saint-roch:7
releve A7/04-photo-relayee.http -o /dev/null -D - http://localhost:8202/api/v1/offres/saint-roch:7/photo
DEMANDE_Z='{"offreId":"saint-roch:7","arrivee":"2026-12-01","depart":"2026-12-03","personnes":2,"client":{"nom":"Hopper","prenom":"Grace"}}'
releve A7/05-creation.http -X POST -H "$JSON" -H 'Idempotency-Key: a7-grace-001' --data-binary "$DEMANDE_Z" http://localhost:8202/api/v1/reservations
releve A7/06-rejeu-meme-cle.http -X POST -H "$JSON" -H 'Idempotency-Key: a7-grace-001' --data-binary "$DEMANDE_Z" http://localhost:8202/api/v1/reservations
REF=$(grep -o '"reference":"[^"]*"' "$RACINE/releves/A7/05-creation.http" | cut -d'"' -f4)
releve A7/07-lecture-location.http "http://localhost:8202/api/v1/reservations/$REF"
releve A7/08-autre-agence-404.http "http://localhost:8201/api/v1/reservations/$REF"
releve A7/09-modification.http -X PATCH -H "$JSON" -H 'If-Match: "1"' --data-binary '{"personnes":1}' "http://localhost:8202/api/v1/reservations/$REF"
releve A7/10-version-perimee-412.http -X PATCH -H "$JSON" -H 'If-Match: "1"' --data-binary '{"personnes":2}' "http://localhost:8202/api/v1/reservations/$REF"
releve A7/11-annulation.http -X DELETE "http://localhost:8202/api/v1/reservations/$REF"
releve A7/12-annulation-rejouee.http -X DELETE "http://localhost:8202/api/v1/reservations/$REF"
releve A7/13-criteres-incoherents-422.http "http://localhost:8201/api/v1/offres?arrivee=2026-12-03&depart=2026-12-01"
releve A7/14-methode-405.http -X DELETE http://localhost:8201/api/v1/offres
echo "Terminé."
