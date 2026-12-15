## Résumé

<!-- Quel module est concerné ? Quel problème ça résout / quelle amélioration ça apporte ? -->

Module(s) :

## Changements

- 

## Dérive du code hérité

<!-- Cochez ce qui s'applique. Voir CONTRIBUTING.md. -->

- [ ] Ne touche aucun fichier hérité d'un autre module
- [ ] Correction répercutée dans les modules descendants concernés
- [ ] Écart volontaire : `scripts/derive.sh --accepter` exécuté et raison renseignée dans `scripts/derive-acceptee.tsv`

## Vérifications

- [ ] `./mvnw -pl <module> -am clean verify` passe en local
- [ ] `scripts/derive.sh` passe (si fichiers hérités touchés)
- [ ] README du module / README racine mis à jour si nécessaire
