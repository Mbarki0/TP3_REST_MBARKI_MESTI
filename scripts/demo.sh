#!/usr/bin/env bash
# =====================================================================
#  Démonstration TP3 : démarre ou arrête 3 hôtels et 2 agences,
#  chacun dans son propre processus, dans l'ordre hôtels -> agences.
#  Le comparateur (CLI) se lance ensuite à la main, dans un terminal :
#      java -jar source/comparateur/target/comparateur.jar
#
#  Usage : scripts/demo.sh demarrer | arreter | etat
#  Prérequis : les trois projets construits (mvn clean verify dans chacun).
#  Données H2 et journaux : dossier demo-execution/ (ignoré par Git).
# =====================================================================
set -euo pipefail

RACINE="$(cd "$(dirname "$0")/.." && pwd)"
EXEC="$RACINE/demo-execution"
HOTEL="$RACINE/source/hotel/target/hotel.jar"
AGENCE="$RACINE/source/agence/target/agence.jar"

lancer() { # nom, jar, arguments...
  local nom="$1" jar="$2"; shift 2
  if [ -f "$EXEC/$nom.pid" ] && kill -0 "$(cat "$EXEC/$nom.pid")" 2>/dev/null; then
    echo "  $nom tourne déjà (pid $(cat "$EXEC/$nom.pid"))"; return
  fi
  (cd "$EXEC"; nohup java -jar "$jar" "$@" > "$nom.log" 2>&1 & echo $! > "$EXEC/$nom.pid")
  echo "  $nom lancé (pid $(cat "$EXEC/$nom.pid"), journal demo-execution/$nom.log)"
}

attendre() { # nom
  for _ in $(seq 1 60); do
    grep -q "Started" "$EXEC/$1.log" 2>/dev/null && { echo "  $1 prêt"; return; }
    grep -q "APPLICATION FAILED TO START" "$EXEC/$1.log" 2>/dev/null && { echo "  $1 : ÉCHEC, voir demo-execution/$1.log"; exit 1; }
    sleep 1
  done
  echo "  $1 : pas démarré après 60 s, voir demo-execution/$1.log"; exit 1
}

case "${1:-}" in
  demarrer)
    [ -f "$HOTEL" ] && [ -f "$AGENCE" ] || { echo "Construisez d'abord : mvn clean verify dans source/hotel et source/agence"; exit 1; }
    mkdir -p "$EXEC"
    echo "Hôtels :"
    lancer peyrou     "$HOTEL" --server.port=8101 --hotel.id=peyrou
    lancer saint-roch "$HOTEL" --server.port=8102 --hotel.id=saint-roch "--hotel.nom=Hôtel Saint-Roch"
    # Hôtel LENT : 5 s de latence, au-delà des 2 s de lecture de l'agence.
    lancer antigone   "$HOTEL" --server.port=8103 --hotel.id=antigone "--hotel.nom=Hôtel Antigone" --hotel.latence-ms=5000
    attendre peyrou; attendre saint-roch; attendre antigone
    echo "Agences :"
    lancer atlas  "$AGENCE" --server.port=8201 --agence.id=atlas  "--agence.nom=Atlas Voyages"  --agence.marge=0.10 --agence.secret-hotel=demo-atlas
    lancer zenith "$AGENCE" --server.port=8202 --agence.id=zenith "--agence.nom=Zénith Voyages" --agence.marge=0.25 --agence.secret-hotel=demo-zenith
    attendre atlas; attendre zenith
    echo "Prêt. Lancez le comparateur : java -jar source/comparateur/target/comparateur.jar"
    ;;
  arreter)
    # SIGTERM : arrêt propre (server.shutdown=graceful), la base H2 est fermée correctement.
    for f in "$EXEC"/*.pid; do
      [ -e "$f" ] || continue
      nom="$(basename "$f" .pid)"; pid="$(cat "$f")"
      if kill -0 "$pid" 2>/dev/null; then
        kill "$pid"
        # Attendre la fin réelle : un hôtel relancé trop tôt trouverait sa base H2 encore verrouillée.
        for _ in $(seq 1 30); do kill -0 "$pid" 2>/dev/null || break; sleep 1; done
        echo "  $nom arrêté (pid $pid)"
      fi
      rm -f "$f"
    done
    ;;
  etat)
    for f in "$EXEC"/*.pid; do
      [ -e "$f" ] || { echo "  rien ne tourne"; break; }
      nom="$(basename "$f" .pid)"; pid="$(cat "$f")"
      if kill -0 "$pid" 2>/dev/null; then echo "  $nom : actif (pid $pid)"; else echo "  $nom : arrêté"; fi
    done
    ;;
  *)
    echo "Usage : $0 demarrer | arreter | etat"; exit 2 ;;
esac
