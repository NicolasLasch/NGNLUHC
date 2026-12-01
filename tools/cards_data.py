# -*- coding: utf-8 -*-
"""Content of the role cards (French, taken from the design document).

Each role is described with structured blocks so the generator can draw the "Fiche de rôle" exactly
like the reference design:

  key / name / faction   identity of the card (key = RoleType name)
  duo                    partner name for duo roles (None for solo roles)
  objective              one-line objective shown on the front and on the sheet
  mining                 list of (title, text): the "PHASE DE MINAGE" panel (shown as columns)
  finale                 list of abilities for the "FINALE / LOVE FIGHT" panel, see ability()
  conditions             optional list of condition blocks, see condition()

Keep every text short: the generator wraps the text and shrinks the font when a panel overflows.
"""

FACTIONS = {
    "Imanity": "#e0605a",
    "Flügel": "#c77dff",
    "Werebeasts": "#f0a030",
    "Ex-Machina": "#38c6d9",
    "Elves": "#4cc36a",
    "Old Deus": "#8a7bd6",
    "Autres": "#9aa0b4",
}

# Short glyph drawn in the faction badge of the cards (see generate_resourcepack.draw_badge)
FACTION_ICONS = {
    "Imanity": "crown",
    "Flügel": "wing",
    "Werebeasts": "ears",
    "Ex-Machina": "gear",
    "Elves": "leaf",
    "Old Deus": "star",
    "Autres": "moon",
}


def ability(title, text, duration=None, cooldown=None, uses=None, extra=None):
    """A finale ability: title, text and optional chips (duration, cooldown, number of uses)."""
    chips = []
    if duration:
        chips.append(("DURÉE", duration))
    if cooldown:
        chips.append(("RECHARGE", cooldown))
    if uses:
        chips.append(("USAGE", uses))
    chips.extend(extra or [])
    return dict(title=title, text=text, chips=chips)


def condition(title, options):
    """A block of boxes: options are (label, text, kind) with kind 'good', 'bad' or 'warn'."""
    return dict(title=title, options=options)


def solo_objective(alliance=True):
    """Objective of the solo roles."""
    return "Gagner en solo ou en alliance." if alliance else "Gagner en solo, sans alliance."


CROWN_TEXT = "Fais apparaître 5 clones autour de toi."

ROLES = [
    # ------------------------------------------------------------------ Imanity
    dict(key="SORA", name="Sora", faction="Imanity", duo="Shiro",
         objective="Gagner avec Shiro.",
         mining=[("Relais de Shiro", "Au lancement d'un mini-jeu, tu as 30 secondes pour demander à Shiro de jouer à ta place."),
                 ("Identité et position", "Tu connais l'identité et la position de Shiro dès le début de la partie.")],
         finale=[ability("Couronne", CROWN_TEXT, duration="10 s", cooldown="20 min")],
         conditions=[condition("DISTANCE AVEC SHIRO", [
             ("À 30 BLOCS OU MOINS", "Résistance + Vitesse", "good"),
             ("À PLUS DE 30 BLOCS", "Faiblesse", "bad")])]),
    dict(key="SHIRO", name="Shiro", faction="Imanity", duo="Sora",
         objective="Gagner avec Sora.",
         mining=[("Bonus pour Sora", "Au lancement d'un mini-jeu, tu peux donner un bonus à Sora (2 fois par partie)."),
                 ("Identité et position", "Tu connais l'identité et la position de Sora dès le début de la partie.")],
         finale=[ability("Couronne", CROWN_TEXT, duration="10 s", cooldown="20 min")],
         conditions=[condition("DISTANCE AVEC SORA", [
             ("À 30 BLOCS OU MOINS", "Résistance + Vitesse", "good"),
             ("À PLUS DE 30 BLOCS", "Faiblesse", "bad")])]),
    dict(key="STEPHANIE", name="Stéphanie Dola", faction="Imanity", duo="Makoto",
         objective="Gagner avec Makoto.",
         mining=[("Choix du mini-jeu", "1 fois par partie, tu choisis le mini-jeu que tu joues (uniquement si tu as gagné le PvP)."),
                 ("Vitesse I", "Tu as l'effet Vitesse I pendant les mini-jeux Parkour et The Floor Is Lava.")],
         finale=[ability("Love Gun", "Touche un joueur avec le Love Gun pour le mettre à 6 cœurs.", duration="30 s", cooldown="10 min")],
         conditions=[]),
    dict(key="MAKOTO", name="Makoto Dola", faction="Imanity", duo="Stéphanie",
         objective="Gagner avec Stéphanie.",
         mining=[("Défaite annulée", "1 fois par partie, tu peux annuler une défaite en mini-jeu."),
                 ("Aucun effet", "Tu ne possèdes aucun effet pendant les mini-jeux.")],
         finale=[ability("Alliance automatique",
                         "Si Stéphanie meurt, tu es automatiquement allié avec le joueur qui a gagné le plus de mini-jeux.")],
         conditions=[]),
    dict(key="RIKU", name="Riku Dola", faction="Imanity", duo="Schwi",
         objective="Gagner avec Schwi.",
         mining=[("Cœur bonus", "Chaque mini-jeu gagné te rapporte 1 cœur en plus."),
                 ("Retour de Schwi", "Si tu survis 5 minutes après la mort de Schwi, elle réapparaît à côté de toi : vous perdez 3 cœurs chacun.")],
         finale=[ability("Rage de Riku", "Si Schwi est à moins de 3 cœurs, tu obtiens Force II.", duration="30 s"),
                 ability("/heal", "Donne 2 de tes PV à Schwi. Utilisation illimitée.")],
         conditions=[]),
    dict(key="CORONE", name="Corone Dola", faction="Imanity", duo=None,
         objective=solo_objective(),
         mining=[("Identité de Riku", "Tu connais l'identité de Riku dès le début de la partie."),
                 ("Régénération", "Aucun avantage en mini-jeu, mais tu as la régénération automatique durant cette phase.")],
         finale=[ability("Œil de Corone", "Tu vois 179 Ghost même s'il est invisible.")],
         conditions=[condition("SI IVAN MEURT", [
             ("NONNA PEUT TE REJOINDRE", "Vitesse I pour vous deux", "good"),
             ("SI TU ES EN ALLIANCE", "Mieux vaut trahir ton ennemi", "warn")])]),
    dict(key="EINZIG", name="Einzig", faction="Imanity", duo=None,
         objective=solo_objective(),
         mining=[("Identité de Sora", "Au début de la partie, tu connais l'identité de Sora."),
                 ("Aucun avantage", "Tu ne disposes d'aucun avantage durant les mini-jeux.")],
         finale=[ability("Deux vies", "Tu possèdes deux vies lors de la finale.")],
         conditions=[condition("TES DEUX VIES", [
             ("1RE VIE : HOMME FAIBLE", "Faiblesse II et 10 cœurs", "bad"),
             ("2E VIE : APRÈS TA MORT", "Force et 8 cœurs", "good")]),
             condition("SI TU TUES RIKU DOLA", [("TU REJOINS LE CAMP DE SORA", "", "warn")])]),
    # ------------------------------------------------------------------ Flügel
    dict(key="JIBRIL", name="Jibril", faction="Flügel", duo=None,
         objective=solo_objective(),
         mining=[("Régénération", "Tu as la régénération automatique durant cette phase."),
                 ("Aucun avantage", "Tu ne disposes d'aucun avantage durant les mini-jeux.")],
         finale=[ability("Livre des 18 ailes",
                         "Déclenche une catastrophe aléatoire : explosion nucléaire, cascade de lave, cratère ou zone radioactive. "
                         "Tu ne subis aucun dégât de tes catastrophes.", cooldown="20 min")],
         conditions=[]),
    dict(key="AZRIEL", name="Azriel", faction="Flügel", duo=None,
         objective=solo_objective(),
         mining=[("Détection des Flügel", "Tu détectes les mouvements des Flügel dans un rayon de 50 blocs."),
                 ("Copie", "1 fois par épisode, tu copies temporairement une capacité d'un autre Flügel.")],
         finale=[ability("Zone anti-vol", "Crée une zone où le vol est désactivé.", duration="30 s", cooldown="20 min")],
         conditions=[]),
    # ------------------------------------------------------------------ Werebeasts
    dict(key="IZUNA", name="Izuna Hatsuse", faction="Werebeasts", duo="Ino",
         objective="Gagner avec Ino.",
         mining=[("Cécité", "Tu infliges l'effet Cécité à ton adversaire pendant le mini-jeu Bloc Party.")],
         finale=[ability("Vitesse II", "Tu as l'effet Vitesse II ainsi qu'une flèche qui te guide vers Ino.")],
         conditions=[condition("SI INO MEURT", [
             ("COURONNE : 5 CLONES", "10 s, rechargée toutes les 20 min", "good"),
             ("REJOINDRE MIKO", "5 min de Faiblesse II (tu ne peux plus te battre)", "bad")])]),
    dict(key="INO", name="Ino Hatsuse", faction="Werebeasts", duo="Izuna",
         objective="Gagner avec Izuna.",
         mining=[("Ralentissement", "Tu infliges l'effet Lenteur à ton adversaire pendant les mini-jeux TNT Run et Splegg.")],
         finale=[ability("Bouclier Hatsuse", "Protège Izuna : elle est invincible, invisible et incapable de frapper.",
                         duration="30 s", cooldown="20 min")],
         conditions=[condition("SI IZUNA MEURT", [
             ("10 SECONDES DE FORCE II", "Tue son meurtrier : elle réapparaît", "good"),
             ("SI TU ÉCHOUES", "Tu meurs avec elle", "bad")])]),
    dict(key="PLUM", name="Plum", faction="Werebeasts", duo=None,
         objective=solo_objective(),
         mining=[("Dhampir", "Tu prospères dans l'obscurité et vois le contour des joueurs dans le noir."),
                 ("Dispositifs d'écoute", "Jusqu'à 3 dispositifs enregistrent les conversations proches. 20 % de risque d'être repéré à moins de 5 blocs.")],
         finale=[ability("Sort de cécité", "Jette un sort de cécité temporaire sur tes ennemis.", cooldown="15 min")],
         conditions=[]),
    # ------------------------------------------------------------------ Ex-Machina
    dict(key="SCHWI", name="Schwi Dola", faction="Ex-Machina", duo="Riku",
         objective="Gagner avec Riku.",
         mining=[("Agilité", "Tu as Vitesse et Saut amélioré dans TOUS les modes de jeu."),
                 ("Tristesse", "Si Riku meurt, tu meurs également de tristesse.")],
         finale=[ability("Force réduite", "Tu as l'effet Force (nerf) pendant toute la finale."),
                 ability("Alliance", "Révèle tous les ennemis à moins de 30 blocs grâce à l'effet Glowing.", cooldown="10 min")],
         conditions=[]),
    dict(key="SHI", name="Shi", faction="Ex-Machina", duo="Kū",
         objective="Gagner avec Kū.",
         mining=[("Santé partagée", "Tu partages ta santé avec Kū, mais vous devez tous deux être éliminés pour perdre."),
                 ("Analyse", "Tu analyses les mini-jeux passés pour obtenir un avantage.")],
         finale=[ability("Zone de sécurité", "Crée une zone temporaire où aucun dégât ne peut être infligé.", cooldown="20 min")],
         conditions=[]),
    dict(key="KU", name="Kū", faction="Ex-Machina", duo="Shi",
         objective="Gagner avec Shi.",
         mining=[("Santé partagée", "Tu partages ta santé avec Shi, mais vous devez tous deux être éliminés pour perdre."),
                 ("Scanner", "Tu détectes les objets spéciaux dans un rayon de 30 blocs.")],
         finale=[ability("Réparation", "Répare instantanément tout l'équipement de ton allié.", cooldown="20 min")],
         conditions=[]),
    # ------------------------------------------------------------------ Elves
    dict(key="KURAMI", name="Kurami Zell", faction="Elves", duo="Feel",
         objective="Gagner avec Feel.",
         mining=[("Mini-jeu à deux", "1 fois par partie, tu joues un mini-jeu avec Feel. En cas de défaite, vous tombez tous deux à 5 cœurs."),
                 ("Deux morts", "Tu disposes de deux morts possibles pendant le Dés à coudre et le Bloc Party.")],
         finale=[ability("Oracle Card", "Téléporte 2 joueurs l'un à l'autre s'ils ne sont pas en combat.", cooldown="20 min")],
         conditions=[condition("ATTENTION", [("20 % DE RISQUE", "D'être téléportée à la place de l'un d'eux", "warn")])]),
    dict(key="FEEL", name="Feel Nilvalen", faction="Elves", duo="Kurami",
         objective="Gagner avec Kurami.",
         mining=[("Mini-jeu à deux", "1 fois par partie, tu joues un mini-jeu avec Kurami. En cas de défaite, vous tombez tous deux à 5 cœurs."),
                 ("Deux morts", "Tu disposes de deux morts possibles pendant l'Anvil Rain et The Floor Is Lava.")],
         finale=[ability("Oracle Card", "Téléporte-toi auprès de Kurami, invisible.", duration="30 s", cooldown="20 min")],
         conditions=[]),
    dict(key="FIEL", name="Fiel", faction="Elves", duo="Chlammy",
         objective="Gagner avec Chlammy.",
         mining=[("Illusions", "1 fois par épisode, tu crées une illusion pour induire tes ennemis en erreur."),
                 ("Identité et position", "Tu connais l'identité et la position de Chlammy dès le début de la partie.")],
         finale=[ability("Déguisement", "Prends temporairement l'apparence d'un autre joueur.", duration="30 s", cooldown="15 min")],
         conditions=[]),
    dict(key="CHLAMMY", name="Chlammy", faction="Elves", duo="Fiel",
         objective="Gagner avec Fiel.",
         mining=[("Lecture d'esprit", "1 fois par épisode, tu lis l'esprit d'un joueur pour connaître son inventaire."),
                 ("Identité et position", "Tu connais l'identité et la position de Fiel dès le début de la partie.")],
         finale=[ability("Anticipation", "Anticipe les mouvements d'un adversaire et lui inflige Lenteur.", duration="20 s", cooldown="15 min")],
         conditions=[]),
    dict(key="THINK", name="Think Nirvalen", faction="Elves", duo=None,
         objective=solo_objective(alliance=False),
         mining=[("Aka Si Anse", "Au début de la partie, tu connais la position de l'Aka Si Anse."),
                 ("Cœur par kill", "Chaque kill te rapporte 1 cœur supplémentaire.")],
         finale=[ability("Rite de rupture · /rite 1", "Tu deviens invisible et tu voles. Fin au premier dégât donné ou reçu : pas de résistance à la chute !",
                         duration="2 min", uses="1 fois"),
                 ability("Rite de lévitation · /rite 2", "Lévitation 20 sur un joueur. Parfait pour prendre la fuite.",
                         duration="5 s", uses="1 fois")],
         conditions=[]),
    # ------------------------------------------------------------------ Old Deus
    dict(key="ARTOSH", name="Artosh", faction="Old Deus", duo=None,
         objective=solo_objective(),
         mining=[("Schwi ?", "Tu connais Schwi au début de la partie, avec 40 % de chance que l'information soit fausse."),
                 ("Fureur", "Tu as l'effet Force pendant 5 minutes après chaque kill.")],
         finale=[ability("18 Ailes", "Des élytres pour planer entre les bâtiments et trouver tes ennemis."),
                 ability("Lame de l'Infini", "Tue et fait exploser les joueurs à moins de 5 blocs ayant moins de 2 cœurs : +1 cœur par kill.",
                         cooldown="10 min", extra=[("SI KILL", "instantané")])],
         conditions=[condition("ATTENTION", [("DÉGÂTS DE JIBRIL", "Comptés doubles sur toi", "bad")])]),
    dict(key="OKEIN", name="Ōkein", faction="Old Deus", duo=None,
         objective=solo_objective(),
         mining=[("Premier blessé", "Tu connais le rôle de la première personne à prendre des dégâts (cela peut être toi)."),
                 ("Forge et feu", "À l'annonce du rôle : une enclume, 200 niveaux, Résistance au feu et un livre Flame. Seul rôle à pouvoir utiliser le feu.")],
         finale=[ability("Marteau de destruction", "Fait tomber des enclumes sur 5×5 blocs : chacune retire 4 cœurs au joueur touché.",
                         cooldown="15 min", extra=[("SI KILL", "5 min")])],
         conditions=[condition("ATTENTION", [("L'EAU TE BLESSE", "1 cœur par seconde", "bad")])]),
    dict(key="KAINAS", name="Kainas", faction="Old Deus", duo=None,
         objective=solo_objective(),
         mining=[("Première régénération", "Tu connais le rôle de la première personne à obtenir la régénération (cela peut être toi)."),
                 ("/forest", "Un inventaire te donne tout ce qui est végétal à l'infini.")],
         finale=[ability("Cage végétale", "Cage de feuilles 5×5 : Régénération + Vitesse pour toi, Lenteur II pour tes adversaires. Ils peuvent la quitter en cassant les blocs.",
                         duration="1 min", cooldown="15 min", extra=[("SI KILL", "10 min")])],
         conditions=[condition("ATTENTION", [("LE FEU", "Te fait des dégâts doublés", "bad")])]),
    dict(key="TETO", name="Teto", faction="Old Deus", duo=None,
         objective=solo_objective(),
         mining=[("Information", "Tu connais le rôle d'une personne de ton choix dès le début de la partie."),
                 ("Choix du mini-jeu", "Tu choisis le mini-jeu, que tu gagnes ou non le PvP.")],
         finale=[ability("Rappel royal", "Fais revivre n'importe quel joueur : il devient ton allié pour la finale, comme un /alliance."),
                 ability("Roi d'échec", "Invincible, mais ta position est révélée à tous et tu ne peux pas frapper. Coûte 2 cœurs, même si cela te tue.",
                         duration="10 s", cooldown="10 min")],
         conditions=[]),
    dict(key="HOLOU", name="Holou", faction="Old Deus", duo=None,
         objective=solo_objective(),
         mining=[("Mémoire des morts", "Au début, tu peux cacher les pseudos et rôles des morts contre 2 cœurs (seul toi les vois)."),
                 ("Échange de place", "/teleport <joueur> <joueur> échange la place de deux joueurs et leur donne un livre aléatoire (1 fois).")],
         finale=[ability("TP Stick", "Téléporte-toi à 30 blocs du joueur de ton choix. Cécité en contrepartie.",
                         duration="5 s", cooldown="10 min")],
         conditions=[condition("AVANTAGE", [("CATASTROPHES DE JIBRIL", "Aucun dégât pour toi", "good")])]),
    # ------------------------------------------------------------------ Autres
    dict(key="IVAN", name="Ivan Zell", faction="Autres", duo="Nonna",
         objective="Gagner avec Nonna.",
         mining=[("Bâton de recul", "Au Sumo, tu reçois un bâton Recul I (1 utilisation par manche)."),
                 ("Informations", "Tu connais l'identité de Riku et Nonna sans savoir qui est qui (10 % de chance d'info fausse).")],
         finale=[ability("ID Helmet", "Remplace ton casque (fer, Protection I) pour détecter les traces de pas des joueurs.",
                         extra=[("TRACES", "10 s")])],
         conditions=[]),
    dict(key="NONNA", name="Nonna Zell", faction="Autres", duo="Ivan",
         objective="Gagner avec Ivan.",
         mining=[("Bâton de recul", "Au Sumo, tu reçois un bâton Recul I (1 utilisation par manche).")],
         finale=[ability("Oracle Card", "Téléporte 1 joueur au hasard sur la carte s'il n'est pas en combat. 20 % de risque d'être téléportée à sa place.",
                         cooldown="20 min")],
         conditions=[condition("SI IVAN MEURT : CHOISIS TON CAMP", [
             ("CAMP DE CORONE DOLA", "Vitesse I pour le reste de la partie", "good"),
             ("CAMP DE RIKU ET SCHWI", "3 contre 2, mais Faiblesse pour toi et Riku à moins de 10 blocs", "bad")])]),
    dict(key="MIKO", name="Miko", faction="Autres", duo=None,
         objective=solo_objective(),
         mining=[("Identité de Riku", "Tu connais l'identité de Riku dès le début de la partie."),
                 ("12 cœurs", "Tu as 12 cœurs durant toute la partie.")],
         finale=[ability("Œil mécanique", "Fait revenir les joueurs 10 secondes en arrière (activation de 30 secondes).",
                         duration="30 s", cooldown="20 min")],
         conditions=[condition("SI INO MEURT", [
             ("IZUNA PEUT TE REJOINDRE", "Hâte II pour vous deux", "good"),
             ("SI TU ES EN ALLIANCE", "Mieux vaut trahir ton ennemi", "warn")])]),
    dict(key="GHOST", name="179 Ghost", faction="Autres", duo=None,
         objective=solo_objective(),
         mining=[("Identités", "Tu reçois l'identité de Riku, Corone Dola, Lily et Schwi (sans savoir qui est qui)."),
                 ("Aucun avantage", "Tu ne disposes d'aucun avantage durant les mini-jeux.")],
         finale=[ability("Invisibilité", "Invisible avec Vitesse II et sans dégâts de chute, mais tu ne peux attaquer personne."),
                 ability("Objet Fantôme", "Clic droit pour redevenir visible, ou invisible. Redevenu visible, 5 min d'attente avant de disparaître.",
                         cooldown="5 min")],
         conditions=[condition("SI TU TUES CORONE DOLA", [("ELLE REJOINT TON ÉQUIPE", "Et reçoit aussi l'objet Fantôme", "good")])]),
]
