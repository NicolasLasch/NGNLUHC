package be.thespattt.ngnl.minigame.games;

import be.thespattt.ngnl.NoGameNoLife;
import be.thespattt.ngnl.command.commands.RockPaperScissorsCommand.PlayerGameChecker;
import be.thespattt.ngnl.player.NGNLPlayer;
import be.thespattt.ngnl.util.ItemBuilder;
import be.thespattt.ngnl.util.MessageUtil;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Rock-paper-scissors played in a small inventory menu with three big icons (textured by the resource pack:
 * models {@code ngnl:rps_rock}, {@code ngnl:rps_paper} and {@code ngnl:rps_scissors}; players without the pack
 * see a stone, a paper and shears). Both players choose in secret, then the two choices are revealed
 * together. A tie is replayed (twice at most), after that a random player wins: there are no ties in
 * No Game No Life. {@code /rps <rock|paper|scissors>} still works as a fallback.
 */
public class RockPaperScissorsGame implements PlayerGameChecker, Listener {

    /** The three possible choices. */
    public enum Choice {
        ROCK("rock", "Pierre", Material.STONE, "rps_rock", "&7"),
        PAPER("paper", "Papier", Material.PAPER, "rps_paper", "&f"),
        SCISSORS("scissors", "Ciseaux", Material.SHEARS, "rps_scissors", "&d");

        private final String key;
        private final String label;
        private final Material fallback;
        private final String model;
        private final String color;

        Choice(String key, String label, Material fallback, String model, String color) {
            this.key = key;
            this.label = label;
            this.fallback = fallback;
            this.model = model;
            this.color = color;
        }

        /**
         * Whether this choice beats another one.
         *
         * @param other Other choice
         * @return True if this choice wins
         */
        public boolean beats(Choice other) {
            return (this == ROCK && other == SCISSORS) || (this == PAPER && other == ROCK) || (this == SCISSORS && other == PAPER);
        }

        /**
         * Parse a command argument.
         *
         * @param text rock, paper or scissors (any case; French names also work)
         * @return The choice or null
         */
        public static Choice parse(String text) {
            String value = text.toLowerCase();
            for (Choice choice : values()) {
                if (choice.key.equals(value) || choice.label.toLowerCase().equals(value)) {
                    return choice;
                }
            }
            return null;
        }
    }

    private static final int[] CHOICE_SLOTS = {11, 13, 15};
    private static final int INFO_SLOT = 22;
    private static final int CHOICE_SECONDS = 20;
    private static final int MAX_REPLAYS = 2;
    private static final long REVEAL_TICKS = 70L;

    private final NoGameNoLife plugin;
    private final Player player1;
    private final Player player2;
    private final String wager;
    private final Random random = new Random();

    private final Map<UUID, Choice> choices = new HashMap<>();
    private int taskId = -1;
    private int timeLeft = CHOICE_SECONDS;
    private int replays = 0;
    private boolean revealing = false;
    private boolean finished = false;

    /**
     * Constructor
     *
     * @param plugin  Plugin instance
     * @param player1 First player
     * @param player2 Second player
     * @param wager   Wager for the game
     */
    public RockPaperScissorsGame(NoGameNoLife plugin, Player player1, Player player2, String wager) {
        this.plugin = plugin;
        this.player1 = player1;
        this.player2 = player2;
        this.wager = wager;
    }

    /**
     * Start the game: open the choice menu of both players and start the timer.
     */
    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (Player player : Arrays.asList(player1, player2)) {
            MessageUtil.sendMessage(player, "&6=== Pierre - Papier - Ciseaux ===");
            MessageUtil.sendMessage(player, "&eClique sur ton choix dans le menu (ou &a/rps rock&e, &b/rps paper&e, &d/rps scissors&e).");
        }
        openMenus();
        startTimer();
    }

    // ------------------------------------------------------------------ menus

    /**
     * Holder identifying the menus of this game.
     */
    private static final class RpsHolder implements InventoryHolder {
        private final RockPaperScissorsGame game;
        private Inventory inventory;

        private RpsHolder(RockPaperScissorsGame game) {
            this.game = game;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    /**
     * Open (or refresh) the choice menu of both players.
     */
    private void openMenus() {
        for (Player player : Arrays.asList(player1, player2)) {
            if (player != null && player.isOnline()) {
                player.openInventory(buildChoiceMenu(player));
            }
        }
    }

    /**
     * Build the choice menu of a player: three icons, the current choice is highlighted.
     *
     * @param player Viewer
     * @return The menu
     */
    private Inventory buildChoiceMenu(Player player) {
        RpsHolder holder = new RpsHolder(this);
        Inventory menu = Bukkit.createInventory(holder, 27, Component.text("Pierre · Papier · Ciseaux"));
        holder.inventory = menu;
        fillBackground(menu);
        Choice picked = choices.get(player.getUniqueId());
        Choice[] all = Choice.values();
        for (int i = 0; i < all.length; i++) {
            menu.setItem(CHOICE_SLOTS[i], icon(player, all[i], all[i] == picked, true));
        }
        menu.setItem(INFO_SLOT, infoItem(picked));
        return menu;
    }

    /**
     * Grey glass background so the three icons stand out.
     */
    private void fillBackground(Inventory menu) {
        ItemStack pane = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();
        for (int slot = 0; slot < menu.getSize(); slot++) {
            menu.setItem(slot, pane);
        }
    }

    /**
     * The icon of a choice. Players who loaded the resource pack get the custom model, the others a vanilla item.
     *
     * @param viewer      Player who will see the item
     * @param choice      Choice shown
     * @param selected    Whether it is the viewer's current choice (shown glowing)
     * @param withLoreTip Whether to add the "click" hint
     * @return The item
     */
    private ItemStack icon(Player viewer, Choice choice, boolean selected, boolean withLoreTip) {
        ItemBuilder builder = new ItemBuilder(choice.fallback).name(choice.color + "&l" + choice.label);
        if (withLoreTip) {
            builder.lore(selected ? "&aTon choix est enregistré !" : "&7Clique pour choisir");
        }
        builder.glow(selected);
        ItemStack item = builder.build();
        if (plugin.getRoleCardManager().hasPack(viewer)) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(new NamespacedKey("ngnl", choice.model));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack infoItem(Choice picked) {
        String line = picked == null ? "&eChoisis avant la fin du temps : &c" + timeLeft + " s" : "&aEn attente de ton adversaire... &7(" + timeLeft + " s)";
        return new ItemBuilder(Material.CLOCK).name("&6Pierre bat Ciseaux, Ciseaux bat Papier, Papier bat Pierre")
                .lore(line, "&8Égalité : on rejoue !").build();
    }

    /**
     * Show both choices to both players, side by side, for a few seconds.
     */
    private void openRevealMenus(Choice first, Choice second, String verdict) {
        for (Player player : Arrays.asList(player1, player2)) {
            if (player == null || !player.isOnline()) {
                continue;
            }
            RpsHolder holder = new RpsHolder(this);
            Inventory menu = Bukkit.createInventory(holder, 27, Component.text("Résultat"));
            holder.inventory = menu;
            fillBackground(menu);
            menu.setItem(11, icon(player, first, false, false));
            menu.setItem(15, icon(player, second, false, false));
            menu.setItem(13, new ItemBuilder(Material.NETHER_STAR).name(verdict).build());
            menu.setItem(2, new ItemBuilder(Material.PLAYER_HEAD).name("&f" + player1.getName()).build());
            menu.setItem(6, new ItemBuilder(Material.PLAYER_HEAD).name("&f" + player2.getName()).build());
            player.openInventory(menu);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RpsHolder holder) || holder.game != this) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || revealing || event.getClickedInventory() != event.getInventory()) {
            return;
        }
        Choice[] all = Choice.values();
        for (int i = 0; i < CHOICE_SLOTS.length; i++) {
            if (event.getSlot() == CHOICE_SLOTS[i]) {
                makeChoice(player, all[i].key);
                return;
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof RpsHolder holder && holder.game == this) {
            event.setCancelled(true);
        }
    }

    /**
     * A player who closes the menu before choosing gets it back (the game cannot be skipped by pressing ESC).
     */
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof RpsHolder holder) || holder.game != this) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player) || finished || revealing || choices.containsKey(player.getUniqueId())) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!finished && !revealing && player.isOnline() && !choices.containsKey(player.getUniqueId())) {
                player.openInventory(buildChoiceMenu(player));
            }
        });
    }

    // ------------------------------------------------------------------ game flow

    /**
     * Handle a player choice (menu click or the /rps command).
     *
     * @param player Player making the choice
     * @param choice rock, paper or scissors
     */
    public void makeChoice(Player player, String choice) {
        if (!player.equals(player1) && !player.equals(player2)) {
            return;
        }
        Choice parsed = Choice.parse(choice);
        if (parsed == null) {
            MessageUtil.sendMessage(player, "&cChoix invalide : rock, paper ou scissors.");
            return;
        }
        if (revealing || finished || choices.containsKey(player.getUniqueId())) {
            return;
        }
        choices.put(player.getUniqueId(), parsed);
        MessageUtil.sendMessage(player, "&aTu as choisi : &e" + parsed.label);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        if (choices.size() == 2) {
            resolveRound();
        } else {
            player.openInventory(buildChoiceMenu(player));
        }
    }

    private void startTimer() {
        timeLeft = CHOICE_SECONDS;
        if (taskId != -1) {
            Bukkit.getScheduler().cancelTask(taskId);
        }
        taskId = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L).getTaskId();
    }

    /**
     * Every second: update the clock; a player who did not choose in time gets a random choice.
     */
    private void tick() {
        if (revealing || finished) {
            return;
        }
        timeLeft--;
        for (Player player : Arrays.asList(player1, player2)) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof RpsHolder) {
                player.getOpenInventory().getTopInventory().setItem(INFO_SLOT, infoItem(choices.get(player.getUniqueId())));
            }
        }
        if (timeLeft <= 0) {
            for (Player player : Arrays.asList(player1, player2)) {
                if (!choices.containsKey(player.getUniqueId())) {
                    Choice forced = Choice.values()[random.nextInt(3)];
                    choices.put(player.getUniqueId(), forced);
                    MessageUtil.sendMessage(player, "&cTemps écoulé ! Choix au hasard : &e" + forced.label);
                }
            }
            resolveRound();
        }
    }

    /**
     * Both choices are known: reveal them, then either replay (tie) or finish the game.
     */
    private void resolveRound() {
        if (revealing || finished) {
            return;
        }
        revealing = true;
        if (taskId != -1) {
            Bukkit.getScheduler().cancelTask(taskId);
            taskId = -1;
        }
        Choice first = choices.get(player1.getUniqueId());
        Choice second = choices.get(player2.getUniqueId());
        boolean tie = first == second;
        String verdict = tie ? "&eÉgalité !" : (first.beats(second) ? "&a" + player1.getName() + " gagne !" : "&a" + player2.getName() + " gagne !");
        openRevealMenus(first, second, verdict);
        for (Player player : Arrays.asList(player1, player2)) {
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 0.8f);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> afterReveal(first, second, tie), REVEAL_TICKS);
    }

    private void afterReveal(Choice first, Choice second, boolean tie) {
        if (finished) {
            return;
        }
        if (tie && replays < MAX_REPLAYS) {
            replays++;
            choices.clear();
            revealing = false;
            MessageUtil.sendMessage(player1, "&eÉgalité ! On rejoue (" + replays + "/" + MAX_REPLAYS + ").");
            MessageUtil.sendMessage(player2, "&eÉgalité ! On rejoue (" + replays + "/" + MAX_REPLAYS + ").");
            openMenus();
            startTimer();
            return;
        }
        Player winner;
        Player loser;
        if (tie) {
            winner = random.nextBoolean() ? player1 : player2;
            MessageUtil.broadcast("&6Égalité encore... mais dans No Game No Life, il n'y a pas d'égalité ! Gagnant tiré au sort : &e" + winner.getName());
        } else {
            winner = first.beats(second) ? player1 : player2;
        }
        loser = winner.equals(player1) ? player2 : player1;
        MessageUtil.broadcast("&6" + player1.getName() + " : " + first.label + " — " + player2.getName() + " : " + second.label + ". Gagnant : &e" + winner.getName() + "&6 !");
        finish(winner, loser);
    }

    /**
     * End the game: close the menus, apply the wager and unregister the game.
     */
    private void finish(Player winner, Player loser) {
        finished = true;
        HandlerList.unregisterAll(this);
        for (Player player : Arrays.asList(player1, player2)) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof RpsHolder) {
                player.closeInventory();
            }
        }
        applyWagerResult(winner, loser);
        plugin.getCommandManager().getRpsCommand().unregisterGame(player1.getUniqueId().toString() + "-" + player2.getUniqueId().toString());
    }

    /**
     * Apply the results of the wager
     *
     * @param winner Winner of the challenge
     * @param loser Loser of the challenge
     */
    private void applyWagerResult(Player winner, Player loser) {
        switch (wager) {
            case "diamonds":
                // Implementation would depend on how you want to handle resource transfer
                MessageUtil.sendMessage(winner, "&aYou won the challenge! " + loser.getName() +
                        " owes you 3 diamonds.");
                MessageUtil.sendMessage(loser, "&cYou lost the challenge! You owe " +
                        winner.getName() + " 3 diamonds.");
                break;

            case "levels":
                // Transfer 5 XP levels from loser to winner
                int loserLevels = Math.min(5, loser.getLevel());
                loser.setLevel(loser.getLevel() - loserLevels);
                winner.setLevel(winner.getLevel() + loserLevels);

                MessageUtil.sendMessage(winner, "&aYou won the challenge! You received " +
                        loserLevels + " XP levels from " + loser.getName() + ".");
                MessageUtil.sendMessage(loser, "&cYou lost the challenge! You lost " +
                        loserLevels + " XP levels to " + winner.getName() + ".");
                break;

            case "hearts":
                // Remove un coeur (2 HP -> Et l'envoie à l'autre)
                NGNLPlayer loserNGNLPlayer = plugin.getPlayerManager().getNGNLPlayer(loser.getUniqueId());
                NGNLPlayer winnerNGNLPlayer = plugin.getPlayerManager().getNGNLPlayer(winner.getUniqueId());

                if (loserNGNLPlayer != null && winnerNGNLPlayer != null) {
                    // Perdant -2 coeurs
                    AttributeInstance loserHealthAttr = loser.getAttribute(Attribute.MAX_HEALTH);
                    if (loserHealthAttr != null) {
                        double newHealth = Math.max(2.0, loserHealthAttr.getBaseValue() - 2.0);
                        loserHealthAttr.setBaseValue(newHealth);
                    }

                    // Gagnat +2 hehe
                    AttributeInstance winnerHealthAttr = winner.getAttribute(Attribute.MAX_HEALTH);
                    if (winnerHealthAttr != null) {
                        winnerHealthAttr.setBaseValue(winnerHealthAttr.getBaseValue() + 2.0);
                    }

                    MessageUtil.sendMessage(winner, "&aYou won the challenge! " + loser.getName() + " lost 1 heart and you gained 1!");
                    MessageUtil.sendMessage(loser, "&cYou lost the challenge! You lost 1 heart permanently.");
                }
                break;

            case "information":
                // Winner can ask a question that loser must answer truthfully
                MessageUtil.sendMessage(winner, "&aYou won the challenge! You can ask " +
                        loser.getName() + " one question that they must answer truthfully.");
                MessageUtil.sendMessage(loser, "&cYou lost the challenge! You must answer one question from " +
                        winner.getName() + " truthfully.");
                break;
        }

        // Broadcast result
        MessageUtil.broadcast("&6Challenge between " + winner.getName() + " and " +
                loser.getName() + " has ended!");
        MessageUtil.broadcast("&6" + winner.getName() + " has won the challenge with wager: " + wager + "!");
    }

    @Override
    public boolean hasPlayer(UUID playerId) {
        return player1.getUniqueId().equals(playerId) || player2.getUniqueId().equals(playerId);
    }

    /**
     * Get player 1
     *
     * @return Player 1
     */
    public Player getPlayer1() {
        return player1;
    }

    /**
     * Get player 2
     *
     * @return Player 2
     */
    public Player getPlayer2() {
        return player2;
    }

    /**
     * Get the wager
     *
     * @return Wager
     */
    public String getWager() {
        return wager;
    }
}