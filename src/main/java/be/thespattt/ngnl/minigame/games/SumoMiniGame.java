package be.thespattt.ngnl.minigame.games;

import be.thespattt.ngnl.NoGameNoLife;
import be.thespattt.ngnl.minigame.MiniGameBase;
import be.thespattt.ngnl.minigame.MiniGameType;
import be.thespattt.ngnl.util.MessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

// The arena is a sealed basin (see buildSumoArena): the water cannot overflow and the walls keep players inside.
public class SumoMiniGame extends MiniGameBase implements Listener {
    private int player1Score = 0;
    private int player2Score = 0;
    private boolean roundActive = false;
    private final Map<UUID, ItemStack[]> playerInventories = new HashMap<>();
    private final Map<UUID, ItemStack[]> playerArmorContents = new HashMap<>();
    private final Map<UUID, GameMode> playerGameModes = new HashMap<>();
    private Location arenaCenter;
    private final int ARENA_RADIUS = 4;

    public SumoMiniGame(NoGameNoLife plugin, UUID player1UUID, UUID player2UUID, boolean player1WonPvP) {
        super(plugin, player1UUID, player2UUID, MiniGameType.SUMO, player1WonPvP);
    }

    @Override
    protected void onGameStart() {
        Bukkit.getPluginManager().registerEvents(this, plugin);

        storePlayerInventories();
        setPlayersGameMode(GameMode.SURVIVAL);
        startNewRound();
    }

    private void storePlayerInventories() {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        if (player1 != null) saveInventory(player1);
        if (player2 != null) saveInventory(player2);
    }

    private void saveInventory(Player player) {
        playerInventories.put(player.getUniqueId(), player.getInventory().getContents());
        playerArmorContents.put(player.getUniqueId(), player.getInventory().getArmorContents());
        playerGameModes.put(player.getUniqueId(), player.getGameMode());
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
    }

    private void setPlayersGameMode(GameMode gameMode) {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        if (player1 != null) player1.setGameMode(gameMode);
        if (player2 != null) player2.setGameMode(gameMode);
    }

    private void restorePlayerInventories() {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        if (player1 != null && playerInventories.containsKey(player1UUID)) {
            restoreInventory(player1);
        }

        if (player2 != null && playerInventories.containsKey(player2UUID)) {
            restoreInventory(player2);
        }
    }

    private void restoreInventory(Player player) {
        UUID playerUUID = player.getUniqueId();

        // Restore inventory contents
        player.getInventory().clear();
        player.getInventory().setContents(playerInventories.get(playerUUID));
        player.getInventory().setArmorContents(playerArmorContents.get(playerUUID));

        // Restore game mode
        GameMode previousGameMode = playerGameModes.getOrDefault(playerUUID, GameMode.SURVIVAL);
        player.setGameMode(previousGameMode);

        // Clean up maps
        playerInventories.remove(playerUUID);
        playerArmorContents.remove(playerUUID);
        playerGameModes.remove(playerUUID);
    }

    public void preloadChunksAndThen(World world, Location center, int radius, Runnable onLoaded) {
        int chunkRadius = (int) Math.ceil(radius / 16.0);

        Set<Chunk> chunksToLoad = loadingChunks(center, world, chunkRadius);

        new BukkitRunnable() {
            @Override
            public void run() {
                if(chunksToLoad.stream().anyMatch(chunk -> !chunk.isLoaded())) return;
                cancel();
                onLoaded.run();
            }
        }.runTaskTimer(plugin, 2L, 2L);
    }

    private Set<Chunk> loadingChunks(Location center, World world, int chunkRadius) {
        Set<Chunk> chunksToLoad = new HashSet<>();
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                Chunk chunk = world.getChunkAt(center.getBlockX() / 16 + dx, center.getBlockZ() / 16 + dz);
                chunksToLoad.add(chunk);
                chunk.load(true);
            }
        }
        return chunksToLoad;
    }

    private void setupSumoArena() {
        World world = getOrCreateMinigameWorld();
        if (world == null) return;

        int x = ThreadLocalRandom.current().nextInt(100, 1001) * (ThreadLocalRandom.current().nextBoolean() ? 1 : -1);
        int z = ThreadLocalRandom.current().nextInt(100, 1001) * (ThreadLocalRandom.current().nextBoolean() ? 1 : -1);
        int y = 72; // Set a consistent height

        arenaCenter = new Location(world, x, y, z);

        preloadChunksAndThen(world, arenaCenter, ARENA_RADIUS * 2, () -> {
            buildSumoArena(world, arenaCenter);
            teleportPlayersToArena();
            startCountdown();
        });
    }

    /**
     * Build the sumo arena: a round platform above a sealed water basin, closed on every side by walls.
     * The basin is built from the bottom up (floor, walls, then water) so the water can never leak out.
     *
     * @param world  Mini-game world
     * @param center Centre of the platform (top layer of the platform)
     */
    private void buildSumoArena(World world, Location center) {
        int outer = ARENA_RADIUS + 2;
        clearArenaVolume(world, center, outer);
        buildBasinFloorAndWalls(world, center, outer);
        fillBasinWater(world, center, outer - 1);
        buildPlatform(world, center);
        buildInvisibleCeilingWalls(world, center, outer);
        setArenaBlock(world, center, 0, 1, 0, Material.YELLOW_CONCRETE);
    }

    /**
     * Replace one block of the arena (offsets are relative to the arena centre).
     */
    private void setArenaBlock(World world, Location center, int dx, int dy, int dz, Material material) {
        world.getBlockAt(center.getBlockX() + dx, center.getBlockY() + dy, center.getBlockZ() + dz).setType(material, false);
    }

    /**
     * Empty the whole volume of the arena (and a margin) so leftovers of a previous round disappear.
     */
    private void clearArenaVolume(World world, Location center, int outer) {
        for (int x = -outer - 1; x <= outer + 1; x++) {
            for (int z = -outer - 1; z <= outer + 1; z++) {
                for (int y = -6; y <= 6; y++) {
                    setArenaBlock(world, center, x, y, z, Material.AIR);
                }
            }
        }
    }

    /**
     * Solid floor (y = -5) and solid walls (y = -5 .. -1) of the basin.
     */
    private void buildBasinFloorAndWalls(World world, Location center, int outer) {
        for (int x = -outer; x <= outer; x++) {
            for (int z = -outer; z <= outer; z++) {
                setArenaBlock(world, center, x, -5, z, Material.BLACK_CONCRETE);
                boolean wall = Math.abs(x) == outer || Math.abs(z) == outer;
                if (wall) {
                    for (int y = -4; y <= -1; y++) {
                        setArenaBlock(world, center, x, y, z, Material.BLACK_CONCRETE);
                    }
                }
            }
        }
    }

    /**
     * Fill the basin with water on three layers (y = -4 .. -2), below the platform.
     */
    private void fillBasinWater(World world, Location center, int inner) {
        for (int x = -inner; x <= inner; x++) {
            for (int z = -inner; z <= inner; z++) {
                for (int y = -4; y <= -2; y++) {
                    setArenaBlock(world, center, x, y, z, Material.WATER);
                }
            }
        }
    }

    /**
     * Round platform of concrete on top of the water.
     */
    private void buildPlatform(World world, Location center) {
        for (int x = -ARENA_RADIUS; x <= ARENA_RADIUS; x++) {
            for (int z = -ARENA_RADIUS; z <= ARENA_RADIUS; z++) {
                if (Math.sqrt(x * x + z * z) <= ARENA_RADIUS) {
                    setArenaBlock(world, center, x, 0, z, Material.GRAY_CONCRETE);
                    setArenaBlock(world, center, x, -1, z, Material.GRAY_CONCRETE);
                }
            }
        }
    }

    /**
     * Invisible barrier walls above the basin: nobody can leave the arena by jumping over the edge.
     */
    private void buildInvisibleCeilingWalls(World world, Location center, int outer) {
        for (int x = -outer; x <= outer; x++) {
            for (int z = -outer; z <= outer; z++) {
                if (Math.abs(x) == outer || Math.abs(z) == outer) {
                    for (int y = 0; y <= 5; y++) {
                        setArenaBlock(world, center, x, y, z, Material.BARRIER);
                    }
                }
            }
        }
    }

    private void teleportPlayersToArena() {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        if (player1 != null) {
            Location player1Pos = arenaCenter.clone().add(-2, 1, 0);
            player1Pos.setDirection(new Vector(1, 0, 0)); // Face toward center/opponent
            player1.teleport(player1Pos);
        }

        if (player2 != null) {
            Location player2Pos = arenaCenter.clone().add(2, 1, 0);
            player2Pos.setDirection(new Vector(-1, 0, 0)); // Face toward center/opponent
            player2.teleport(player2Pos);
        }
    }

    private void startCountdown() {
        new BukkitRunnable() {
            int countdown = 3;

            @Override
            public void run() {
                Player player1 = getPlayer1();
                Player player2 = getPlayer2();

                if (countdown > 0) {
                    // Display countdown
                    if (player1 != null) {
                        player1.sendTitle(
                                ChatColor.YELLOW + Integer.toString(countdown),
                                ChatColor.GOLD + "Get ready to fight!",
                                0, 20, 10
                        );
                    }

                    if (player2 != null) {
                        player2.sendTitle(
                                ChatColor.YELLOW + Integer.toString(countdown),
                                ChatColor.GOLD + "Get ready to fight!",
                                0, 20, 10
                        );
                    }

                    // Play sound
                    if (player1 != null) player1.playSound(player1.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);
                    if (player2 != null) player2.playSound(player2.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);

                    countdown--;
                } else {
                    // Start the round
                    if (player1 != null) {
                        player1.sendTitle(
                                ChatColor.GREEN + "FIGHT!",
                                ChatColor.GOLD + "Knock your opponent off!",
                                0, 20, 10
                        );
                    }

                    if (player2 != null) {
                        player2.sendTitle(
                                ChatColor.GREEN + "FIGHT!",
                                ChatColor.GOLD + "Knock your opponent off!",
                                0, 20, 10
                        );
                    }

                    // Play sound
                    if (player1 != null) player1.playSound(player1.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
                    if (player2 != null) player2.playSound(player2.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);

                    roundActive = true;
                    giveRoleSticks();
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!roundActive) return;

        Player player = event.getPlayer();
        if (!isParticipant(player)) return;

        // Check if player is in the water or fell off
        Material blockType = player.getLocation().getBlock().getType();

        if (blockType == Material.WATER ||
                player.getLocation().getY() < arenaCenter.getY() - 1.5) {

            // Run task to ensure sync
            Bukkit.getScheduler().runTask(plugin, () -> {
                handlePlayerFell(player);
            });
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();

        // No block breaking allowed during sumo
        if (isParticipant(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        // Only allow knockback, no actual damage
        if (event.getDamager() instanceof Player && event.getEntity() instanceof Player) {
            Player damager = (Player) event.getDamager();
            Player victim = (Player) event.getEntity();

            if (isParticipant(damager) && isParticipant(victim) && roundActive) {
                event.setDamage(0);
                consumeKnockbackStick(damager);
            } else if (isParticipant(damager) || isParticipant(victim)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageEvent event) {
        // Prevent all damage to participants except knockback from other players
        if (event.getEntity() instanceof Player) {
            Player player = (Player) event.getEntity();

            if (isParticipant(player)) {
                // Allow only knockback from other players
                if (event instanceof EntityDamageByEntityEvent) {
                    EntityDamageByEntityEvent entityEvent = (EntityDamageByEntityEvent) event;
                    if (entityEvent.getDamager() instanceof Player && isParticipant((Player) entityEvent.getDamager())) {
                        event.setDamage(0);
                        return;
                    }
                }

                // Cancel all other damage
                event.setCancelled(true);
            }
        }
    }

    /**
     * Give the Knockback stick to Ivan and Nonna at the start of every round (one use per round).
     */
    private void giveRoleSticks() {
        for (Player player : new Player[]{getPlayer1(), getPlayer2()}) {
            if (player == null) {
                continue;
            }
            var ngnlPlayer = plugin.getPlayerManager().getNGNLPlayer(player.getUniqueId());
            if (ngnlPlayer == null || ngnlPlayer.getRole() == null) {
                continue;
            }
            var roleType = ngnlPlayer.getRole().getRoleType();
            if (roleType == be.thespattt.ngnl.role.RoleType.IVAN || roleType == be.thespattt.ngnl.role.RoleType.NONNA) {
                plugin.getItemManager().giveSpecialItem(player, "knockback_stick");
                MessageUtil.sendMessage(player, "&aBâton de recul reçu : une utilisation pour cette manche !");
            }
        }
    }

    /**
     * Remove the Knockback stick from a player's hand once it has hit (one use per round).
     *
     * @param damager Player who just hit with his item
     */
    private void consumeKnockbackStick(Player damager) {
        ItemStack held = damager.getInventory().getItemInMainHand();
        if (plugin.getItemManager().isKnockbackStick(held)) {
            damager.getInventory().setItemInMainHand(null);
        }
    }

    private boolean isParticipant(Player player) {
        return player.getUniqueId().equals(player1UUID) || player.getUniqueId().equals(player2UUID);
    }

    private void handlePlayerFell(Player player) {
        if (!roundActive) return;

        roundActive = false;

        if (player.getUniqueId().equals(player1UUID)) {
            player2Score++;
            MessageUtil.sendMessage(player, "&cYou were knocked off! Your opponent won the round.");
            MessageUtil.sendMessage(getPlayer2(), "&aYour opponent fell! You won the round.");
        } else if (player.getUniqueId().equals(player2UUID)) {
            player1Score++;
            MessageUtil.sendMessage(player, "&cYou were knocked off! Your opponent won the round.");
            MessageUtil.sendMessage(getPlayer1(), "&aYour opponent fell! You won the round.");
        }

        // Report scores
        MessageUtil.sendMessage(getPlayer1(), "&6Score: &eYou " + player1Score + " - " + player2Score + " Opponent");
        MessageUtil.sendMessage(getPlayer2(), "&6Score: &eYou " + player2Score + " - " + player1Score + " Opponent");

        checkGameEnd();
    }

    private void checkGameEnd() {
        if (player1Score >= 2) {
            endGame(player1UUID);
        } else if (player2Score >= 2) {
            endGame(player2UUID);
        } else {
            // Start a new round after a short delay
            Bukkit.getScheduler().runTaskLater(plugin, this::startNewRound, 60L);
        }
    }

    private void startNewRound() {
        roundActive = false;
        setupSumoArena();
    }

    @Override
    public void endGame(UUID winnerUUID) {
        roundActive = false;

        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        if (player1 != null && player2 != null) {
            Player winner = Bukkit.getPlayer(winnerUUID);
            if (winner != null) {
                String winnerName = winner.getName();
                MessageUtil.sendMessage(player1, "&6Sumo Mini-Game has ended! &aWinner: &e" + winnerName);
                MessageUtil.sendMessage(player2, "&6Sumo Mini-Game has ended! &aWinner: &e" + winnerName);

                // Final score announcement
                MessageUtil.sendMessage(player1, "&6Final score: &e" + player1Score + " - " + player2Score);
                MessageUtil.sendMessage(player2, "&6Final score: &e" + player2Score + " - " + player1Score);
            }
        }

        restorePlayerInventories();
        super.endGame(winnerUUID);

        PlayerMoveEvent.getHandlerList().unregister(this);
        BlockBreakEvent.getHandlerList().unregister(this);
        EntityDamageByEntityEvent.getHandlerList().unregister(this);
        EntityDamageEvent.getHandlerList().unregister(this);
        HandlerList.unregisterAll(this);
    }
}
