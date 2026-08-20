# MiniGamesServer

Plugin Paper (Minecraft 1.21.11) qui transforme un serveur vanilla en petit hub façon Hypixel/Craftok/Minemen, avec quatre mini-jeux : **Parkour**, **Spleef**, **Bedwars** (version simplifiée) et **Fireball Fight**. Tout est piloté par des commandes en jeu — aucune modification manuelle de fichiers n'est nécessaire pour créer les arènes.

## Sommaire

1. [Obtenir le fichier .jar compilé](#1-obtenir-le-fichier-jar-compilé)
2. [Déployer sur un panel AMP](#2-déployer-sur-un-panel-amp)
3. [Créer une map de démo en une commande](#3-créer-une-map-de-démo-en-une-commande-optionnel)
4. [Configurer le hub](#4-configurer-le-hub)
5. [Configurer le Parkour](#5-configurer-le-parkour)
6. [Configurer le Spleef](#6-configurer-le-spleef)
7. [Configurer le Bedwars](#7-configurer-le-bedwars)
8. [Configurer le Fireball Fight](#8-configurer-le-fireball-fight)
9. [Permissions](#9-permissions)
10. [Limites connues](#10-limites-connues)

---

## 1. Obtenir le fichier .jar compilé

Ce dépôt contient le **code source** du plugin (projet Maven). Il faut le compiler une fois pour obtenir `minigames-server-1.2.0.jar`. Deux options, aucune n'exige d'installer quoi que ce soit sur ton serveur AMP :

### Option A — GitHub Actions (recommandé, gratuit, rien à installer)

1. Crée un dépôt GitHub (public ou privé) et pousse-y tout le contenu de ce dossier.
2. Un workflow est déjà inclus (`.github/workflows/build.yml`). Il se déclenche automatiquement à chaque `push` sur `main`.
3. Va dans l'onglet **Actions** de ton dépôt GitHub, ouvre le run le plus récent, puis télécharge l'artifact **minigames-server-jar** en bas de page. C'est un fichier `.zip` qui contient le `.jar`.
4. Si tu préfères le déclencher manuellement sans pousser de commit : onglet **Actions** → **Build plugin** → **Run workflow**.

### Option B — Compilation locale

Si tu as Java 21+ et Maven installés sur ton propre PC (avec accès Internet normal) :

```
mvn package
```

Le fichier compilé apparaît dans `target/minigames-server-1.2.0.jar`.

---

## 2. Déployer sur un panel AMP

AMP (Application Management Panel, CubeCoders) est utilisé par de nombreux hébergeurs Minecraft. Marche à suivre :

1. Dans AMP, crée (ou utilise) une instance **Minecraft: Java Edition** avec le module **Paper** ou **Spigot**, version **1.21.11**, avec **Java 21** (ou adapte `pom.xml` — voir remarque ci-dessous — si ton serveur tourne une autre version).
2. Arrête le serveur (bouton *Stop* dans AMP).
3. Ouvre le **File Manager / Gestionnaire de fichiers** d'AMP, va dans le dossier `plugins/`.
4. Upload le fichier `minigames-server-1.2.0.jar` (bouton *Upload* ou glisser-déposer).
5. Redémarre le serveur (*Start*). Au démarrage, le plugin crée automatiquement `plugins/MiniGamesServer/config.yml` et affiche `MiniGamesServer activé` dans la console.
6. Connecte-toi en jeu avec un compte **opérateur** (OP) pour pouvoir configurer les arènes.

> **Important — version Minecraft** : ce plugin est compilé pour Paper **1.21.11** (Java 21 minimum côté serveur). Si ton instance AMP tourne une autre version, ouvre `pom.xml`, remplace `1.21.11-R0.1-SNAPSHOT` par la version correspondante (ex: `1.20.4-R0.1-SNAPSHOT`) et adapte `api-version` dans `plugin.yml` de la même façon (ex: `'1.20'`), puis relance la compilation (Option A ou B). Un décalage mineur de version fonctionne généralement, mais un gros écart peut nécessiter des ajustements de code.
>
> Depuis début 2026, Mojang a changé son système de numérotation des versions (passage à un format `année.numéro`, ex: `26.1`, `26.2`, au lieu de `1.21.x`). Si ton hébergeur propose une version plus récente que 1.21.11 (par exemple `26.1` ou `26.2`), c'est probablement elle qu'il faut cibler plutôt que 1.21.11 — Paper a alors changé son schéma de version Maven (voir [docs.papermc.io/paper/dev/project-setup](https://docs.papermc.io/paper/dev/project-setup/) pour la syntaxe à jour du `pom.xml`, assez différente de celle utilisée ici) et exige Java 25. Dis-moi la version exacte affichée dans AMP si tu veux que j'adapte précisément le projet.

---

## 3. Créer une map de démo en une commande (optionnel)

Envie de tester tout de suite sans rien paramétrer à la main ? Connecte-toi en OP et tape :

```
/minigames quicksetup
```

Ça construit automatiquement, en flottant dans le ciel juste à l'est de ta position, 4 petites arènes déjà entièrement configurées et immédiatement jouables (toutes nommées `demo`) :

- **Parkour** : un parcours de 10 plots avec 3 checkpoints et une arrivée.
- **Spleef** : une plateforme de neige 9x9.
- **Bedwars** : deux îlots (équipe rouge et équipe bleue) reliés par un pont, chacun avec son lit et son générateur de fer, plus un générateur de diamant central.
- **Fireball Fight** : une plateforme 11x11.

Rejoins-les avec `/parkour join demo`, `/spleef join demo`, `/bedwars join demo` ou `/fireball join demo`. Tu peux relancer `/minigames quicksetup` à tout moment : l'ancienne map `demo` de chaque mini-jeu est supprimée et reconstruite à ta position actuelle. Permission requise : `minigames.admin` (OP par défaut).

> C'est une map minimaliste pensée pour vérifier que tout fonctionne. Pour un vrai serveur avec un thème et un décor soignés, construis tes propres cartes en suivant les sections suivantes.

## 4. Configurer le hub

- `/minigames sethub` (OP) — définit le point de spawn du hub à ta position actuelle. Tous les joueurs y sont téléportés à la connexion.
- `/minigames hub` ou `/hub` ou `/spawn` — retourne au hub à tout moment.

Construis ton hub comme un lobby classique (parkour d'accueil, panneaux, PNJ décoratifs...) — le plugin ne génère pas de décor, il gère uniquement la téléportation.

## 5. Configurer le Parkour

Toutes les commandes admin nécessitent la permission `minigames.parkour.admin` (OP par défaut).

1. `/parkour create <nom>` — crée un parcours.
2. Place-toi au point de départ, tape `/parkour setstart <nom>`.
3. Avance jusqu'au premier checkpoint, tape `/parkour addcheckpoint <nom>`. Répète pour chaque checkpoint, **dans l'ordre du parcours**.
4. Place-toi sur le bloc d'arrivée, tape `/parkour setfinish <nom>`.
5. (Optionnel) `/parkour setlobby <nom>` définit où le joueur est renvoyé après une chute dans le vide, un abandon ou une victoire (par défaut : le départ).

Commandes joueur :
- `/parkour join <nom>` — démarre le chrono et téléporte au départ.
- `/parkour leave` — abandonne.
- `/parkour reset` — relance le chrono depuis le départ.
- `/parkour top <nom>` — classement des 10 meilleurs temps.

Le joueur passe automatiquement les checkpoints en marchant dessus (aucun bloc spécial requis) et une chute sous le niveau du départ le renvoie au dernier checkpoint validé.

## 6. Configurer le Spleef

Permission admin : `minigames.spleef.admin`.

1. `/spleef create <nom>`.
2. Va à un coin du sol de neige (ou autre bloc cassable), `/spleef setpos1 <nom>`.
3. Va au coin opposé, `/spleef setpos2 <nom>` — le plugin capture alors tous les blocs de la zone (c'est le sol qui sera cassé puis régénéré après chaque manche).
4. Pour chaque joueur potentiel, place-toi à son point d'apparition et tape `/spleef addspawn <nom>` (autant de fois que le nombre max de joueurs souhaité).
5. `/spleef setlobby <nom>` — zone d'attente/sortie.
6. (Optionnel) `/spleef setminplayers <nom> <nombre>` — nombre de joueurs requis avant le compte à rebours automatique (2 par défaut).

Commandes joueur : `/spleef join <nom>`, `/spleef leave`. Un admin peut forcer le lancement avec `/spleef start <nom>` dès 2 joueurs inscrits. Chaque joueur reçoit une pelle en bois ; casser le sol sous les pieds adverses les élimine. Le sol se régénère automatiquement après la partie.

## 7. Configurer le Bedwars

Permission admin : `minigames.bedwars.admin`. Le Bedwars nécessite **au moins 2 équipes** entièrement configurées.

1. `/bedwars create <nom>`.
2. Ajoute chaque équipe : `/bedwars addteam <nom> <équipe> <couleur>` (couleurs valides : `RED`, `BLUE`, `GREEN`, `YELLOW`, `AQUA`, `LIGHT_PURPLE`, `GOLD`, `WHITE`, `GRAY`...).
3. Pour chaque équipe, place un lit dans le monde, regarde-le puis tape `/bedwars setbed <nom> <équipe>` (à moins de 6 blocs).
4. Place-toi au point d'apparition de l'équipe, `/bedwars setspawn <nom> <équipe>`.
5. (Recommandé) Ajoute des générateurs de ressources : place-toi à l'emplacement souhaité, `/bedwars addgenerator <nom> <IRON_INGOT|GOLD_INGOT|DIAMOND|EMERALD>`. Prévois au moins un générateur de fer et d'or par équipe, plus éventuellement un générateur central de diamant.
6. `/bedwars setlobby <nom>` — zone d'attente et de sortie.

Commandes joueur :
- `/bedwars join <nom> [équipe]` — rejoint (équipe assignée automatiquement si non précisée).
- `/bedwars leave`.
- `/bedwars shop` — ouvre la boutique (achats avec le fer/or/diamant ramassés sous les générateurs).
- Un admin peut forcer le lancement avec `/bedwars start <nom>`.

Règles implémentées : chaque équipe respawn ses joueurs tant que son lit est intact ; une fois le lit détruit, la mort suivante élimine définitivement le joueur (passage en spectateur) ; la dernière équipe non éliminée remporte la partie.

## 8. Configurer le Fireball Fight

Inspiré du mini-jeu du même nom sur Minemen Club : chaque joueur reçoit une charge de feu (Fire Charge) à munitions illimitées, la propulse sur les adversaires pour les éjecter d'une plateforme flottante. Aucun dégât réel n'est infligé (les joueurs sont increvables tant qu'ils restent sur la plateforme) — seule une chute élimine.

Permission admin : `minigames.fireball.admin`.

1. `/fireball create <nom>`.
2. Place-toi sur la plateforme de jeu (au niveau du sol), tape `/fireball setfloor <nom>` — ça définit le niveau en dessous duquel un joueur tombé est éliminé.
3. Pour chaque joueur potentiel, place-toi à son point d'apparition et tape `/fireball addspawn <nom>` (autant de fois que le nombre max de joueurs souhaité). Répartis les spawns en cercle ou aux extrémités d'une petite plateforme flottante au-dessus du vide (ou de l'eau/lave selon le style voulu).
4. `/fireball setlobby <nom>` — zone d'attente et de sortie.
5. (Optionnel) `/fireball setminplayers <nom> <nombre>` — nombre de joueurs requis avant le compte à rebours automatique (2 par défaut).

Commandes joueur : `/fireball join <nom>`, `/fireball leave`. Un admin peut forcer le lancement avec `/fireball start <nom>` dès 2 joueurs inscrits. En jeu, clic droit avec la charge de feu pour tirer (rechargement automatique, léger temps de recharge entre deux tirs) ; l'explosion ne casse aucun bloc, elle sert uniquement à repousser les adversaires. Le dernier joueur encore sur la plateforme remporte la partie.

## 9. Permissions

| Permission | Défaut | Usage |
|---|---|---|
| `minigames.parkour` | tous | commandes joueur parkour |
| `minigames.parkour.admin` | OP | créer/configurer un parcours |
| `minigames.spleef` | tous | commandes joueur spleef |
| `minigames.spleef.admin` | OP | créer/configurer une arène spleef |
| `minigames.bedwars` | tous | commandes joueur bedwars |
| `minigames.bedwars.admin` | OP | créer/configurer une arène bedwars |
| `minigames.fireball` | tous | commandes joueur fireball fight |
| `minigames.fireball.admin` | OP | créer/configurer une arène fireball fight |
| `minigames.admin` | OP | définir le hub, générer la map de démo (`/minigames quicksetup`) |

## 10. Limites connues

- **Bedwars ne réinitialise pas automatiquement la carte** (blocs posés/cassés pendant la partie, hors lits). Pour des parties répétées propres, utilise un plugin de sauvegarde/restauration de monde (ex: un module de reset de monde disponible dans AMP, ou restaure une sauvegarde entre les sessions), ou prévois une carte suffisamment grande/résiliente.
- Ce plugin est un point de départ fonctionnel, pas une réplique complète d'Hypixel/Minemen : pas de système de rangs, de cosmétiques, de multi-serveurs (BungeeCord/Velocity), ni d'ascenseur de matchmaking entre plusieurs arènes identiques. Ce sont des évolutions possibles si tu veux aller plus loin.
- Toutes les données (arènes, meilleurs temps de parkour) sont sauvegardées dans `plugins/MiniGamesServer/*.yml` sur le serveur — pense à les inclure dans tes sauvegardes.
