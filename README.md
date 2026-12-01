<div align="center">

# 🎲 No Game No Life UHC

**A Minecraft UHC where bloodshed is forbidden and everything is decided by games.**
29 roles · 14 mini-games · role cards with pictures · hidden items · a final *Love Fight* arena

[![CI](https://github.com/NicolasLasch/NGNLUHC/actions/workflows/ci.yml/badge.svg)](https://github.com/NicolasLasch/NGNLUHC/actions/workflows/ci.yml) [![Release](https://img.shields.io/github/v/release/NicolasLasch/NGNLUHC?include_prereleases)](https://github.com/NicolasLasch/NGNLUHC/releases) ![Minecraft](https://img.shields.io/badge/Minecraft-1.21.4-62b47a) ![Server](https://img.shields.io/badge/Purpur%20%2F%20Paper-required-blueviolet) ![Java](https://img.shields.io/badge/Java-21-orange) ![Roles](https://img.shields.io/badge/roles-29-ff69b4)

[**Download**](https://github.com/NicolasLasch/NGNLUHC/releases) · [Server setup](docs/SERVER_SETUP.md) · [Design document (French)](https://docs.google.com/document/d/1blBPdmT5l3AH29eRe4WNXCGbC-yFB59FCwmSEmxozhI/edit?usp=sharing) ·
[Testing guide](docs/TESTING.md) · [Role reference](#-roles) · [Setup for a meetup](#-running-a-meetup--a-long-game)

![Role cards](docs/images/cards-gallery.png)

</div>

---

## Table of contents
1. [Quick start](#-quick-start)
2. [How a game works](#-how-a-game-works)
3. [Role cards](#-role-cards--pictures)
4. [Running a meetup / a long game](#-running-a-meetup--a-long-game)
5. [Commands](#-commands)
6. [Roles](#-roles)
7. [Mini-games](#-mini-games)
8. [Worlds](#-worlds)
9. [Special items](#-special-items)
10. [Configuration](#-configuration)
11. [Customising the cards](#-customising-the-cards)
12. [Building](#-building)

---

## 🚀 Quick start

1. Download from the [**Releases**](https://github.com/NicolasLasch/NGNLUHC/releases) page either `NoGameNoLifeUHC-server-<version>.zip` (a ready-to-run server: run `setup.sh`, accept the EULA, `start.sh`) or just `NoGameNoLifeUHC-<version>.jar` to drop in `plugins/` of a **Purpur / Paper 1.21.4** server (Java 21). No other plugin is required. Details: [docs/SERVER_SETUP.md](docs/SERVER_SETUP.md).
2. Start the server once: the lobby, the mini-game world and the arena world are created automatically (the arena generates a small tower city if you do not provide a map — see [Worlds](#-worlds)).
3. Decide how players get the **role card resource pack** (section [Role cards](#-role-cards--pictures)). Without it the cards are shown as plain text.
4. Everybody joins, then as an operator: `/ngnl start`. That is all — the plugin handles the rest.

> Minimum number of players: `game.minimum_players` (default 4). For a solo test see [docs/TESTING.md](docs/TESTING.md).

---

## 🧭 How a game works

```mermaid
flowchart LR
    L([Lobby]) -- "/ngnl start" --> M1
    subgraph Mining world
    M1["Episode 1<br/>mining, no PvP"] --> M2["Episode 2<br/>roles revealed + PvP on"]
    M2 --> M3["Episodes 3...<br/>kills → mini-game duels"]
    end
    M3 -- "alive players ≤ threshold (default 8)" --> A
    subgraph Arena world
    A["LOVE FIGHT<br/>Love Gun, finale powers,<br/>shrinking border"]
    end
    A -- "one player / one allied team left" --> E([Winners announced → lobby])
```

| Step | What happens |
| --- | --- |
| **Lobby** | Quartz platform. PvP and damage are off. |
| **Episode 1** (20 min) | Everybody is scattered in a fresh mining world. Mine, craft, hunt for the hidden items. |
| **Episode 2** | Roles and factions are given: a **card pops up** for each player. PvP is enabled. |
| **Kills = mini-games** | A lethal hit never kills. The two players are pulled into a **mini-game duel**. If the PvP winner loses the game he loses **3 max hearts**, if the PvP loser loses he loses **5**. At 0 hearts: eliminated (only the dead player's **role** is announced, never his name). Falls, lava and mobs can't kill you either — you stay at 1 heart. |
| **50–80 min** | The approximate position of **Nina Clive**, guardian of the *Aka Si Anse*, is announced. |
| **Arena** | When few enough players remain (`arena_player_threshold`, default 8) everybody is teleported to the arena. Traditional weapons are disabled, everyone gets the **Love Gun**, every role unlocks its **finale powers** and the border shrinks. |
| **End** | The last player — or the last allied team (duo / `/alliance`) — wins. Everybody returns to the lobby, the mining world is regenerated. |

---

## 🃏 Role cards & pictures

When roles are revealed, every player sees a **popup card** with a picture and the explanation of his role. It has two pages (front: the portrait card, back: the **"Fiche de rôle"** with the mining-phase and finale powers, durations, cooldowns and conditions). **Click the card to turn it over**, close it with `ESC` and reopen it any time with **`/role`**.

![Card example: the powers sheet of Sora](docs/images/card-example.png)

<details>
<summary><b>How it is displayed (and what it looks like in game)</b></summary>

![Popup mock-up](docs/images/popup-mockup.png)

*Mock-up: the real popup is a 6-row chest window with the card drawn over it. A click anywhere on the card flips it.*

* The front is **2×2 tiles of 512 px** (1024×1024), the back sheet **4×2 tiles of 512 px** (2048×1024). The plugin opens an inventory whose **title** is made of custom font characters; the resource pack tells Minecraft that each character is one tile. No mod and no shader is needed.
* **Your own artwork:** put the five character sheets in `tools/portrait_sheets/` (`sheet1.png` … `sheet5.png`, 3×2 grids, see `tools/slice_portrait_sheets.py`) or one `tools/portraits/<ROLE>.png` per role, then run `python3 tools/generate_resourcepack.py`. The texts live in `tools/cards_data.py`.
* Players who did not load the pack get a **text card** instead (name, faction, objective, powers).
</details>

### Getting the pack to your players — choose one

| Option | How |
| --- | --- |
| **A. Built-in host** (easiest) | `resourcepack.self-host.enabled: true`, `public-host: your.ip.or.domain`, open TCP port `8123` (or change it). The plugin serves the pack bundled in the jar. |
| **B. Your own URL** | Upload `NGNL-ResourcePack.zip` (also at `src/main/resources/resourcepack/`) anywhere with a direct link (GitHub release, your web server…) and set `resourcepack.url` (+ `resourcepack.sha1`). |
| **C. `server.properties`** | You can also use the vanilla `resource-pack=` / `resource-pack-sha1=` fields. |

The pack is sent on join (`send-on-join`) so it is loaded before the roles appear. Set `required: true` to kick players who refuse it.

---

## 🎪 Running a meetup / a long game

### Before the day
- [ ] **Hardware**: 4 GB RAM minimum, 6–8 GB for 15+ players; `view-distance=8`, `simulation-distance=6` in `server.properties`.
- [ ] **Voice**: the game is designed to be played on **Mumble** (no text chat talk). Prepare a channel and, if you want, a muted lobby. Only some duos may message each other (`/duo message`, once per episode).
- [ ] **Pack hosting** tested from a player machine (option A needs the port reachable from outside).
- [ ] **Whitelist** (`whitelist on`) and op only the organisers.
- [ ] **Pre-generate the mining world** to avoid lag while everybody mines: the world is recreated right after each game (`destroy_worlds_after_game: true`), so as soon as a game ends (or at server start) run [Chunky](https://modrinth.com/plugin/chunky) on `ngnl_mining` with radius = `mining_world_border_size`. Use `world.generation.mining_seed` if you want the same map for several sessions.
- [ ] Do a **dry run** with 2–3 friends using the [testing guide](docs/TESTING.md).

### Recommended settings

| | Quick demo (4–6 players, ~30 min) | **Meetup (10–16 players, 2–3 h)** | Long game (20+ players, 4 h+) |
| --- | --- | --- | --- |
| `game.episode_length` | 5 | **20** | 20–25 |
| `game.arena_player_threshold` | 3 | **8** | 8–10 |
| `game.minimum_players` | 4 | 8 | 12 |
| `world.mining_world_border_size` (radius) | 300 | **1000** | 1500 |
| `game.aka_si_anse_appear_time` | 15 (announced 5–35 min) | **60** (50–80 min) | 70 |
| `arena.initial-border-size` / `final-border-size` | 150 / 40 | **300 / 50** | 400 / 50 |
| `arena.border-shrink-interval` (s) | 60 | **120** | 120 |

Change a value with `/ngnladmin config <name> <value>`, in `config.yml`, or with the GUI `/ngnlconfig` (only while no game is running; `/ngnl reload` re-reads the file).

### Timeline of a typical 16-player meetup
| Time | Event |
| --- | --- |
| 0:00 | `/ngnl start`, scatter, episode 1 (no PvP) |
| 0:20 | Episode 2: **roles revealed**, PvP on |
| 0:40 – 1:00 | First duels / mini-games, shop purchases (`/shop` for Imanity) |
| 0:50 – 1:20 | **Nina Clive** position announced (Aka Si Anse) |
| 1:30 – 2:00 | ≤ 8 players → **arena**, finale powers |
| ~2:15 | Winners announced |

### During the game — organiser cheat-sheet
| I want to… | Do |
| --- | --- |
| Follow the state | `/ngnl info`, the scoreboard |
| Skip to the arena | `/ngnl forcearena` (during the mining phase) |
| Stop a game | `/ngnl stop` or `/ngnladmin end` |
| Give a specific role (testing) | `/ngnl setrole <player> <ROLE>` |
| Hurt a player for a test | `/forcekill <player> [hearts]` |
| Rules reminder to players | `/role`, `/minigame help` |

### Good to know (avoids surprises)
- Only the **role** of a dead player is announced. **Holou** may hide even that from everybody but himself.
- A player who disconnects stays alive (and keeps his role and hearts); he can rejoin, but he is exposed while offline, so ask players not to leave.
- Deleting the mining world on game end is automatic: never put builds in `ngnl_mining`.
- Want your own Love Fight map? Put it in `ngnl_arena_city/` (world folder) before the first start.

---

## ⌨️ Commands

| Command | Who | Description |
| --- | --- | --- |
| `/ngnl start` · `stop` · `info` · `roles` · `forcearena` · `setrole <player> <role>` · `reload` · `settings` (opens the config menu) · `settings <name> <value>` | OP | Game administration |
| `/ngnl minigame <TYPE> <p1> <p2>` · `/ngnl minigame end <player>` | OP | **Try any mini-game** with two players (test mode: no hearts lost, no reward) |
| `/ngnladmin` (`/ngadmin`) `start\|end\|startarena\|config …` | OP | Alternative admin command |
| `/ngnlconfig` | OP | Configuration GUI |
| `/role` (`/r`) | all | Reopen your **role card** |
| `/alliance <player>` · `/alliance accept <player>` · `/alliance break` | solo roles | Form an alliance (not Think Nirvalen) |
| `/challenge <player> <wager>` · `/rps` | all | Rock-paper-scissors challenge (diamonds, XP, info or hearts) |
| `/pledge <player> <terms>` | all | Binding agreement during the mining phase |
| `/duo message <text>` | duos | One private message per episode |
| `/shop` | Imanity | Buy special items |
| Role commands | role | `/substitute` `/acceptsub` `/bonus` (Sora/Shiro), `/duo cancel` (Makoto), `/duo choosegame` (Stéphanie), `/duo together` (Kurami/Feel), `/duo joincorone` `/duo joinriku` (Nonna), `/duo joinmiko` (Izuna), `/heal` (Riku), `/forest` (Kainas), `/teleport <p1> <p2>` (Holou), `/rite <1\|2>` (Think) |

---

## 🎭 Roles

29 roles in 7 factions — 8 duos and 13 solos. *Teto* is an **Old Deus** (the design document lists him in two factions; the Suniaster rule and the artwork make him a god). Solos may team up with `/alliance`. The text below is exactly what is written on the cards (French).

<!-- roles:start -->

<details>
<summary><b>🔴 Imanity</b> — 7 rôles · avantage : `/shop` : objets spéciaux contre émeraudes / or</summary>

#### Sora (duo avec Shiro)
*Gagner avec Shiro.*

**Minage**
- **Relais de Shiro** : Au lancement d'un mini-jeu, tu as 30 secondes pour demander à Shiro de jouer à ta place.
- **Identité et position** : Tu connais l'identité et la position de Shiro dès le début de la partie.

**Finale**
- **Couronne** : Fais apparaître 5 clones autour de toi. *(durée 10 s, recharge 20 min)*
- *Distance avec shiro* — À 30 blocs ou moins : Résistance + Vitesse
- *Distance avec shiro* — À plus de 30 blocs : Faiblesse

#### Shiro (duo avec Sora)
*Gagner avec Sora.*

**Minage**
- **Bonus pour Sora** : Au lancement d'un mini-jeu, tu peux donner un bonus à Sora (2 fois par partie).
- **Identité et position** : Tu connais l'identité et la position de Sora dès le début de la partie.

**Finale**
- **Couronne** : Fais apparaître 5 clones autour de toi. *(durée 10 s, recharge 20 min)*
- *Distance avec sora* — À 30 blocs ou moins : Résistance + Vitesse
- *Distance avec sora* — À plus de 30 blocs : Faiblesse

#### Stéphanie Dola (duo avec Makoto)
*Gagner avec Makoto.*

**Minage**
- **Choix du mini-jeu** : 1 fois par partie, tu choisis le mini-jeu que tu joues (uniquement si tu as gagné le PvP).
- **Vitesse I** : Tu as l'effet Vitesse I pendant les mini-jeux Parkour et The Floor Is Lava.

**Finale**
- **Love Gun** : Touche un joueur avec le Love Gun pour le mettre à 6 cœurs. *(durée 30 s, recharge 10 min)*

#### Makoto Dola (duo avec Stéphanie)
*Gagner avec Stéphanie.*

**Minage**
- **Défaite annulée** : 1 fois par partie, tu peux annuler une défaite en mini-jeu.
- **Aucun effet** : Tu ne possèdes aucun effet pendant les mini-jeux.

**Finale**
- **Alliance automatique** : Si Stéphanie meurt, tu es automatiquement allié avec le joueur qui a gagné le plus de mini-jeux.

#### Riku Dola (duo avec Schwi)
*Gagner avec Schwi.*

**Minage**
- **Cœur bonus** : Chaque mini-jeu gagné te rapporte 1 cœur en plus.
- **Retour de Schwi** : Si tu survis 5 minutes après la mort de Schwi, elle réapparaît à côté de toi : vous perdez 3 cœurs chacun.

**Finale**
- **Rage de Riku** : Si Schwi est à moins de 3 cœurs, tu obtiens Force II. *(durée 30 s)*
- **/heal** : Donne 2 de tes PV à Schwi. Utilisation illimitée.

#### Corone Dola (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Identité de Riku** : Tu connais l'identité de Riku dès le début de la partie.
- **Régénération** : Aucun avantage en mini-jeu, mais tu as la régénération automatique durant cette phase.

**Finale**
- **Œil de Corone** : Tu vois 179 Ghost même s'il est invisible.
- *Si ivan meurt* — Nonna peut te rejoindre : Vitesse I pour vous deux
- *Si ivan meurt* — Si tu es en alliance : Mieux vaut trahir ton ennemi

#### Einzig (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Identité de Sora** : Au début de la partie, tu connais l'identité de Sora.
- **Aucun avantage** : Tu ne disposes d'aucun avantage durant les mini-jeux.

**Finale**
- **Deux vies** : Tu possèdes deux vies lors de la finale.
- *Tes deux vies* — 1re vie : homme faible : Faiblesse II et 10 cœurs
- *Tes deux vies* — 2e vie : après ta mort : Force et 8 cœurs
- *Si tu tues riku dola* — Tu rejoins le camp de sora

</details>

<details>
<summary><b>🟣 Flügel</b> — 2 rôles · avantage : Bibliothèque cachée (table d'enchantement) utilisable 1 fois par partie</summary>

#### Jibril (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Régénération** : Tu as la régénération automatique durant cette phase.
- **Aucun avantage** : Tu ne disposes d'aucun avantage durant les mini-jeux.

**Finale**
- **Livre des 18 ailes** : Déclenche une catastrophe aléatoire : explosion nucléaire, cascade de lave, cratère ou zone radioactive. Tu ne subis aucun dégât de tes catastrophes. *(recharge 20 min)*

#### Azriel (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Détection des Flügel** : Tu détectes les mouvements des Flügel dans un rayon de 50 blocs.
- **Copie** : 1 fois par épisode, tu copies temporairement une capacité d'un autre Flügel.

**Finale**
- **Zone anti-vol** : Crée une zone où le vol est désactivé. *(durée 30 s, recharge 20 min)*

</details>

<details>
<summary><b>🟠 Werebeasts</b> — 3 rôles · avantage : Flèche de détection anonyme (40 blocs)</summary>

#### Izuna Hatsuse (duo avec Ino)
*Gagner avec Ino.*

**Minage**
- **Cécité** : Tu infliges l'effet Cécité à ton adversaire pendant le mini-jeu Bloc Party.

**Finale**
- **Vitesse II** : Tu as l'effet Vitesse II ainsi qu'une flèche qui te guide vers Ino.
- *Si ino meurt* — Couronne : 5 clones : 10 s, rechargée toutes les 20 min
- *Si ino meurt* — Rejoindre miko : 5 min de Faiblesse II (tu ne peux plus te battre)

#### Ino Hatsuse (duo avec Izuna)
*Gagner avec Izuna.*

**Minage**
- **Ralentissement** : Tu infliges l'effet Lenteur à ton adversaire pendant les mini-jeux TNT Run et Splegg.

**Finale**
- **Bouclier Hatsuse** : Protège Izuna : elle est invincible, invisible et incapable de frapper. *(durée 30 s, recharge 20 min)*
- *Si izuna meurt* — 10 secondes de force ii : Tue son meurtrier : elle réapparaît
- *Si izuna meurt* — Si tu échoues : Tu meurs avec elle

#### Plum (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Dhampir** : Tu prospères dans l'obscurité et vois le contour des joueurs dans le noir.
- **Dispositifs d'écoute** : Jusqu'à 3 dispositifs enregistrent les conversations proches. 20 % de risque d'être repéré à moins de 5 blocs.

**Finale**
- **Sort de cécité** : Jette un sort de cécité temporaire sur tes ennemis. *(recharge 15 min)*

</details>

<details>
<summary><b>🔵 Ex-Machina</b> — 3 rôles · avantage : +1 drop sur les minerais</summary>

#### Schwi Dola (duo avec Riku)
*Gagner avec Riku.*

**Minage**
- **Agilité** : Tu as Vitesse et Saut amélioré dans TOUS les modes de jeu.
- **Tristesse** : Si Riku meurt, tu meurs également de tristesse.

**Finale**
- **Force réduite** : Tu as l'effet Force (nerf) pendant toute la finale.
- **Alliance** : Révèle tous les ennemis à moins de 30 blocs grâce à l'effet Glowing. *(recharge 10 min)*

#### Shi (duo avec Kū)
*Gagner avec Kū.*

**Minage**
- **Santé partagée** : Tu partages ta santé avec Kū, mais vous devez tous deux être éliminés pour perdre.
- **Analyse** : Tu analyses les mini-jeux passés pour obtenir un avantage.

**Finale**
- **Zone de sécurité** : Crée une zone temporaire où aucun dégât ne peut être infligé. *(recharge 20 min)*

#### Kū (duo avec Shi)
*Gagner avec Shi.*

**Minage**
- **Santé partagée** : Tu partages ta santé avec Shi, mais vous devez tous deux être éliminés pour perdre.
- **Scanner** : Tu détectes les objets spéciaux dans un rayon de 30 blocs.

**Finale**
- **Réparation** : Répare instantanément tout l'équipement de ton allié. *(recharge 20 min)*

</details>

<details>
<summary><b>🟢 Elves</b> — 5 rôles · avantage : +1 niveau sur les enchantements</summary>

#### Kurami Zell (duo avec Feel)
*Gagner avec Feel.*

**Minage**
- **Mini-jeu à deux** : 1 fois par partie, tu joues un mini-jeu avec Feel. En cas de défaite, vous tombez tous deux à 5 cœurs.
- **Deux morts** : Tu disposes de deux morts possibles pendant le Dés à coudre et le Bloc Party.

**Finale**
- **Oracle Card** : Téléporte 2 joueurs l'un à l'autre s'ils ne sont pas en combat. *(recharge 20 min)*
- *Attention* — 20 % de risque : D'être téléportée à la place de l'un d'eux

#### Feel Nilvalen (duo avec Kurami)
*Gagner avec Kurami.*

**Minage**
- **Mini-jeu à deux** : 1 fois par partie, tu joues un mini-jeu avec Kurami. En cas de défaite, vous tombez tous deux à 5 cœurs.
- **Deux morts** : Tu disposes de deux morts possibles pendant l'Anvil Rain et The Floor Is Lava.

**Finale**
- **Oracle Card** : Téléporte-toi auprès de Kurami, invisible. *(durée 30 s, recharge 20 min)*

#### Fiel (duo avec Chlammy)
*Gagner avec Chlammy.*

**Minage**
- **Illusions** : 1 fois par épisode, tu crées une illusion pour induire tes ennemis en erreur.
- **Identité et position** : Tu connais l'identité et la position de Chlammy dès le début de la partie.

**Finale**
- **Déguisement** : Prends temporairement l'apparence d'un autre joueur. *(durée 30 s, recharge 15 min)*

#### Chlammy (duo avec Fiel)
*Gagner avec Fiel.*

**Minage**
- **Lecture d'esprit** : 1 fois par épisode, tu lis l'esprit d'un joueur pour connaître son inventaire.
- **Identité et position** : Tu connais l'identité et la position de Fiel dès le début de la partie.

**Finale**
- **Anticipation** : Anticipe les mouvements d'un adversaire et lui inflige Lenteur. *(durée 20 s, recharge 15 min)*

#### Think Nirvalen (solo)
*Gagner en solo, sans alliance.*

**Minage**
- **Aka Si Anse** : Au début de la partie, tu connais la position de l'Aka Si Anse.
- **Cœur par kill** : Chaque kill te rapporte 1 cœur supplémentaire.

**Finale**
- **Rite de rupture · /rite 1** : Tu deviens invisible et tu voles. Fin au premier dégât donné ou reçu : pas de résistance à la chute ! *(durée 2 min, usage 1 fois)*
- **Rite de lévitation · /rite 2** : Lévitation 20 sur un joueur. Parfait pour prendre la fuite. *(durée 5 s, usage 1 fois)*

</details>

<details>
<summary><b>🟤 Old Deus</b> — 5 rôles · avantage : −30 % de dégâts PvE / environnement</summary>

#### Artosh (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Schwi ?** : Tu connais Schwi au début de la partie, avec 40 % de chance que l'information soit fausse.
- **Fureur** : Tu as l'effet Force pendant 5 minutes après chaque kill.

**Finale**
- **18 Ailes** : Des élytres pour planer entre les bâtiments et trouver tes ennemis.
- **Lame de l'Infini** : Tue et fait exploser les joueurs à moins de 5 blocs ayant moins de 2 cœurs : +1 cœur par kill. *(recharge 10 min, si kill instantané)*
- *Attention* — Dégâts de jibril : Comptés doubles sur toi

#### Ōkein (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Premier blessé** : Tu connais le rôle de la première personne à prendre des dégâts (cela peut être toi).
- **Forge et feu** : À l'annonce du rôle : une enclume, 200 niveaux, Résistance au feu et un livre Flame. Seul rôle à pouvoir utiliser le feu.

**Finale**
- **Marteau de destruction** : Fait tomber des enclumes sur 5×5 blocs : chacune retire 4 cœurs au joueur touché. *(recharge 15 min, si kill 5 min)*
- *Attention* — L'eau te blesse : 1 cœur par seconde

#### Kainas (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Première régénération** : Tu connais le rôle de la première personne à obtenir la régénération (cela peut être toi).
- **/forest** : Un inventaire te donne tout ce qui est végétal à l'infini.

**Finale**
- **Cage végétale** : Cage de feuilles 5×5 : Régénération + Vitesse pour toi, Lenteur II pour tes adversaires. Ils peuvent la quitter en cassant les blocs. *(durée 1 min, recharge 15 min, si kill 10 min)*
- *Attention* — Le feu : Te fait des dégâts doublés

#### Teto (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Information** : Tu connais le rôle d'une personne de ton choix dès le début de la partie.
- **Choix du mini-jeu** : Tu choisis le mini-jeu, que tu gagnes ou non le PvP.

**Finale**
- **Rappel royal** : Fais revivre n'importe quel joueur : il devient ton allié pour la finale, comme un /alliance.
- **Roi d'échec** : Invincible, mais ta position est révélée à tous et tu ne peux pas frapper. Coûte 2 cœurs, même si cela te tue. *(durée 10 s, recharge 10 min)*

#### Holou (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Mémoire des morts** : Au début, tu peux cacher les pseudos et rôles des morts contre 2 cœurs (seul toi les vois).
- **Échange de place** : /teleport <joueur> <joueur> échange la place de deux joueurs et leur donne un livre aléatoire (1 fois).

**Finale**
- **TP Stick** : Téléporte-toi à 30 blocs du joueur de ton choix. Cécité en contrepartie. *(durée 5 s, recharge 10 min)*
- *Avantage* — Catastrophes de jibril : Aucun dégât pour toi

</details>

<details>
<summary><b>⚪ Autres</b> — 4 rôles · avantage : Défini par le rôle</summary>

#### Ivan Zell (duo avec Nonna)
*Gagner avec Nonna.*

**Minage**
- **Bâton de recul** : Au Sumo, tu reçois un bâton Recul I (1 utilisation par manche).
- **Informations** : Tu connais l'identité de Riku et Nonna sans savoir qui est qui (10 % de chance d'info fausse).

**Finale**
- **ID Helmet** : Remplace ton casque (fer, Protection I) pour détecter les traces de pas des joueurs. *(traces 10 s)*

#### Nonna Zell (duo avec Ivan)
*Gagner avec Ivan.*

**Minage**
- **Bâton de recul** : Au Sumo, tu reçois un bâton Recul I (1 utilisation par manche).

**Finale**
- **Oracle Card** : Téléporte 1 joueur au hasard sur la carte s'il n'est pas en combat. 20 % de risque d'être téléportée à sa place. *(recharge 20 min)*
- *Si ivan meurt : choisis ton camp* — Camp de corone dola : Vitesse I pour le reste de la partie
- *Si ivan meurt : choisis ton camp* — Camp de riku et schwi : 3 contre 2, mais Faiblesse pour toi et Riku à moins de 10 blocs

#### Miko (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Identité de Riku** : Tu connais l'identité de Riku dès le début de la partie.
- **12 cœurs** : Tu as 12 cœurs durant toute la partie.

**Finale**
- **Œil mécanique** : Fait revenir les joueurs 10 secondes en arrière (activation de 30 secondes). *(durée 30 s, recharge 20 min)*
- *Si ino meurt* — Izuna peut te rejoindre : Hâte II pour vous deux
- *Si ino meurt* — Si tu es en alliance : Mieux vaut trahir ton ennemi

#### 179 Ghost (solo)
*Gagner en solo ou en alliance.*

**Minage**
- **Identités** : Tu reçois l'identité de Riku, Corone Dola, Lily et Schwi (sans savoir qui est qui).
- **Aucun avantage** : Tu ne disposes d'aucun avantage durant les mini-jeux.

**Finale**
- **Invisibilité** : Invisible avec Vitesse II et sans dégâts de chute, mais tu ne peux attaquer personne.
- **Objet Fantôme** : Clic droit pour redevenir visible, ou invisible. Redevenu visible, 5 min d'attente avant de disparaître. *(recharge 5 min)*
- *Si tu tues corone dola* — Elle rejoint ton équipe : Et reçoit aussi l'objet Fantôme

</details>

<!-- roles:end -->

---

## 🎮 Mini-games

Spleef · Splegg · TNT Run · Parkour · Bloc Party · Sumo · The Floor Is Lava · Dés à coudre · Anvil Rain · Word Chain Battle · Logical Deduction · Mental Chess · Memory Game. Challenges (`/challenge`) are played as **rock-paper-scissors in a picture menu**.

| Mini-game | How it plays |
|---|---|
| Spleef | Best of 3 rounds on a snow floor above water |
| Sumo | Round platform in a sealed water basin, invisible walls (nobody leaves the arena), best of 3 |
| Splegg | Two-floor glass tower; eggs fly fast and **straight through players**, every block takes 3 hits |
| Parkour | Two parallel lanes, 7 kinds of obstacles (jumps, stairs, ice, fences, ladder tower, zigzag, beam), every jump is possible (gaps ≤ 3) |
| Word Chain Battle | Real **French dictionary** (318 000 words, offline, accents optional), 3 errors = eliminated |
| Mental Chess | 6×8 chess with **check, checkmate, castling (king + rook click), en passant**; stalemate/insufficient material → more material wins |
| Memory Game | 5 rounds drawn from 17 builds, from the easiest to the hardest |
| Rock-paper-scissors | Menu with 3 textured icons (pack), ties replayed twice then random |
The game to play is drawn by a roulette; the PvP winner can re-roll it once, **Stéphanie** and **Teto** can pick it. The winner receives a random enchanted book. Roles change the rules (Schwi is faster, Izuna blinds in Bloc Party, Ino slows in TNT Run/Splegg, Kurami/Feel get two lives in some games…).

---

## 🌍 Worlds

| World | Purpose |
| --- | --- |
| `ngnl_waiting` | Lobby — a quartz platform is generated |
| `ngnl_mining` | Qualification world, deleted and regenerated after each game (`destroy_worlds_after_game`), optional fixed seed |
| `ngnl_minigame` | Void world hosting the mini-game rooms (mobs cleared at each start) |
| `ngnl_arena_city` | Final "Love Fight" arena: your **custom map** (zip it as `ngnl_arena_city.zip` in `maps/` of the repo, or in `plugins/NoGameNoLifeUHC/maps/` of the server — it is extracted automatically, see [maps/README.md](maps/README.md)). Without a map a city of towers is generated |

---

## 🧿 Special items

| Item | Where | Effect |
| --- | --- | --- |
| **Aka Si Anse** | Dungeon guarded by **Nina Clive** (fragile, powerful; she can't kill — a lethal hit teleports you away with 5 hearts). Position announced 50–80 min in; Think knows it from the start | Pick a player: he falls to 2 hearts, players within 30 blocks are hurt. One use |
| **Suniaster** | On a cloud near the spawn; Old Deus know the coordinates | First Old Deus to take it gets 15 hearts. Others should burn it |
| **Blood Destruction Bomb** | `/shop` | Hurts everybody within 20 blocks, the user takes half. One use |
| **Elf Runes** | `/shop` | Reveals the movements of everyone inside for 3 min, visible to all |
| **Imanity Crown** | `/shop` | Resistance for 45 s but you glow (position visible). 5 min cooldown |
| **Ex-Machina Core** | `/shop` | Records an ability used against you, replay it once |
| **Old Deus Fragment** | `/shop` | Cancels a recent mini-game defeat for 3 hearts |

Faction perks: Imanity shop · Flügel library (enchanting table, once per game) · Werebeasts' detection arrow · Ex-Machina +1 ore drop · Elves +1 enchant level · Old Deus −30 % PvE damage. Two members of a faction within 15 blocks get a small buff; killing a member of your own faction before the arena makes you **glow** in the finale (traitor).

---

## ⚙️ Configuration

Main file: `plugins/NoGameNoLifeUHC/config.yml` (see the comments inside).

| Key | Default | Meaning |
| --- | --- | --- |
| `game.episode_length` | 20 | Minutes per episode |
| `game.arena_player_threshold` | 8 | Alive players that trigger the arena |
| `game.minimum_players` | 4 | Needed to start |
| `game.pvp_enable_episode` | 2 | Episode where PvP starts (roles are always revealed at episode 2) |
| `game.allow_solo_alliances` | true | `/alliance` enabled |
| `game.aka_si_anse_appear_time` | 60 | Announcement between (value−10) and (value+20) min |
| `world.mining_world_border_size` | 1000 | Radius of the mining world |
| `world.destroy_worlds_after_game` | true | Fresh mining world every game |
| `world.generation.mining_seed` | empty | Fixed seed (random if empty) |
| `arena.*` | see file | Arena border, shrink speed, Love Gun damage/cooldown |
| `resourcepack.*` | see file | How the card pack is delivered |
| `roles.enabled.<role>` | true | Disable a role (GUI: `/ngnlconfig`) |
| `factions.*` | true | Faction bonuses, proximity buffs, betrayal penalty |

---

## 🖼️ Customising the cards

```bash
pip install pillow
python3 tools/generate_resourcepack.py          # rebuilds the pack, the tiles and cards glyph layout
python3 tools/make_readme_images.py             # refreshes the pictures of this README
```

* **Portraits**: put `tools/portraits/SORA.png`, `SHIRO.png`, `JIBRIL.png`… (role names in capitals, any size, they are cropped to fit). Without a file a placeholder is drawn.
* **Texts**: edit `tools/cards_data.py` (French, one entry per role).
* Rebuild the jar afterwards: the pack is bundled in it.

---

## 🤖 CI / releases

| What | How |
| --- | --- |
| **On every push / PR** | GitHub Actions builds the plugin, runs the unit tests, regenerates the resource pack, then starts a **real Purpur 1.21.4 server** and plays a scripted game with a real client bot (join, resource pack, role cards, lethal hit, arena, all 29 roles). The built jar is attached to the run (*Actions → run → Artifacts*). |
| **Release** | Push a tag `vX.Y.Z` (or run the *Release* workflow manually on any branch and give a version): tests, then a GitHub Release with the plugin jar, the ready-to-run server zip and the resource pack, plus a Maven package on GitHub Packages. |
| **Use the Maven package** | `maven { url = uri("https://maven.pkg.github.com/NicolasLasch/NGNLUHC") }` then `implementation("be.thespattt.ngnl:no-game-no-life-uhc:<version>")` |

Run the same checks locally: `./gradlew test`, and the smoke test with `bash .github/scripts/smoke-test.sh` (needs Java 21 and Node).

## 🔨 Building

`./gradlew build` — produces the jar and copies it to `server/plugins`. Targets Purpur/Paper 1.21.4, Java 21, no dependency plugin.

License: see [LICENSE](LICENSE).
