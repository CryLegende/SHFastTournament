<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHFastTournament

*Mini-tournois automatiques (minage, pêche, combat…) à intervalle aléatoire, avec récompenses du top 3.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

Mini-tournois automatiques (minage, pêche, combat…) à intervalle aléatoire, avec récompenses du top 3.

Utilisé sur : **Opale**.

Chaque serveur lance ses tournois, compte les points en mémoire et garde les victoires dans `wins.yml`.

## Fin d'un tournoi, ce que lit le joueur

Le classement du podium est envoyé à tout le monde. Ensuite, chaque participant connecté lit une ligne sur son **record à ce tournoi** : « Nouveau record ! 1 240 bloc(s) miné(s), contre 1 100 avant. », « Votre record est 1 510 bloc(s) miné(s). », ou à son premier passage « Premier passage sur ce tournoi, votre record est 240 bloc(s) miné(s). ». Un joueur hors du podium qui reçoit la récompense de participation lit avant « Vous finissez 4e avec 1 240 bloc(s) miné(s). ».

Un joueur qui n'a pas joué ne reçoit aucune ligne personnelle.

## Placeholders

| Placeholder | Valeur |
|---|---|
| `%shfasttournament_wins%` | victoires du joueur |
| `%shfasttournament_gains_top1%` (`top2`, `top3`, `participation`) | les gains de `settings.log.rewards`, une ligne par gain (séparés par des virgules, forme `gain-line` de `messages.yml`), pour le lore d'un menu |
| `%shfasttournament_threshold%` | part des points du 3e à atteindre pour la récompense de participation, en % |

Le record est le meilleur score du joueur à **chaque tournoi** (une entrée de `tournaments`, pas un type : mineur de pierre et mineur de fer comptent des choses différentes). Il est gardé dans `records.yml` de ce serveur (uuid, id du tournoi en minuscules, points arrondis) et écrit après chaque fin de tournoi. Un score qui s'affiche comme le record n'est pas un nouveau record. Les textes sont `personal-place`, `record-new`, `record-first` et `record-current` de `messages.yml` ; un texte vide supprime la ligne.

## Gagnant absent, tournoi en attente

- **Joueur récompensé mais absent** à la fin du tournoi : ses récompenses attendent sa prochaine connexion. Chaque commande de `settings.rewards` passe par le modèle `settings.rewards.offline-command` (`%player%`, `%command%`), par défaut `shqueuecommand queue %player% %command%`, la file d'attente de SHCommands. La commande `settings.rewards.offline-title` part avant elles et dit d'où vient la récompense (`%tournament%`, `%place%` = 1er, 2e). `offline-command` vide : les commandes partent tout de suite, et une clé ou un bloc donné à un absent est perdu. La ligne de SHLogs est alors `settings.log.format-offline`.
- **`start <id> queue`** pendant un autre tournoi : il part à la fin de celui en cours, `settings.queue-delay` secondes après (10 par défaut), avant tout tournoi automatique. Plusieurs tournois peuvent attendre, dans l'ordre des demandes, chacun une seule fois ; `status` les liste. Si rien ne tourne, il part tout de suite. L'attente ne survit pas à un redémarrage.

## Mi-temps

À la moitié du tournoi (`settings.halftime.at`, en % de la durée, 50 par défaut), chaque participant connecté reçoit, à lui seul, une ligne : le nombre de participants et sa place (« Mi-temps ! 12 participants en lice, vous êtes 3e. »). Les joueurs qui n'ont pas encore marqué n'en reçoivent pas. Jamais un score, un écart ou les points du premier : la quantité à faire pour monter reste inconnue. `settings.halftime.enabled: false` coupe le message, le texte est `halftime` de `messages.yml` (vide = aucune ligne) et le son `settings.sounds.halftime`.

## Logs

Chaque récompense donnée en fin de tournoi est écrite dans SHLogs, dans le fichier `recompenses` : une ligne par joueur, avec le tournoi, la place et la récompense. Le fichier, le texte de la ligne et le texte de chaque récompense se règlent dans `settings.log`. Sans SHLogs, la ligne est écrite dans la console.

## Tournois JUMP

`type: JUMP` compte les vrais sauts (événement de saut de Paper), pas les montées d'escaliers ou de dalles, ni le vol.
Un saut ne compte que si le joueur est en survie ou en aventure, ne vole pas, ne plane pas, n'est ni sur une monture,
ni dans l'eau, ni sur une échelle, s'il a un bloc sous les pieds et si sa montée reste celle d'un saut (rebonds sur
slime, souffle et canons ne comptent pas). Deux sauts comptés d'un même joueur sont espacés d'au moins
`settings.jump.min-interval-ticks`. Les réglages sont dans `settings.jump` et suivis par `reload`.

## Tournois WALK, CRAFT et classement

- `type: WALK` donne un point par bloc franchi à pied : rien ne compte en vol, en planeur, sur une monture, dans un véhicule ni
  porté par l'eau. Revenir sur l'un des 8 derniers blocs quittés ne compte pas : un va-et-vient sur la ligne entre deux blocs ne
  rapporte rien, un demi-tour coûte 4 points, un tour de piste n'en coûte aucun.
- `type: CRAFT` compte les objets réellement fabriqués. Un clic sur le résultat qui ne fabrique rien (objet incompatible
  au curseur, case de destination occupée, inventaire plein, double clic) ne compte pas. Avec un clic majuscule, le total est
  celui du jeu : autant de fabrications que la plus petite pile de la grille, tant qu'un objet entre encore dans l'inventaire
  (le reste de la dernière fabrication tombe au sol et compte). Ctrl+Q sur le résultat compte tout ce que la grille permet.
- À égalité de points, la meilleure place va au joueur arrivé le premier à ce score. Les points se comparent arrondis, comme
  ils s'affichent : quelques dixièmes de dégâts ne départagent personne. C'est le même ordre pour le rang de la boss bar,
  `status`, la mi-temps, le podium, les récompenses et la victoire comptée.
- `boss-bar` accepte `BLUE`, `GREEN`, `PINK`, `PURPLE`, `RED`, `WHITE` et `YELLOW` (le jeu n'a pas d'autre couleur). Une autre
  valeur donne une barre blanche et un avertissement dans la console à chaque chargement de la config.
- `wins.yml` et `records.yml` sont écrits hors du fil principal, par un fichier temporaire puis un remplacement : un arrêt
  en pleine écriture ne les coupe jamais. Rendu illisible par une faute à la main, un de ces fichiers est gardé sous le nom
  `<fichier>.illisible`, jamais écrasé.

## Joueurs actifs, dégâts, casses des enchants et pêche

- **`settings.minimum-players` compte les joueurs actifs**, pas les joueurs en ligne : un joueur inactif ou en vanish ne compte pas.
  Le joueur est inactif quand le placeholder de `settings.active-players.idle-placeholder` (lu par PlaceholderAPI pour lui, un
  nombre de secondes) dépasse `max-idle-seconds`. Avec `%shplaytime_inactif_secondes%` et 300, c'est l'horloge d'inactivité de
  SHPlaytime : un pas, une rotation, un message, un bloc cassé ou un poisson pêché la remettent à
  zéro, donc un mineur immobile devant son générateur compte. Un placeholder vide compte tous les joueurs ; un placeholder qui
  n'existe pas ou ne donne pas un nombre n'exclut personne (un avertissement est écrit une fois dans la console). Le vanish est la métadonnée `vanished` que posent les plugins de vanish
  (`ignore-vanished`). Le compte à rebours du prochain tournoi n'est annulé que si le nombre reste insuffisant pendant
  `grace-seconds`, et le tournoi ne part que s'il y a encore assez de joueurs actifs à l'heure du tirage.
- **Tournois `MAKE_DAMAGE`** : avec `settings.damage.cap-to-health: true`, un coup compte au plus la vie qu'il reste à la cible
  avant lui, armure et absorption déduites (les points sont la vie réellement retirée). Une cible sans vie (cadre, wagonnet,
  bateau) ne rapporte rien. `false` compte les dégâts du coup, sans plafond. Seuls les coups comptent, pas les flèches.
- **Tournois `TAKE_DAMAGE`** : la vie perdue, jamais plus que celle qui restait au joueur (`/suicide` ne fait pas gagner).
- **Tournois `KILL_ENTITY`** : un coup qui tue plusieurs créatures d'une pile WildStacker (Boucher, gros dégâts) rapporte
  1 point. Avec `settings.kills.count-stacks: true`, il rapporte un point par créature morte. Les créatures tuées une à une
  comptent toujours chacune.
- **`ignore-plugin-breaks: true`** (par tournoi `BLOCK_BREAK` ou `CROPS_BREAK`) : seul le coup du joueur compte, pas les blocs
  qu'un autre plugin casse en plus (zone d'une houe, arbre abattu d'un coup). Le jeu émet exactement un `BlockBreakEvent` pour le
  coup d'un joueur ; un plugin qui casse d'autres blocs doit émettre un événement dérivé. SHEnchants le fait avec
  `break-events: typed` : sans cela, ces casses comptent comme celles du joueur.
- **`wait-multiplier`** (par tournoi `FISHING`) : facteur de l'attente avant la touche pendant le tournoi, `0.75` = un
  quart d'attente en moins. Il s'applique au lancer, sur l'attente qui reste une fois l'Appât de la canne et les réglages des
  autres plugins déduits : une canne Appât III gagne la même part qu'une canne nue, jamais une touche immédiate. Rien n'est gardé après le tournoi : le lancer suivant repart des valeurs du jeu.
- **Règles affichées** : une ligne sous l'annonce du début (et à la connexion d'un joueur pendant le tournoi) dit ce qui change
  (`note-plugin-breaks`, `note-fishing-speed`, `note-damage-cap` de `messages.yml`). Une ligne laissée vide ne part pas : `note-plugin-breaks` et `note-damage-cap` sont vides sur SkyHand, ces règles vont de soi ou embrouillent.

## Ce qui compte : objective et blacklist

- Des noms du jeu séparés par des virgules (`STONE,COBBLESTONE`), ou une famille entière entre guillemets : `'#logs'` (bûches),
  `'#leaves'` (feuilles), `'#skeletons'` (squelettes). Une famille suit le jeu : un nouveau bois y entre tout seul.
- Un nom qui n'existe pas, un type inconnu ou un `objective` oublié est dit dans la console au démarrage et à chaque `reload`.
- **Tournois `BLOCK_BREAK`** : un bloc posé pendant le tournoi ne rapporte rien quand il est cassé, même poussé par un piston ou
  tombé plus bas (sable, gravier).

## Tournois PLACEHOLDER et commandes de début et de fin

- `type: PLACEHOLDER` : les points d'un joueur sont ce que gagne le placeholder `objective` pendant le tournoi
  (exemple : `'%cookieclicker_clickerclicks%'`). Il est lu chaque seconde pour chaque joueur connecté (et au début du
  tournoi) ; la première lecture sert de départ. Un nombre au format `1,234,567`, `1 234 567` ou coloré est lu ; une
  valeur illisible (`N/A`, placeholder inconnu) ou qui baisse ne retire rien. Une reconnexion repart d'une nouvelle
  lecture : ce que le joueur a gagné ailleurs entre-temps ne compte pas ici. `worlds-blacklist` ne s'applique pas.
  Demande PlaceholderAPI.
- `start-commands` / `end-commands` : commandes console lancées au début et à la fin du tournoi, sur chaque serveur qui le
  suit. `%seconds%` = secondes restantes (une commande de début peut ainsi s'arrêter d'elle-même), `%tournament%` = id.
  Les commandes de fin partent une seule fois, que le tournoi se termine, soit arrêté (`stop`), remplacé (`start ...
  force`) ou que le plugin s'arrête.
- Exemple, le tournoi `Cookie-mobile` : `PLACEHOLDER` sur les clics du Cookie Clicker, avec
  `shcookieclicker moving %seconds%` au début et `shcookieclicker moving off` à la fin (le cookie change de place
  tous les 3 clics : il faut viser, un autoclic ne marque rien).

## Dépendances

- Optionnelles : `PlaceholderAPI` (tournois `PLACEHOLDER`, joueurs AFK), `SHLogs`, `WildStacker` (tournois `KILL_ENTITY` avec `settings.kills.count-stacks: true` : une pile tuée d'un coup compte chacune de ses créatures ; par défaut, et sans WildStacker, un coup mortel vaut 1 point)

## Commandes

Les caisses et le KOTH l'appellent par son alias `/tournament`, ou par `shfasttournament:tournament custom ...`. Sans argument, la commande affiche les sous-commandes que l'expéditeur a le droit d'utiliser ; elle marche depuis la console.

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/shfasttournament start <id> [force\|queue]` | `/tournament` | Démarre un tournoi. Si un autre tourne : `force` l'arrête, `queue` attend sa fin. | `shfasttournament.admin.start` |
| `/shfasttournament stop` | `/tournament` | Arrête le tournoi en cours. Un tournoi en attente part ensuite. | `shfasttournament.admin.stop` |
| `/shfasttournament pause <minutes>` | `/tournament` | Aucun tournoi ne part tout seul pendant ce temps (soirée, spectacle). Celui qui tourne finit, ceux en attente partent après. `0` arrête la pause. | `shfasttournament.admin.pause` |
| `/shfasttournament info` | `/tournament` | Liste les tournois activés. | `shfasttournament.admin.info` |
| `/shfasttournament status` | `/tournament` | Statut du tournoi en cours et tournois en attente. | `shfasttournament.admin.status` |
| `/shfasttournament custom <objective> <joueur>` | `/tournament` | Ajoute un point au joueur si le tournoi en cours est de type `CUSTOM` et a ce mot en `objective` (`BOX`, `ROI`…). Sinon rien ne se passe, et un membre du staff lit pourquoi. | `shfasttournament.admin.custom` |
| `/shfasttournament reload` | `/tournament` | Relit `config.yml` et `messages.yml` (réglages, récompenses, tournois). Un tournoi en cours finit avec ses anciennes définitions ; si un fichier est invalide, l'ancienne configuration reste active ; `wins.yml` n'est pas touché. | `shfasttournament.admin.reload` |

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shfasttournament.admin` | Toutes les commandes d'administration. | `op` |
| `shfasttournament.admin.start` | `/shfasttournament start`. | `op` |
| `shfasttournament.admin.stop` | `/shfasttournament stop`. | `op` |
| `shfasttournament.admin.pause` | `/shfasttournament pause`. | `op` |
| `shfasttournament.admin.info` | `/shfasttournament info`. | `op` |
| `shfasttournament.admin.status` | `/shfasttournament status`. | `op` |
| `shfasttournament.admin.custom` | `/shfasttournament custom`. | `op` |
| `shfasttournament.admin.reload` | `/shfasttournament reload`. | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHFastTournament/
├── <a href="src/main/resources/config.yml">config.yml</a>
├── <a href="src/main/resources/messages.yml">messages.yml</a>
├── wins.yml       victoires de chaque joueur (créé par le plugin)
└── records.yml    meilleur score de chaque joueur à chaque tournoi (créé par le plugin)
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
