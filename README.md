# E-Bank — version de travail complémentaire
Projet académique, exclusivement sur données fictives. Aucun service bancaire réel.

## Architecture
```
Angular (4200) -- OIDC/PKCE --> Keycloak (8089)
       |
       | JWT
       v
Gateway (8080) --> credit (8091) --> H2 + outbox
       |                                 |
       +--> notification (8092) <--- Kafka credit-events (9092)
                                         |
Simulateur conversationnel --> assistant (8085) -- MCP --> bank-mcp (8084)
                                                           |
                                             token BOT + API credit
```
Le dépôt Angular et le parcours conversationnel appellent le même service. La validation du montant et de la durée est commune. Le client authentifié ne consulte que ses propres demandes. Le conseiller décide et filtre le tableau de bord. Le consommateur Kafka déduplique par identifiant d'événement. Extension retenue : suivi conversationnel des demandes.

## Démarrage prévu sur un poste de développement
- Prérequis : Java 17, Maven, Node.js, Docker avec moteur actif. Le projet a besoin des dépendances Maven et npm.
- Exécuter d'abord `python configure_local.py` pour générer les identifiants de démonstration privés, puis lancer `docker compose up -d` depuis ce dossier. Keycloak importe le royaume de démonstration, Kafka écoute localement.
- Compiler via `mvn package`, puis démarrer les JAR des services : discovery, customer-service, ebank-service, gateway, credit, notification, bank-mcp, bank-assistant. L'assistant de base a besoin de la configuration d'un modèle de test ; les outils de crédit utilisent le chemin MCP direct.
- Pour éviter que les fichiers H2 de démonstration ne se mélangent, lancer chaque JAR de crédit et notification dans son répertoire.
- Dans angular : `npm install`, puis `npm start`. Ouvrir localhost:4200. Les comptes locaux sont client-demo, client2-demo et conseiller-demo, mots de passe générés localement dans .env (ne jamais publier ce fichier). Il s'agit uniquement d'identifiants fictifs.
- Lancer `python clients/demo_credit.py` pour le parcours conversationnel local de test : le transport Telegram est disponible dans clients/telegram_bot.py mais n'a pas été testé en ligne. L'interface Angular produit le code d'association temporaire, puis le simulateur le transmet au serveur MCP.

## Scénario de validation de l'énoncé
1. Dépôt client Angular, vérifier l'état PENDING.
2. Générer un code d'association ; vérifier dans le simulateur l'annulation avant confirmation puis la confirmation distincte.
3. Vérifier que les deux demandes apparaissent au conseiller; décider avec motif.
4. Contrôler les indicateurs filtrés, le délai et les permissions de client2-demo.
5. Arrêter puis redémarrer notification; vérifier la livraison différée. Rejouer le même événement et vérifier une seule notification.
6. Consulter les demandes via le parcours conversationnel.

## Vérifications effectuées le 24 décembre 2026
- Configuration Docker Compose : syntaxe validée.
- Gateway : compilation Maven hors ligne réussie.
- Simulateur conversationnel : 4 tests unitaires réussis (annulation, confirmation unique, séparation des identités et entrée invalide).
- JSON des configurations Angular : syntaxe valide.
- Microservices crédit et notification : compilation bloquée par les dépendances Kafka et OAuth2 absentes du cache.
- MCP : compilation bloquée par une dépendance ANTLR absente du cache Maven.
- Angular : dépendances npm non disponibles localement.
- Docker : moteur inactif. Keycloak, Kafka, tests d'intégration et captures réelles non vérifiés.
- Le transport Telegram est implémenté, mais sa validation réelle et la démonstration de bout en bout restent à effectuer. Ne pas présenter cette version comme testée en production ni comme livrable définitif.

## Tests du simulateur
`python clients/test_demo_credit.py`
 
## Transport Telegram ajouté
 
Le fichier clients/telegram_bot.py raccorde le parcours de démonstration à Telegram via son API Bot. Il accepte uniquement les conversations privées et utilise l'identifiant du compte Telegram, pas une identité fournie par le texte de l'utilisateur. Aucun secret n'est inclus.
 
Configurer TELEGRAM_BOT_TOKEN avec le jeton d'un bot de test, lancer les services puis python clients/telegram_bot.py. Dans Telegram, /link CODE, /credit MONTANT MOIS, /confirm, /cancel et /status. Les quatre nouveaux tests de transport avec API factice ont réussi, ainsi que les quatre tests existants de conversation. Le bot réel n'a pas été lancé faute de jeton et de services actifs ; la démonstration intégrée reste à valider.

## Validation complémentaire du 25/12/2026
Voir VALIDATION_25_DECEMBRE.md. Les 12 tests Python sont réussis, dont 4 via HTTP local contre un serveur doublure. La validation de bout en bout reste bloquée.

## Configuration locale des secrets
Le dépôt public ne contient aucun mot de passe ni secret client prédéfini. Avant le premier démarrage, exécuter python configure_local.py. Le script crée .env et keycloak/realm.local.json, tous deux ignorés par Git. Le mot de passe de chaque compte de démonstration est dans .env. Pour lancer bank-mcp, fournir la variable CREDIT_BOT_SECRET issue de .env dans l'environnement du processus Java. OPENAI_API_KEY et TELEGRAM_BOT_TOKEN doivent être configurés séparément, jamais versionnés. Tous les comptes sont fictifs. Ne pas déployer cette configuration pédagogique sur une interface publique.
