# IronAge - plugin Paper 1.21.11

Verrouille le serveur a l'age de fer : les **10 objets en diamant** (epee, hache, **lance**, pelle, houe,
pioche, casque, plastron, jambieres, bottes) n'existent qu'en **un seul exemplaire chacun**, distribue au
hasard aux joueurs par la console. Plus aucun moyen d'en obtenir d'autres.

Version courante : voir `CHANGELOG.md` (une nouvelle version a chaque modification).

## Ce que le plugin bloque, en permanence
- **Craft** des 10 objets.
- **Stockage** dans les conteneurs : coffres (et doubles), barils, shulker boxes, fours, alambics,
  distributeurs, droppers, entonnoirs, **enderchest**, **toute entite de stockage** (wagon-coffre,
  bateau-coffre, chevaux/anes/mules/lamas charges), **sac (bundle)**, **cadre-objet**, **statue**
  (aussi via distributeur). Exceptions : enclume, table d'enchantement, et le **coffre special**.
- **Loot** : coffres de structures et **vaults des Trial Chambers** (normales et ominous).
- **Entonnoirs** : ni transfert automatique, ni ramassage au sol.
- **Villageois** : un commerce qui vendrait un objet en diamant vend l'equivalent **cuivre**.
- **Despawn au sol, feu et lave** : les objets distribues ne disparaissent jamais ainsi. Un objet en
  diamant **sans le tag d'unicite** qui apparait au sol est supprime (filet de securite).

## Suivi des detenteurs (anonyme)
Aucun message ne dit qui a recu quoi. Le suivi vit dans `plugins/IronAge/` :
- `detenteur-originel.yml` : qui a recu chaque objet au tirage (fige).
- `detenteur-actuel.yml` : qui le possede maintenant (mis a jour a la connexion et toutes les 30 s).

## Commandes
| Commande | Qui | Effet |
|---|---|---|
| `/ironage` | console | distribue les 10 objets (decompte de 10 s affiche aux joueurs) |
| `/ironquick` | console | meme distribution, **sans decompte** |
| `/ironage confirm` | console | confirme la derniere action `/ironage` en attente (expire en 30 s) |
| `/ironage reset` | console | supprime TOUS les exemplaires et remet a zero |
| `/ironage reroll` | console | retire et redistribue au hasard, **enchantements conserves** |
| `/ironage chestgive <joueur>` | console | donne le coffre special (autorise a stocker les objets) |
| `/ironage give <OBJET> <joueur>` | console | (re)donne un objet precis, ex: `DIAMOND_SWORD` |
| `/diamondhoe` | joueur | reroll de la cible de la houe (1 charge) ; `/diamondhoe op` : illimite (OP) |
| `/force give [joueur] [quantite]` | OP / console | splash potion de **Force II** fonctionnelle |
| `/villagermultiplier [valeur]` | OP / console | multiplicateur du prix des livres chez les villageois |
| `/coifeur` | console | active/desactive la reponse "Feur" |
| `/irontest [numero\|reset]` | OP / console | diagnostic : applique une configuration de modules |
| `/ironffa [on\|off\|status\|reset\|revive <joueur>\|steal <n>\|passive]` | OP / console | mode FFA |
| `/jumpmace [status\|on\|off\|cooldown <s>\|windburst <s>]` | OP / console | cooldown des masses |
| `/spawn` | joueurs | teleporte a 0 80 0 (reglable : `spawn-world`, `spawn-x`, `spawn-y`, `spawn-z`) |

Toute action `/ironage` (distribution, reset, reroll, chestgive, give) doit etre confirmee par
`/ironage confirm` dans les 30 secondes.

## Decompte de distribution
`/ironage` puis `/ironage confirm` : un decompte de 10 s s'affiche a l'ecran de tous les joueurs (son de plus
en plus aigu), puis la distribution a lieu. Un titre Minecraft ne peut pas etre agrandi sans resource pack :
les chiffres grossissent par paliers (10 a 7 petits, 6 a 4 moyens, 3-2-1 tres gros avec une decoration qui
s'elargit). Option `countdown-big-digits` : `false` si des joueurs Bedrock voient des carres.

## Houe en diamant (radar)
Clic droit avec la houe : la camera se tourne vers une cible aleatoire (clignement des yeux + particules),
la cible reste la meme tant qu'elle est connectee. Si elle meurt/se deconnecte, nouveau tirage au clic suivant.
Cible invisible ou avec une tete de mob/citrouille : « Cible temporairement introuvable ». Le nombre de
**charges** (`diamondhoe-max-charges`) s'affiche en violet dans le nom de l'objet ; poser la houe + un
bloc de diamant dans une table de craft rend 1 charge (jusqu'au maximum).

## Potions de Force
La **Force II** est interdite : a l'alambic elle ressort en Force I, et toute Force II bue ou lancee est ramenee
a Force I. `/force give` donne une splash potion de Force II **fonctionnelle** (taguee, jamais modifiee).

## Masse et Wind Burst
- Une masse ne peut recevoir **que Wind Burst** (table d'enchantement et enclume).
- **Enclume** : un livre Wind Burst legitime applique son **vrai niveau**, jusqu'a **IV** (le moteur le plafonnerait
  a III). Meme niveau sur la masse et sur le livre = niveau + 1 (plafonne a IV) ; sinon le plus haut des deux.
- Les livres Wind Burst sont retires des loots (coffres, vaults) et des commerces de villageois.
- **Seul moyen d'obtenir un livre Wind Burst** : un **oeuf de dragon** dans une **tailleuse de pierre**, au
  choix **I, II, III ou IV** (l'oeuf est consomme ; le livre porte un tag, tout autre livre est inutilisable).
- **Table d'enchantement** : une masse qui a deja Wind Burst propose **les 3 autres niveaux** (parmi I a IV) ;
  niveaux d'XP requis `windburst-table-costs` (10/20/30 par defaut).
- Les masses sont stockables, **sauf celles qui portent Wind Burst** (memes regles que les objets en diamant).

## Vaults des Trial Chambers rouvrables
Un joueur peut rouvrir une vault avec une autre cle (chaque ouverture consomme une cle). Option
`trial-vaults-reopenable` (module `loot-filter`).

## Mode FFA (`/ironffa`)
Quand le mode est **actif** (`/ironffa` bascule, `/ironffa on|off`) :
- un joueur qui **meurt** est **elimine** : il ne peut plus pvp (ni frapper un joueur, ni etre frappe par un joueur ;
  `ffa-eliminated-protected: false` pour qu'il puisse seulement etre frappe) ;
- il **garde son inventaire et son XP** (rien ne tombe au sol), **sauf** que le **dernier joueur qui l'a frappe**
  (dans les `ffa-attacker-window-seconds` dernieres secondes, 30 par defaut) ouvre un **menu** et choisit
  **2 objets** (`ffa-steal-count`, ou `/ironffa steal <n>`) a lui voler ;
- anti-duplication : le menu n'affiche que des copies, tous les clics y sont annules, et chaque objet est retire
  de la victime puis donne au voleur en une seule operation ;
- `/ironffa status` : etat et elimines ; `/ironffa revive <joueur>` ou `/ironffa reset` : le(s) joueur(s) peuvent de
  nouveau pvp. L'etat est sauvegarde dans `ffa-state.yml`. Les objets en diamant uniques peuvent etre voles.

- **Mode passif** : `/ironffa passive` (ou `passive on|off`) active le FFA **en permanence** (cle `ffa-passive` de `config.yml`, conservee
  apres un redemarrage ou une mise a jour) et **plus personne n'est jamais elimine** : les joueurs elimines sont **ressuscites**
  (d'un coup a l'activation) et un joueur qui meurt perd seulement `ffa-steal-count` objets (2), voles par son dernier attaquant
  via le menu, tout en gardant le reste et en pouvant continuer a pvp. `/ironffa off` est refuse tant que le passif est actif.

## JumpMace (cooldown des masses)
Apres un **coup de masse**, un **cooldown** est applique a **toutes les masses de l'inventaire** au moment ou le
joueur **retouche le sol** (affiche comme celui des ender pearls). La duree est celle de la masse utilisee pour
frapper : `jumpmace-cooldown-seconds` (5 par defaut) ou `jumpmace-windburst-cooldown-seconds` (10 par defaut) si
c'est une masse Wind Burst. Pendant le cooldown, les coups de masse sont annules (un cooldown d'objet ne bloque pas
l'attaque a lui seul). Reglages en jeu, **OP uniquement** : `/jumpmace status|on|off|cooldown <s>|windburst <s>`.
- **Detection du retour au sol** : juste apres un coup, le jeu peut encore signaler le joueur "au sol" alors que Wind
  Burst le projette deja en l'air (faux declenchement). Le plugin exige donc de le **voir decoller, puis redescendre**.
  Un joueur qui ne decolle jamais (coup donne au sol) recoit le cooldown au bout de 0,75 s ; sans sol pendant 15 s
  (elytres...), il est applique quand meme.
- Le cooldown est partage par toutes les masses (c'est le fonctionnement du jeu).

## Bonus Trial Chambers (module `trial-boost`)
- **Heavy core x2** dans les vaults **ominous** : la probabilite vanilla (7,5 % par ouverture, `heavy-core-base-chance`)
  est multipliee par `heavy-core-multiplier` (2 par defaut : 15 %). Multiplicateur <= 1 : aucun bonus.
- **Breeze rods x2** (`breeze-rod-drop-multiplier`) : un breeze en lache le double.
- **Cooldown des trial spawners** (normaux et ominous) : `trial-spawner-cooldown-seconds` (600 par defaut, vanilla 1800 ;
  -1 = vanilla). Applique au chargement des chunks puis toutes les 5 minutes aux chunks charges ; ne fait que baisser.

## Mises a jour : conservation des objets
Les objets en diamant vivent dans le monde et les donnees des joueurs : une mise a jour du plugin n'y touche pas.
- Le nettoyage des objets restants n'a lieu **qu'apres un `/ironage reset`** (cle interne `reset-cleanup-pending`) : un
  `config.yml` recree ou une cle perdue ne peut plus faire disparaitre d'objets.
- `/ironage` **refuse de redistribuer** si des joueurs en ligne portent deja des objets uniques (evite les doublons).
- A **chaque changement de version**, les fichiers de donnees sont copies dans `plugins/IronAge/backups/<ancienne>-vers-<nouvelle>-<date>/`
  (a partir de la 1.6.0 : la premiere sauvegarde aura lieu a la mise a jour suivante).
- Ne renomme pas le plugin : son nom `IronAge` sert de prefixe aux etiquettes invisibles des objets.

## Diagnostic : configurations de test (`/irontest`)
13 modules : 1 `craft-blocking`, 2 `container-blocking`, 3 `loot-filter`, 4 `holder-tracking`, 5 `item-protection`,
6 `villagers`, 7 `hoe`, 8 `feur`, 9 `strength-rule`, 10 `mace-rules`, 11 `ffa`, 12 `jumpmace`, 13 `trial-boost`.
`/irontest <n>` applique a chaud (temporairement) une configuration ; `/irontest reset` revient a `config.yml`.

| N | Configuration |
|---|---|
| 1 | BASE : tout coupe |
| 2 | Test binaire A : modules 2, 4, 6, 8, 10, 12 |
| 3 | Test binaire B : modules 3, 4, 7, 8, 11, 12 |
| 4 | Test binaire C : modules 5, 6, 7, 8, 13 |
| 5 | Test binaire D : modules 9, 10, 11, 12, 13 |
| 6 | CONTROLE : tout actif |
| 7 a 19 | Verification : un seul module actif (7 = module 1, ... 19 = module 13) |

Module fautif d'un probleme = `1 + (A ? 1 : 0) + (B ? 2 : 0) + (C ? 4 : 0) + (D ? 8 : 0)` selon les essais 2 a 5
qui reproduisent le probleme. Si l'essai 1 (tout coupe) le reproduit deja, aucun module n'est en cause. Les
recettes de l'oeuf de dragon restent actives meme si `mace-rules` est coupe (voir `windburst-recipes-enabled`).

## Compiler
Java 21 + Maven : `mvn clean package` dans ce dossier. Jar : `target/ironage-plugin-<version>.jar`, a placer
dans `plugins/` d'un serveur Paper 1.21.11 (ou via GitHub Actions, voir `.github/workflows/build.yml`).
