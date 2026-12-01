package be.thespattt.ngnl.minigame.games;

import be.thespattt.ngnl.NoGameNoLife;
import be.thespattt.ngnl.minigame.MiniGameBase;
import be.thespattt.ngnl.minigame.MiniGameType;
import be.thespattt.ngnl.util.MessageUtil;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Egg;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerEggThrowEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

// Eggs fly fast and straight and pass through players; the arena is a small two-floor sealed tower above a water basin.
public class SpleggMiniGame extends MiniGameBase implements Listener {
    private boolean gameActive = false;
    private final Map<UUID, ItemStack[]> playerInventories = new HashMap<>();
    private final Map<UUID, ItemStack[]> playerArmorContents = new HashMap<>();
    private final Map<Location, Integer> blockHealth = new HashMap<>();
    private Location arenaCenter;
    private int arenaSize = 8;
    private int arenaLayers = 2;
    private static final int LAYER_SPACING = 5;
    private static final double EGG_SPEED = 2.4;
    private static final long EGG_LIFETIME_TICKS = 50L;
    private int eggRefillTask = -1;

    public SpleggMiniGame(NoGameNoLife plugin, UUID player1UUID, UUID player2UUID, boolean player1WonPvP) {
        super(plugin, player1UUID, player2UUID, MiniGameType.SPLEGG, player1WonPvP);
    }

    @Override
    protected void onGameStart() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        storePlayerInventories();
        setupSpleggArena();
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
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
    }

    private void restorePlayerInventories() {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        if (player1 != null && playerInventories.containsKey(player1UUID)) restoreInventory(player1);
        if (player2 != null && playerInventories.containsKey(player2UUID)) restoreInventory(player2);
    }

    private void restoreInventory(Player player) {
        player.getInventory().clear();
        player.getInventory().setContents(playerInventories.get(player.getUniqueId()));
        player.getInventory().setArmorContents(playerArmorContents.get(player.getUniqueId()));
        playerInventories.remove(player.getUniqueId());
        playerArmorContents.remove(player.getUniqueId());
    }

    private void setupSpleggArena() {
        World world = getOrCreateMinigameWorld();
        if (world == null) return;

        int x = ThreadLocalRandom.current().nextInt(100, 1001) * (ThreadLocalRandom.current().nextBoolean() ? 1 : -1);
        int z = ThreadLocalRandom.current().nextInt(100, 1001) * (ThreadLocalRandom.current().nextBoolean() ? 1 : -1);
        int y = 100;

        arenaCenter = new Location(world, x, y, z);

        preloadChunksAndThen(world, arenaCenter, 64, () -> {
            buildArena(world, arenaCenter);
            teleportPlayers();
            giveEggs();
            showInstructions();
            startCountdown();
        });
    }

    public void preloadChunksAndThen(World world, Location center, int radius, Runnable onLoaded) {
        int chunkRadius = (int) Math.ceil(radius / 16.0);
        Set<Chunk> chunksToLoad = loadChunks(center, world, chunkRadius);

        new BukkitRunnable() {
            @Override
            public void run() {
                if(chunksToLoad.stream().anyMatch(chunk -> !chunk.isLoaded())) return;
                cancel();
                onLoaded.run();
            }
        }.runTaskTimer(plugin, 2L, 2L);
    }

    private Set<Chunk> loadChunks(Location center, World world, int chunkRadius) {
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

    /**
     * Build the arena: a sealed tower of two stone floors above a water basin, closed by glass walls and an
     * invisible ceiling. Everything is placed without physics updates so nothing can flow or fall.
     *
     * @param world  Mini-game world
     * @param center Centre of the top floor
     */
    private void buildArena(World world, Location center) {
        blockHealth.clear();
        int bottom = -LAYER_SPACING * arenaLayers;
        clearVolume(world, center, bottom - 2, 8);
        buildBasin(world, center, bottom);
        for (int layer = 0; layer < arenaLayers; layer++) {
            buildFloor(world, center, -LAYER_SPACING * layer);
        }
        buildWalls(world, center, bottom + 1, 5);
    }

    /**
     * Set a block relative to the arena centre, without physics.
     */
    private void setBlock(World world, Location center, int dx, int dy, int dz, Material material) {
        world.getBlockAt(center.getBlockX() + dx, center.getBlockY() + dy, center.getBlockZ() + dz).setType(material, false);
    }

    /**
     * Empty the volume of the arena (and a margin) from a previous game.
     */
    private void clearVolume(World world, Location center, int minY, int maxY) {
        int range = arenaSize + 1;
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                for (int y = minY; y <= maxY; y++) {
                    setBlock(world, center, x, y, z, Material.AIR);
                }
            }
        }
    }

    /**
     * Water basin at the bottom of the tower: a stone floor and three layers of water.
     */
    private void buildBasin(World world, Location center, int bottom) {
        for (int x = -arenaSize; x <= arenaSize; x++) {
            for (int z = -arenaSize; z <= arenaSize; z++) {
                setBlock(world, center, x, bottom, z, Material.STONE_BRICKS);
                for (int y = 1; y <= 3; y++) {
                    setBlock(world, center, x, bottom + y, z, Material.WATER);
                }
            }
        }
    }

    /**
     * One breakable floor: every block takes three egg hits (see handleBlockDamage).
     */
    private void buildFloor(World world, Location center, int y) {
        for (int x = -arenaSize + 1; x <= arenaSize - 1; x++) {
            for (int z = -arenaSize + 1; z <= arenaSize - 1; z++) {
                setBlock(world, center, x, y, z, Material.STONE);
                blockHealth.put(world.getBlockAt(center.getBlockX() + x, center.getBlockY() + y, center.getBlockZ() + z).getLocation(), 3);
            }
        }
    }

    /**
     * Glass walls on the four sides from the basin to the top, and an invisible ceiling above the top floor.
     */
    private void buildWalls(World world, Location center, int fromY, int height) {
        for (int x = -arenaSize; x <= arenaSize; x++) {
            for (int z = -arenaSize; z <= arenaSize; z++) {
                boolean edge = Math.abs(x) == arenaSize || Math.abs(z) == arenaSize;
                if (edge) {
                    for (int y = fromY; y <= height; y++) {
                        setBlock(world, center, x, y, z, Material.GLASS);
                    }
                } else {
                    setBlock(world, center, x, height + 1, z, Material.BARRIER);
                }
            }
        }
    }

    private void teleportPlayers() {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        if (player1 != null) player1.teleport(arenaCenter.clone().add(-arenaSize / 2.0 + 0.5, 1, 0.5));
        if (player2 != null) player2.teleport(arenaCenter.clone().add(arenaSize / 2.0 + 0.5, 1, 0.5));
    }

    private void giveEggs() {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        ItemStack eggs = createEggStack();

        if (player1 != null) player1.getInventory().addItem(eggs.clone());
        if (player2 != null) player2.getInventory().addItem(eggs.clone());
    }

    private ItemStack createEggStack() {
        ItemStack eggs = new ItemStack(Material.EGG, 16);
        ItemMeta meta = eggs.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.YELLOW + "Splegg Shooter");
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Shoot to break blocks!");
            lore.add(ChatColor.GRAY + "Break blocks under your opponent to win!");
            meta.setLore(lore);
            eggs.setItemMeta(meta);
        }
        return eggs;
    }

    // New method to handle egg refill after throwing
    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!gameActive) return;

        if (!(event.getEntity() instanceof Egg)) return;

        if (!(event.getEntity().getShooter() instanceof Player)) return;

        Player shooter = (Player) event.getEntity().getShooter();

        if (!isParticipant(shooter)) return;

        makeEggFlyStraight(event.getEntity());

        // Immediately refill egg to maximum amount in the same slot
        Bukkit.getScheduler().runTask(plugin, () -> {
            ItemStack eggs = shooter.getInventory().getItem(0);
            if (eggs != null && eggs.getType() == Material.EGG) {
                eggs.setAmount(16); // Always keep at maximum
            } else {
                shooter.getInventory().setItem(0, createEggStack());
            }
        });
    }

    /**
     * Make an egg fast and gravity-free so it flies straight where the player aims, and remove it after a
     * short lifetime so it never flies away forever.
     *
     * @param egg Egg just thrown
     */
    private void makeEggFlyStraight(org.bukkit.entity.Entity egg) {
        egg.setGravity(false);
        egg.setVelocity(egg.getVelocity().normalize().multiply(EGG_SPEED));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (egg.isValid()) {
                egg.remove();
            }
        }, EGG_LIFETIME_TICKS);
    }

    private void startEggRefill() {
        // This method is kept for backup in case something goes wrong with the immediate refill
        if (eggRefillTask != -1) {
            Bukkit.getScheduler().cancelTask(eggRefillTask);
        }

        eggRefillTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!gameActive) {
                    cancel();
                    return;
                }

                Player player1 = getPlayer1();
                Player player2 = getPlayer2();

                if (player1 != null) {
                    ItemStack eggs = player1.getInventory().getItem(0);
                    if (eggs != null && eggs.getType() == Material.EGG) {
                        eggs.setAmount(16); // Always refill to maximum
                    } else {
                        player1.getInventory().setItem(0, createEggStack());
                    }
                }

                if (player2 != null) {
                    ItemStack eggs = player2.getInventory().getItem(0);
                    if (eggs != null && eggs.getType() == Material.EGG) {
                        eggs.setAmount(16); // Always refill to maximum
                    } else {
                        player2.getInventory().setItem(0, createEggStack());
                    }
                }
            }
        }.runTaskTimer(plugin, 100L, 100L).getTaskId(); // 5 seconds (as backup)
    }

    private void showInstructions() {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        String header = "&6⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯";
        MessageUtil.sendMessage(player1, header);
        MessageUtil.sendMessage(player2, header);

        MessageUtil.sendMessage(player1, "&6Splegg &e- Minigame Instructions");
        MessageUtil.sendMessage(player2, "&6Splegg &e- Minigame Instructions");

        MessageUtil.sendMessage(player1, "&7• Shoot eggs at the blocks to damage them");
        MessageUtil.sendMessage(player2, "&7• Shoot eggs at the blocks to damage them");

        MessageUtil.sendMessage(player1, "&7• Blocks change color as they get damaged: &aGreen &7→ &6Orange &7→ &cRed &7→ disappear");
        MessageUtil.sendMessage(player2, "&7• Blocks change color as they get damaged: &aGreen &7→ &6Orange &7→ &cRed &7→ disappear");

        MessageUtil.sendMessage(player1, "&7• Try to make your opponent fall into the water below");
        MessageUtil.sendMessage(player2, "&7• Try to make your opponent fall into the water below");

        MessageUtil.sendMessage(player1, "&7• You have unlimited eggs! Shoot as many as you want!");
        MessageUtil.sendMessage(player2, "&7• You have unlimited eggs! Shoot as many as you want!");

        MessageUtil.sendMessage(player1, header);
        MessageUtil.sendMessage(player2, header);
    }

    private void startCountdown() {
        new BukkitRunnable() {
            int countdown = 5;

            @Override
            public void run() {
                Player player1 = getPlayer1();
                Player player2 = getPlayer2();

                if (countdown > 0) {
                    MessageUtil.sendMessage(player1, "&eGame starting in " + countdown + "...");
                    MessageUtil.sendMessage(player2, "&eGame starting in " + countdown + "...");

                    player1.playSound(player1.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);
                    player2.playSound(player2.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);

                    countdown--;
                } else {
                    MessageUtil.sendMessage(player1, "&aGO! Start shooting eggs!");
                    MessageUtil.sendMessage(player2, "&aGO! Start shooting eggs!");

                    player1.playSound(player1.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
                    player2.playSound(player2.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);

                    gameActive = true;
                    this.cancel();
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    @EventHandler
    public void onEggThrow(PlayerEggThrowEvent event) {
        event.setHatching(false);
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!gameActive) return;

        if (!(event.getEntity() instanceof Egg)) return;

        if (!(event.getEntity().getShooter() instanceof Player)) return;

        Player shooter = (Player) event.getEntity().getShooter();

        if (!isParticipant(shooter)) return;

        // Eggs pass through players: only blocks are hit, so the aim is never blocked by the opponent.
        if (event.getHitEntity() != null) {
            event.setCancelled(true);
            return;
        }
        if (event.getHitBlock() == null) return;

        Block hitBlock = event.getHitBlock();

        handleBlockDamage(hitBlock);
    }

    private void handleBlockDamage(Block block) {
        if (!blockHealth.containsKey(block.getLocation())) return;

        int health = blockHealth.get(block.getLocation());

        health--;

        if (health <= 0) {
            block.setType(Material.AIR);
            blockHealth.remove(block.getLocation());
            block.getWorld().playSound(block.getLocation(), Sound.BLOCK_STONE_BREAK, 1.0f, 1.0f);
            block.getWorld().spawnParticle(Particle.BLOCK_CRUMBLE, block.getLocation().add(0.5, 0.5, 0.5), 30, 0.5, 0.5, 0.5, block.getBlockData());
        } else {
            if (health == 2) {
                block.setType(Material.LIME_CONCRETE);
                block.getWorld().playSound(block.getLocation(), Sound.BLOCK_STONE_HIT, 1.0f, 1.0f);
            } else if (health == 1) {
                block.setType(Material.ORANGE_CONCRETE);
                block.getWorld().playSound(block.getLocation(), Sound.BLOCK_STONE_HIT, 1.0f, 0.8f);
            }
            blockHealth.put(block.getLocation(), health);
            block.getWorld().spawnParticle(Particle.BLOCK_CRUMBLE, block.getLocation().add(0.5, 0.5, 0.5), 10, 0.3, 0.3, 0.3, block.getBlockData());
        }
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!gameActive) return;

        Player player = event.getPlayer();
        if (!isParticipant(player)) return;

        // Check if player fell into water
        if (player.getLocation().getBlock().getType() == Material.WATER) {
            handlePlayerLost(player);
        }
    }

    private boolean isParticipant(Player player) {
        return player.getUniqueId().equals(player1UUID) || player.getUniqueId().equals(player2UUID);
    }

    private void handlePlayerLost(Player player) {
        if (!gameActive) return;

        gameActive = false;

        UUID winnerUUID;
        if (player.getUniqueId().equals(player1UUID)) {
            winnerUUID = player2UUID;
        } else {
            winnerUUID = player1UUID;
        }
        endGame(winnerUUID);
    }

    @Override
    public void endGame(UUID winnerUUID) {
        if (eggRefillTask != -1) {
            Bukkit.getScheduler().cancelTask(eggRefillTask);
            eggRefillTask = -1;
        }

        super.endGame(winnerUUID);

        Player player1 = getPlayer1();
        Player player2 = getPlayer2();
        Player winner = Bukkit.getPlayer(winnerUUID);

        if (player1 != null && player2 != null && winner != null) {
            MessageUtil.sendMessage(player1, "&6Splegg Mini-Game has ended! Winner: " + winner.getName());
            MessageUtil.sendMessage(player2, "&6Splegg Mini-Game has ended! Winner: " + winner.getName());

            winner.playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);

            Player loser = winner.equals(player1) ? player2 : player1;
            loser.playSound(loser.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        }

        teleportToSafeLocation();
        restorePlayerInventories();

        // Unregister events
        PlayerMoveEvent.getHandlerList().unregister(this);
        PlayerEggThrowEvent.getHandlerList().unregister(this);
        ProjectileHitEvent.getHandlerList().unregister(this);
        ProjectileLaunchEvent.getHandlerList().unregister(this); // Unregister the new event handler
    }

    private void teleportToSafeLocation() {
        World world = getOrCreateMinigameWorld();
        if (world != null) {
            Location safeLocation = new Location(world, 0, 80, 0);
            if (getPlayer1() != null) getPlayer1().teleport(safeLocation);
            if (getPlayer2() != null) getPlayer2().teleport(safeLocation);
        }
    }
}