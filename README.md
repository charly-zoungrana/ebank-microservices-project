<div align="center">

# E-Bank — Architecture Microservices & Agent IA

**Système bancaire distribué avec Spring Boot, Spring Cloud et Spring AI**

*Module : Systèmes Distribués & DevOps — S5*

![Java](https://img.shields.io/badge/Java-21-334155?style=flat-square)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-334155?style=flat-square)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2025.1.3-334155?style=flat-square)
![Spring AI](https://img.shields.io/badge/Spring%20AI-2.0.1-334155?style=flat-square)
![Build](https://img.shields.io/badge/Build-Maven-475569?style=flat-square)

</div>

## Suite sécurité et demandes de crédit

Cette branche ajoute le parcours complémentaire du projet : demandes de crédit Angular et Telegram, traitement par un conseiller, événements Kafka et notifications client. Les API crédit et notification valident les jetons OAuth 2.0 émis par Keycloak et appliquent les rôles côté serveur.

### Architecture ajoutée

```mermaid
flowchart LR
    A[Angular :4200] -->|OIDC / PKCE| K[Keycloak :8080]
    A -->|Bearer JWT| G[Gateway :8888]
    T[Telegram] --> B[ebank-bot]
    A -->|code éphémère| B
    B -->|MCP :8084| C[Credit Service]
    G --> C
    G --> N[Notification Service]
    C -->|dépôt puis décision, clé = référence| Q[(Kafka :9092)]
    Q --> N
    N -->|notifications du client| A
    G --> D[Discovery Eureka :8761]
    C --> D
    N --> D
```

### Démarrage local avec Docker

Prérequis : Docker Desktop en mode conteneurs Linux, Git, un compte Keycloak admin local et des jetons Groq/Telegram pour activer le chatbot. Les JAR doivent être construits avant la création des images.

1. Copier `.env.example` vers `.env` et renseigner `GROQ_API_KEY` et `TELEGRAM_TOKEN`. Remplacer également les mots de passe Keycloak et Jenkins de démonstration.
2. Construire les sept applications Java :

   ```powershell
   .\discovery-service\mvnw.cmd -f .\discovery-service\pom.xml -DskipTests package
   .\customer-service\mvnw.cmd -f .\customer-service\pom.xml -DskipTests package
   .\ebank-service\mvnw.cmd -f .\ebank-service\pom.xml -DskipTests package
   .\gateway-service\mvnw.cmd -f .\gateway-service\pom.xml -DskipTests package
   .\credit-service\mvnw.cmd -f .\credit-service\pom.xml -DskipTests package
   .\notification-service\mvnw.cmd -f .\notification-service\pom.xml -DskipTests package
   .\ebank-bot\mvnw.cmd -f .\ebank-bot\pom.xml -DskipTests package
   ```

3. Construire les images et démarrer toute la pile :

   ```powershell
   docker compose up --build -d --wait
   docker compose ps
   ```

   Compose démarre Postgres pour Keycloak et Kafka avant leurs consommateurs/producteurs, puis Eureka, Customer, EBank, Gateway, services de crédit/notification, chatbot et frontend. Les dépendances applicatives attendent leurs contrôles de santé. Les bases H2 du crédit et des notifications résident dans des volumes Docker ; les bases historiques Customer/EBank sont en mémoire.

4. Ouvrir `http://localhost:4200`. Keycloak est préconfiguré avec le realm `ebank`, le client Angular public PKCE, les rôles `CLIENT` et `CONSEILLER` et les deux comptes fictifs suivants : `client.demo` / `EbankDemo2026!` et `advisor.demo` / `EbankDemo2026!`. Ces identifiants sont réservés à l'environnement local de démonstration.

Kafka est fourni par le conteneur `apache/kafka:3.9.1`. Le topic `credit-events` est créé automatiquement. Les services communiquent avec le broker sur `kafka:9092`. Le service de crédit publie un événement `CREDIT_SUBMITTED` après l'enregistrement, puis `CREDIT_DECIDED` après la décision, chacun avec un identifiant UUID et la référence comme clé Kafka. Le consommateur de notification ignore les événements de dépôt et impose l'unicité de `eventId` pour rendre les décisions rejouées idempotentes.

### Lancer Jenkins

Depuis la racine, après avoir rempli `.env` :

```powershell
docker compose --profile ci up -d --build jenkins
```

Jenkins est exposé sur `http://localhost:8085`. Connectez-vous avec `JENKINS_ADMIN_ID` et `JENKINS_ADMIN_PASSWORD`, puis ouvrez le job `suite-security-frontend` et choisissez **Build Now**. Le job lit le dépôt local monté dans `/workspace/ebank`, construit les JAR avec les wrappers Maven, injecte les clés depuis les Credentials Jenkins et demande à Compose de construire puis démarrer la pile. L’image Jenkins autorise le checkout Git local (`ALLOW_LOCAL_CHECKOUT`) car ce serveur de développement utilise le dépôt monté de confiance. Ne réutilisez pas cette configuration sur un Jenkins partagé avec des jobs non fiables. Le volume `jenkins-home` conserve les réglages et Credentials au redémarrage ; le script d’initialisation monté depuis `jenkins/init.groovy` synchronise le job sur la branche locale au démarrage. Après modification des jetons dans `.env`, redémarrer Jenkins pour recharger les Credentials initialisés au démarrage.

Les services backend et les secrets ne sont pas intégrés dans les images. Les conteneurs Java utilisent Java 21 JRE et un utilisateur non privilégié. Ne publiez pas `.env` et ne réutilisez pas les identifiants de démonstration en dehors de la machine locale.

### API, rôles et parcours de démonstration

| Fonction | Route via Gateway | Autorisation |
| --- | --- | --- |
| Déposer une demande | `POST /credit-service/api/credit-applications` | `CLIENT` |
| Consulter ses demandes | `GET /credit-service/api/credit-applications/mine` | `CLIENT`, propriétaire du jeton |
| Générer un code Telegram | `POST /credit-service/api/credit-applications/telegram-link` | `CLIENT` |
| Filtrer les demandes | `GET /credit-service/api/credit-applications?from=YYYY-MM-DD&to=YYYY-MM-DD` | `CONSEILLER` |
| Indicateurs conseiller | `GET /credit-service/api/credit-applications/dashboard?from=...&to=...` | `CONSEILLER` |
| Décider | `POST /credit-service/api/credit-applications/{reference}/decision` | `CONSEILLER` |
| Voir ses notifications | `GET /notification-service/api/notifications` | `CLIENT`, propriétaire du jeton |

Scénario à montrer avec les deux comptes fictifs :

1. Connecté comme client, déposer une demande Angular et noter la référence.
2. Générer le code de liaison, puis envoyer `/credit <code>` au bot Telegram. Le code expire après dix minutes et n'est utilisable qu'une fois.
3. Fournir montant et durée. Le bot récapitule la demande ; répondre `NON` ou `/cancel` ne crée aucune demande. Répondre `OUI` appelle l'outil MCP et renvoie la référence.
4. Utiliser `/credit-status` pour consulter ses propres demandes Telegram via l'extension MCP. Vérifier que les deux canaux sont visibles dans l'espace client.
5. Se connecter comme conseiller, filtrer par dates, vérifier les quatre indicateurs et décider pour la demande Telegram avec un motif.
6. Revenir au client et vérifier statut et notification. Pour vérifier l'idempotence, interrompre le consommateur avec `docker compose stop notification-service`, prendre une décision, le relancer avec `docker compose start notification-service`, puis vérifier l'arrivée d'une notification. Un rejeu du même événement doit conserver une seule ligne pour son `eventId`.
7. Vérifier les refus d'accès : un client ne peut ni ouvrir le tableau conseiller ni décider ; deux clients différents ne voient pas les mêmes demandes. Les contrôles sont appliqués par Spring Security dans les services et pas uniquement par l'interface.

Les captures ci-dessous documentent l'exécution locale de la suite. Elles utilisent des données de démonstration. Les champs de mot de passe sont masqués ; les codes Telegram affichés dans la conversation étaient éphémères et ne sont plus valides.

### Configuration et limites locales

- `keycloak/realm-ebank.json` initialise le realm au premier démarrage de son volume. `docker compose down -v` efface les données Keycloak, Kafka, crédit et notifications : ne l'utiliser que pour réinitialiser une démonstration.
- Les clés d'API et jetons externes restent dans `.env` puis dans les Credentials Jenkins. Le bot se connecte au service de crédit en utilisant l'URL MCP interne définie dans Compose, comme pour les autres serveurs MCP.
- Kafka est en mode KRaft mono-broker local, sans réplication. Les volumes persistent les données sur cette machine, pas les sauvegardes.
- Customer et EBank utilisent H2 en mémoire dans le code actuel ; leur état n'est pas partagé entre plusieurs réplicas. Cette pile est destinée à l'apprentissage et à la démonstration, pas à la production.

---

## Présentation

**E-Bank** est un projet académique qui construit, étape par étape, un système bancaire fondé sur une **architecture microservices**. Il commence par le socle distribué : services métier, découverte, passerelle et tolérance aux pannes. Il y ajoute ensuite un **assistant conversationnel intelligent** capable d'interroger ces services.

Chaque partie du projet est livrée sur **sa propre branche Git**, avec un rapport dédié dans son `README`.

## Parties du projet

| Partie | Contenu | Branche | Rapport |
|:-:|---|---|---|
| **1** | Customer-Service, EBank-Service, OpenFeign, Circuit Breaker Resilience4J, Gateway, Discovery Service (Eureka), tests Postman et Swagger-UI | [`partie-1`](https://github.com/charly-zoungrana/ebank-microservices-project/tree/partie-1) | [Lire le rapport →](https://github.com/charly-zoungrana/ebank-microservices-project/blob/partie-1/README.md) |
| **2** | Agent IA avec Spring AI, LLM via Groq, mémoire de conversation, serveurs et client **MCP**, bots **Discord** et **Telegram** | [`partie-2`](https://github.com/charly-zoungrana/ebank-microservices-project/tree/partie-2) | [Lire le rapport →](https://github.com/charly-zoungrana/ebank-microservices-project/blob/partie-2/README.md) |
| **3** | Sécurisation Keycloak, demandes de crédit, interface Angular, traitement conseiller, événements Kafka, notifications, bot Telegram et pipeline Jenkins/Docker Compose | [`suite-security-frontend`](https://github.com/charly-zoungrana/ebank-microservices-project/tree/suite-security-frontend), intégrée à `main` | Présent rapport global |

## Vue d'ensemble

```mermaid
%%{init: {'theme':'base','themeVariables':{'fontFamily':'Segoe UI, Helvetica, Arial, sans-serif','fontSize':'14px','primaryColor':'#F1F5F9','primaryBorderColor':'#475569','primaryTextColor':'#0F172A','lineColor':'#64748B','clusterBkg':'#F8FAFC','clusterBorder':'#CBD5E1','edgeLabelBackground':'#FFFFFF'}}}%%
flowchart LR
    subgraph P2["Partie 2 — Agent IA"]
        direction TB
        CH["Discord · Telegram · REST"]
        BOT["ebank-bot<br/><small>Spring AI · client MCP</small>"]
        LLM["LLM<br/><small>Groq</small>"]
        CH --> BOT
        BOT <--> LLM
    end

    subgraph P1["Partie 1 — Socle microservices"]
        direction TB
        GW["Gateway<br/><small>:8888</small>"]
        CS["Customer Service<br/><small>:8081</small>"]
        ES["EBank Service<br/><small>:8082</small>"]
        DS["Discovery<br/><small>Eureka · :8761</small>"]
        GW --> CS
        GW --> ES
        ES -->|"OpenFeign"| CS
        CS -.-> DS
        ES -.-> DS
    end

    BOT -->|"MCP"| CS
    BOT -->|"MCP"| ES

    classDef p1 fill:#F1F5F9,stroke:#475569,color:#0F172A
    classDef p2 fill:#E2E8F0,stroke:#334155,color:#0F172A
    classDef ext fill:#DBE4EE,stroke:#334155,color:#0F172A
    class GW,CS,ES p1
    class CH,BOT p2
    class LLM,DS ext
```

## Stack technique

| Domaine | Technologies |
|---|---|
| Socle | Java 21 · Spring Boot 4.1.1 · Maven |
| Microservices | Spring Data JPA · H2 · Spring Cloud Gateway · Eureka · OpenFeign · Resilience4J |
| Intelligence artificielle | Spring AI 2.0.1 · Groq (`gpt-oss-120b`) · Model Context Protocol |
| Canaux | Discord (JDA) · Telegram Bots API |
| Documentation et tests | springdoc-openapi (Swagger-UI) · Postman · PlantUML · Mermaid |

## Naviguer entre les parties

```bash
git clone https://github.com/charly-zoungrana/ebank-microservices-project.git
cd ebank-microservices-project

git switch partie-1   # socle microservices
git switch partie-2   # agent IA + MCP
git switch suite-security-frontend   # sécurité, crédit, interface et DevOps
```

> Après chaque changement de branche, rechargez les projets Maven et reconstruisez le projet avant de relancer les services.

## Rapport global — réalisation et captures

Le dépôt rassemble le socle bancaire distribué, l'assistant conversationnel, puis une suite sécurisée de gestion de crédit. Le socle utilise Eureka pour la découverte, Spring Cloud Gateway comme point d'entrée, Customer-Service et EBank-Service pour les données bancaires, ainsi qu'OpenFeign et Resilience4J pour les appels interservices. L'agent Spring AI échange avec le modèle Groq et utilise les serveurs MCP exposés par les microservices ; il est accessible par les canaux de conversation configurés dans le projet.

La suite sécurité ajoute un frontend Angular servi par Nginx, Keycloak pour l'authentification OIDC avec PKCE et les rôles `CLIENT`/`CONSEILLER`, un service de crédit, un service de notification et un parcours Telegram. Kafka transporte les événements de création et de décision des demandes. Jenkins construit les JAR et les images Docker puis démarre les services via Docker Compose, en respectant les dépendances et les contrôles de santé.

### Démarrage et orchestration

La capture montre les conteneurs de l'application en fonctionnement : interface web, passerelle, services métier, Keycloak avec sa base PostgreSQL, Kafka et Jenkins. Les contrôles de santé permettent de vérifier l'état de chaque composant après le déploiement.

![Conteneurs Docker de la suite E-Bank en fonctionnement](captures/containers.png)

Jenkins fournit l'interface de connexion du serveur CI :

![Écran de connexion Jenkins](captures/login-jenkins.png)

Le résultat de pipeline présenté ici est `SUCCESS` après la construction et le démarrage de la pile :

![Pipeline Jenkins terminé avec succès](captures/jenkins-build-success.png)

### Découverte des services

Eureka affiche les instances enregistrées pour les services crédit, client, banque, passerelle et notifications. Cette vue confirme que les services découvrables ont rejoint le registre :

![Services E-Bank enregistrés dans Eureka](captures/eureka.png)

### Authentification et gestion bancaire

Keycloak présente la page de connexion utilisée pour ouvrir une session dans l'application. Le realm `ebank` et le client Angular configurent l'authentification et les rôles utilisés par les vues client et conseiller :

![Connexion Keycloak au realm E-Bank](captures/ebank-login.png)

La vue client permet de saisir un montant en MAD et une durée, puis affiche la référence après dépôt réussi :

![Formulaire client et confirmation de dépôt d'une demande](captures/client-demande-credit.png)

Le tableau conseiller présente les demandes reçues, leurs statuts et les indicateurs de suivi. Le conseiller peut filtrer les demandes et choisir une décision :

![Tableau de bord conseiller des demandes de crédit](captures/dashboard-conseiller-demandes.png)

Avant de valider une décision, l'interface demande un motif afin de conserver une justification :

![Saisie du motif de décision par un conseiller](captures/motif-acceptation-credit.png)

### Parcours Telegram et événements Kafka

Le bot `@EBank2004Bot` associe le compte avec un code à usage limité, recueille le montant et la durée, présente un récapitulatif puis soumet la demande après confirmation du client :

![Échange Telegram de création et confirmation d'une demande de crédit](captures/demande-credit-depuis-bot-telegram.png)

La consommation du topic `credit-events` montre les événements JSON publiés lors d'un dépôt puis d'une décision. La référence de crédit sert de clé de partition et chaque événement porte son identifiant :

![Événements JSON de dépôt et de décision lus depuis Kafka](captures/messages-kafka.png)

Ces captures couvrent la chaîne de démonstration : authentification, dépôt d'une demande depuis le frontend ou Telegram, traitement par un conseiller, publication Kafka, découverte des services et orchestration de la pile par Jenkins. Les données et identifiants représentés sont ceux de l'environnement local de démonstration.

---

<div align="center"><sub>ZOUNGRANA Charly · Projet réalisé dans le cadre du module Systèmes Distribués & DevOps</sub></div>
