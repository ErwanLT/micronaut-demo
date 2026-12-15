#!/usr/bin/env bash
# Contrôle de dérive du code hérité.
#
# Chaque module est une copie de son module source (l'épisode précédent pour le tronc, l'épisode de départ pour
# une exploration), à laquelle il ajoute sa fonctionnalité. Un correctif apporté à un fichier hérité doit donc être
# recopié dans tous les modules qui en descendent.
#
# Le script compare chaque fichier de src/ du module source au fichier de même chemin dans le module. Un écart est
# accepté s'il figure dans scripts/derive-acceptee.tsv avec l'empreinte exacte du diff et une raison. L'empreinte
# porte sur le diff lui-même : si l'un des deux côtés change (un correctif dans la source non recopié, une
# modification dans le module), l'écart n'est plus celui qui a été accepté, et le contrôle échoue.
#
# Usage :
#   scripts/derive.sh             contrôle ; code 1 au moindre écart non accepté
#   scripts/derive.sh --accepter  réécrit la liste avec les écarts actuels (raisons conservées, « À DOCUMENTER »
#                                 pour les nouveaux), à relire avant de commiter

set -euo pipefail

racine="$(cd "$(dirname "$0")/.." && pwd)"
acceptes="$racine/scripts/derive-acceptee.tsv"
a_documenter="À DOCUMENTER"

# Le module de départ de chaque exploration. Le tronc n'a pas besoin de table : epNN part de l'épisode précédent.
source_exploration() {
    case "$1" in
        expl01-orbis | expl02-ferrum | expl05-echo | expl07-oracula) echo ep09-archives-cryogeniques ;;
        expl03-tempestas | expl04-geode) echo ep04-sas-amarrage ;;
        expl06-rubra) echo ep01-noyau-central ;;
        *) return 1 ;;
    esac
}

cd "$racine"
modules=$(sed -n 's:.*<module>\(.*\)</module>.*:\1:p' pom.xml)
releve=$(mktemp)
trap 'rm -f "$releve"' EXIT

precedent=""
for module in $(echo "$modules" | grep '^ep' | sort) $(echo "$modules" | grep '^expl' | sort); do
    case "$module" in
        ep*)
            source="$precedent"
            precedent="$module"
            [ -n "$source" ] || continue
            ;;
        expl*)
            if ! source=$(source_exploration "$module"); then
                echo "derive.sh : $module n'a pas de module source déclaré dans source_exploration()" >&2
                exit 2
            fi
            ;;
        *) continue ;;
    esac
    (cd "$source" && find src -type f | LC_ALL=C sort) | while read -r chemin; do
        if [ ! -f "$module/$chemin" ]; then
            empreinte="absent:$(git hash-object "$source/$chemin" | cut -c1-12)"
        elif cmp -s "$source/$chemin" "$module/$chemin"; then
            continue
        else
            # git diff plutôt que diff : même sortie sous macOS et sous Linux, quelle que soit la configuration git.
            empreinte=$( (git -c core.quotePath=false diff --no-index --no-color --no-ext-diff --diff-algorithm=myers \
                -U0 "$source/$chemin" "$module/$chemin" || true) | git hash-object --stdin | cut -c1-12)
        fi
        printf '%s\t%s\t%s\t%s\n' "$module" "${chemin#src/}" "$source" "$empreinte"
    done
done >"$releve"

if [ "${1:-}" = "--accepter" ]; then
    nouveau=$(mktemp)
    {
        echo "# Écarts voulus entre un module et son module source. Généré par scripts/derive.sh --accepter :"
        echo "# seule la dernière colonne s'écrit à la main. module, chemin sous src/, source, empreinte du diff, raison."
        [ -f "$acceptes" ] || : >"$acceptes"
        awk -F'\t' -v defaut="$a_documenter" -v liste="$acceptes" '
            BEGIN {
                while ((getline ligne < liste) > 0) {
                    n = split(ligne, c, "\t")
                    if (ligne !~ /^#/ && n >= 5) raison[c[1] FS c[2]] = c[5]
                }
            }
            { r = ($1 FS $2) in raison ? raison[$1 FS $2] : defaut; print $1 FS $2 FS $3 FS $4 FS r }
        ' "$releve"
    } >"$nouveau"
    mv "$nouveau" "$acceptes"
    echo "$(grep -vc '^#' "$acceptes") écarts écrits dans scripts/derive-acceptee.tsv ;" \
        "$(grep -c "$a_documenter" "$acceptes" || true) à documenter."
    exit 0
fi

[ -f "$acceptes" ] || : >"$acceptes"
awk -F'\t' -v defaut="$a_documenter" -v liste="$acceptes" '
    BEGIN {
        while ((getline ligne < liste) > 0) {
            n = split(ligne, c, "\t")
            if (ligne ~ /^#/ || n < 4) continue
            cle = c[1] FS c[2]; accepte[cle] = c[4]; raison[cle] = (n >= 5 ? c[5] : "")
        }
    }
    {
        cle = $1 FS $2; vu[cle] = 1
        if (!(cle in accepte)) {
            if ($4 ~ /^absent:/) printf "fichier absent  %s/src/%s (présent dans %s)\n", $1, $2, $3
            else printf "écart nouveau   %s/src/%s (diffère de %s)\n", $1, $2, $3
            erreurs++
        } else if (accepte[cle] != $4) {
            printf "écart modifié   %s/src/%s (diffère de %s autrement que ce qui a été accepté)\n", $1, $2, $3
            erreurs++
        } else if (raison[cle] == "" || raison[cle] == defaut) {
            printf "sans raison     %s/src/%s\n", $1, $2; erreurs++
        }
    }
    END {
        for (cle in accepte) if (!(cle in vu)) {
            split(cle, partie, FS)
            printf "écart disparu   %s/src/%s (identique à sa source : retirer la ligne)\n", partie[1], partie[2]
            erreurs++
        }
        if (erreurs) { printf "\n%d problème(s).\n", erreurs; exit 1 }
    }
' "$releve" || {
    echo "Un correctif dans un fichier hérité se recopie dans les modules qui en descendent."
    echo "Si l'écart est voulu : scripts/derive.sh --accepter, puis écrire sa raison dans scripts/derive-acceptee.tsv."
    exit 1
}
echo "Aucune dérive : chaque écart avec un module source est accepté et documenté."
