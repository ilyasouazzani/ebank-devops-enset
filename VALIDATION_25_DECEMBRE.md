# Rapport de validation E-Bank — OUAZZANI TAYBI Ilyas
Date : 25 décembre 2026 — II-BDCC 3
Statut : **validation partielle, version à finaliser**, non déposée.
## Résultats exécutés
- Configuration Docker Compose : validation de syntaxe réussie.
- Conversation : 4/4 tests unitaires réussis (confirmation, annulation, contrôle des identités, validation du montant).
- Bot Telegram : 4/4 tests unitaires réussis (API fictive, identité du sender, erreurs, groupes).
- Intégration HTTP locale : 4/4 tests réussis. La vraie fonction cliente MCP et le parcours conversationnel utilisent une connexion HTTP à un serveur de test sur 127.0.0.1. Le serveur assistant réel est remplacé par un stub, l'API Telegram par une doublure. Scénarios : association, confirmation unique et statut, annulation/isolation, erreur du serveur, groupe ignoré.
- Correction : la fonction mcp utilise HTTPConnection sur localhost (port 8085 par défaut, port injectable en test) et ferme correctement la connexion. Elle gère le statut HTTP et l'erreur MCP.
## Limites vérifiées
- mvn -o -B -ntp -fae package : BUILD FAILURE : dépendances Springdoc/OpenFeign, OAuth2, Kafka, ANTLR, Surefire non présentes dans le cache local.
- Tentative de compilation Maven en ligne : accès en écriture au cache Maven refusé. Docker Desktop lancé mais moteur inaccessible; WSL et VirtualBox refusent l'accès depuis l'environnement courant.
- Aucun test réel d'Angular, Keycloak, Kafka, des microservices Java, du bot Telegram réel, des transactions persistées ou de la chaîne complète n'est affirmé.
## Validation finale à exécuter
1. Lancer Docker Desktop et vérifier docker version (section Server).
2. Télécharger et compiler les dépendances Maven et npm dans un environnement autorisé.
3. Démarrer Keycloak et Kafka puis les microservices, le frontend Angular et un bot Telegram de test.
4. Effectuer les scénarios du README : dépôt Angular, association, confirmation conversationnelle, refus/acceptation par conseiller, isolation des comptes, reprise de Kafka/notifications et suivi.
5. Conserver les sorties de tests et les captures réelles; seulement si tous les scénarios passent, déposer la version finale.
