package be.thespattt.ngnl.minigame.games;

import be.thespattt.ngnl.NoGameNoLife;
import be.thespattt.ngnl.minigame.MiniGameBase;
import be.thespattt.ngnl.minigame.MiniGameType;
import be.thespattt.ngnl.util.MessageUtil;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

// Working
// Every obstacle section starts and ends on the base level and is fully reachable (gaps of at most 3 blocks).
public class ParkourMiniGame extends MiniGameBase implements Listener {
    private boolean gameActive = false;
    private final Map<UUID, ItemStack[]> playerInventories = new HashMap<>();
    private final Map<UUID, ItemStack[]> playerArmorContents = new HashMap<>();
    private final Map<UUID, Integer> playerCheckpoints = new HashMap<>();
    private final Map<UUID, Long> playerStartTimes = new HashMap<>();
    private final Map<UUID, Long> playerCompletionTimes = new HashMap<>();

    private Location courseStartLocation;
    private final int courseLength = 90;
    private final int courseWidth = 5;
    private final int courseHeight = 20;
    private final int totalCheckpoints = 5;

    private final Map<Integer, Location> player1Checkpoints = new HashMap<>();
    private final Map<Integer, Location> player2Checkpoints = new HashMap<>();

    private static final String CHECKPOINT_ITEM_NAME = ChatColor.GREEN + "Return to Checkpoint";
    private static final String FORFEIT_ITEM_NAME = ChatColor.RED + "Forfeit Race";

    private final List<Integer> checkpointPositions = new ArrayList<>();
    private final List<ParkourSection> courseSections = new ArrayList<>();

    private static final int SIMPLE_JUMPS = 0;
    private static final int STAIRS = 1;
    private static final int ICE_PATH = 2;
    private static final int FENCE_JUMPS = 3;
    private static final int LADDER_CLIMB = 4;
    private static final int ZIGZAG = 5;
    private static final int NARROW_BEAM = 6;
    private static final int SECTION_TYPES = 7;
    private static final Material PATH_BLOCK = Material.MAGENTA_STAINED_GLASS;

    public class ParkourSection {
        int type;
        int startZ;
        int endZ;
        int baseY;

        public ParkourSection(int type, int startZ, int endZ, int baseY) {
            this.type = type;
            this.startZ = startZ;
            this.endZ = endZ;
            this.baseY = baseY;
        }
    }

    public ParkourMiniGame(NoGameNoLife plugin, UUID player1UUID, UUID player2UUID, boolean player1WonPvP) {
        super(plugin, player1UUID, player2UUID, MiniGameType.PARKOUR, player1WonPvP);
    }

    @Override
    protected void onGameStart() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        storePlayerInventories();
        setupParkourCourse();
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

        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
    }

    private void giveUtilityItems(Player player) {
        ItemStack checkpointItem = createCheckpointItem();
        ItemStack forfeitItem = createForfeitItem();

        player.getInventory().setItem(7, checkpointItem);
        player.getInventory().setItem(8, forfeitItem);
    }

    private ItemStack createCheckpointItem() {
        ItemStack item = new ItemStack(Material.ENDER_PEARL);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(CHECKPOINT_ITEM_NAME);
            meta.setUnbreakable(true);
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ATTRIBUTES);
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Right-click to return to your last checkpoint");
            meta.setLore(lore);
            item.setItemMeta(meta);
        }

        return item;
    }

    private ItemStack createForfeitItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(FORFEIT_ITEM_NAME);
            meta.setUnbreakable(true);
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ATTRIBUTES);
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Right-click to forfeit the race");
            meta.setLore(lore);
            item.setItemMeta(meta);
        }

        return item;
    }

    private void setupParkourCourse() {
        World world = getOrCreateMinigameWorld();
        if (world == null) return;

        generateCourseLocation();
        calculateCheckpointPositions();
        generateCourseDesign();

        preloadChunksAndThen(world, courseStartLocation, Math.max(courseLength, courseWidth) * 2, () -> {
            buildParkourCourse(world);
            setupCheckpoints(world);
            teleportPlayersToStart();
            giveUtilityItems(getPlayer1());
            giveUtilityItems(getPlayer2());
            showInstructions();
            resetPlayerProgress();
            startCountdown();
        });
    }

    private void generateCourseLocation() {
        World world = getOrCreateMinigameWorld();
        int x = ThreadLocalRandom.current().nextInt(100, 1001) * (ThreadLocalRandom.current().nextBoolean() ? 1 : -1);
        int z = ThreadLocalRandom.current().nextInt(100, 1001) * (ThreadLocalRandom.current().nextBoolean() ? 1 : -1);
        int y = 100;
        courseStartLocation = new Location(world, x, y, z);
    }

    private void calculateCheckpointPositions() {
        checkpointPositions.clear();
        int segmentLength = courseLength / (totalCheckpoints - 1);

        for (int i = 0; i < totalCheckpoints; i++) {
            if (i == 0) {
                checkpointPositions.add(0);
            } else if (i == totalCheckpoints - 1) {
                checkpointPositions.add(courseLength);
            } else {
                checkpointPositions.add(i * segmentLength);
            }
        }
    }

    private void generateCourseDesign() {
        courseSections.clear();
        Random random = new Random();
        int lastObstacleType = -1;

        int sectionsPerCheckpoint = 3;
        int totalSections = (totalCheckpoints - 1) * sectionsPerCheckpoint;

        for (int i = 0; i < totalSections; i++) {
            int checkpointIndex = i / sectionsPerCheckpoint;
            int sectionInCheckpoint = i % sectionsPerCheckpoint;

            int checkpointStart = checkpointPositions.get(checkpointIndex);
            int checkpointEnd = checkpointPositions.get(checkpointIndex + 1);

            // Reduce available space to account for 3-block gaps
            int availableSpace = checkpointEnd - checkpointStart - (sectionsPerCheckpoint * 3);
            int sectionLength = Math.max(10, availableSpace / sectionsPerCheckpoint); // Minimum 5 blocks per section

            // Calculate actual start/end with 3-block spacing
            int sectionStart = checkpointStart + 3 + (sectionInCheckpoint * (sectionLength + 3));
            int sectionEnd = sectionStart + sectionLength;

            // Ensure we don't go past checkpoint
            if (sectionEnd > checkpointEnd - 3) {
                sectionEnd = checkpointEnd - 3;
            }

            int obstacleType;
            do {
                obstacleType = random.nextInt(SECTION_TYPES);
            } while (obstacleType == lastObstacleType);

            lastObstacleType = obstacleType;
            int baseY = courseStartLocation.getBlockY();

            ParkourSection section = new ParkourSection(obstacleType, sectionStart, sectionEnd, baseY);
            courseSections.add(section);
        }
    }

    public void preloadChunksAndThen(World world, Location center, int radius, Runnable onLoaded) {
        int chunkRadius = (int) Math.ceil(radius / 16.0);
        Set<Chunk> chunksToLoad = loadChunks(center, world, chunkRadius);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (chunksToLoad.stream().anyMatch(chunk -> !chunk.isLoaded())) return;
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

    private void buildParkourCourse(World world) {
        int startX = courseStartLocation.getBlockX();
        int startY = courseStartLocation.getBlockY();
        int startZ = courseStartLocation.getBlockZ();

        clearArea(world, startX, startY, startZ);
        buildStartingPlatform(world, startX, startY, startZ);
        buildDividingWall(world, startX, startY, startZ);
        buildCoursesFromDesign(world, startX, startY, startZ);
        buildFinishLine(world, startX, startY, startZ);
    }

    private void clearArea(World world, int startX, int startY, int startZ) {
        for (int x = -courseWidth - 5; x <= courseWidth * 2 + 5; x++) {
            for (int z = -5; z <= courseLength + 5; z++) {
                for (int y = -15; y <= courseHeight + 5; y++) {
                    world.getBlockAt(startX + x, startY + y, startZ + z).setType(Material.AIR);
                }
            }
        }
    }

    private void buildStartingPlatform(World world, int startX, int startY, int startZ) {
        for (int x = -courseWidth; x <= -1; x++) {
            for (int z = -1; z <= 2; z++) {
                world.getBlockAt(startX + x, startY, startZ + z).setType(Material.QUARTZ_BLOCK);
            }
        }

        for (int x = 1; x <= courseWidth; x++) {
            for (int z = -1; z <= 2; z++) {
                world.getBlockAt(startX + x, startY, startZ + z).setType(Material.QUARTZ_BLOCK);
            }
        }
    }

    private void buildDividingWall(World world, int startX, int startY, int startZ) {
        for (int z = -5; z <= courseLength + 5; z++) {
            for (int y = 1; y <= courseHeight + 3; y++) {
                world.getBlockAt(startX, startY + y, startZ + z).setType(Material.BARRIER);
            }
        }
    }

    private void buildCoursesFromDesign(World world, int startX, int startY, int startZ) {
        int leftCenterX = startX - (courseWidth / 2);
        int rightCenterX = startX + (courseWidth / 2);

        for (ParkourSection section : courseSections) {
            buildObstacleSection(world, leftCenterX, startY, startZ, section);
            buildObstacleSection(world, rightCenterX, startY, startZ, section);
        }
    }

    /**
     * Build one obstacle section of a lane. Every section is linked to its neighbours by a short bridge so
     * the course is always continuous, and every builder returns to the base level at its end.
     *
     * @param world   Mini-game world
     * @param centerX Centre of the lane
     * @param baseY   Base level of the course
     * @param baseZ   Z of the start of the course
     * @param section Section to build
     */
    private void buildObstacleSection(World world, int centerX, int baseY, int baseZ, ParkourSection section) {
        buildBridge(world, centerX, baseY, baseZ + section.startZ - 2, baseZ + section.startZ);
        switch (section.type) {
            case SIMPLE_JUMPS -> buildSimpleJumps(world, centerX, baseY, baseZ, section);
            case STAIRS -> buildStairs(world, centerX, baseY, baseZ, section);
            case ICE_PATH -> buildIcePath(world, centerX, baseY, baseZ, section);
            case FENCE_JUMPS -> buildFenceJumps(world, centerX, baseY, baseZ, section);
            case LADDER_CLIMB -> buildLadderClimb(world, centerX, baseY, baseZ, section);
            case ZIGZAG -> buildZigzag(world, centerX, baseY, baseZ, section);
            default -> buildNarrowBeam(world, centerX, baseY, baseZ, section);
        }
        buildBridge(world, centerX, baseY, baseZ + section.endZ - 1, baseZ + section.endZ + 2);
    }

    /**
     * Straight line of path blocks between two Z coordinates (inclusive).
     */
    private void buildBridge(World world, int centerX, int y, int fromZ, int toZ) {
        for (int z = fromZ; z <= toZ; z++) {
            world.getBlockAt(centerX, y, z).setType(PATH_BLOCK);
        }
    }

    /**
     * Isolated blocks with gaps of 1 to 3 blocks; the lateral shift stays small so every jump is possible,
     * and a block one level higher is only used after a short gap.
     */
    private void buildSimpleJumps(World world, int centerX, int y, int baseZ, ParkourSection section) {
        Random random = new Random();
        int z = section.startZ;
        int x = 0;
        while (z < section.endZ - 4) {
            int gap = 1 + random.nextInt(3);
            int shift = gap >= 3 ? 0 : random.nextInt(3) - 1;
            int rise = (gap <= 2 && random.nextInt(5) == 0) ? 1 : 0;
            z += gap + 1;
            x = Math.max(-1, Math.min(1, x + shift));
            world.getBlockAt(centerX + x, y + rise, baseZ + z).setType(PATH_BLOCK);
            if (rise == 1) {
                // step back down next to the raised block so the next jump starts from the base level again
                world.getBlockAt(centerX + x, y + rise, baseZ + z + 1).setType(PATH_BLOCK);
                world.getBlockAt(centerX + x, y, baseZ + z + 2).setType(PATH_BLOCK);
                z += 2;
            }
        }
        buildBridge(world, centerX + x, y, baseZ + z, baseZ + z + 1);
        shiftBackToCentre(world, centerX, y, baseZ + z + 1, x);
    }

    /**
     * Link the lateral position of a lane back to its centre with blocks laid along X.
     */
    private void shiftBackToCentre(World world, int centerX, int y, int z, int x) {
        for (int step = x; step != 0; step -= Integer.signum(step)) {
            world.getBlockAt(centerX + step, y, z).setType(PATH_BLOCK);
        }
        world.getBlockAt(centerX, y, z).setType(PATH_BLOCK);
    }

    /**
     * A staircase up (one block every two blocks of length) and back down to the base level.
     */
    private void buildStairs(World world, int centerX, int y, int baseZ, ParkourSection section) {
        int length = section.endZ - section.startZ;
        int steps = Math.max(2, Math.min(4, length / 4));
        int z = section.startZ;
        for (int i = 1; i <= steps; i++) {
            z += 2;
            buildBridge(world, centerX, y + i, baseZ + z, baseZ + z + 1);
            z += 1;
        }
        z += 2;
        for (int i = steps - 1; i >= 0; i--) {
            buildBridge(world, centerX, y + i, baseZ + z, baseZ + z + 1);
            z += 2;
        }
    }

    /**
     * A slippery strip of blue ice, three blocks wide, with glass walls on both sides.
     */
    private void buildIcePath(World world, int centerX, int y, int baseZ, ParkourSection section) {
        for (int z = section.startZ; z < section.endZ; z++) {
            for (int x = -1; x <= 1; x++) {
                world.getBlockAt(centerX + x, y, baseZ + z).setType(Material.BLUE_ICE);
            }
            world.getBlockAt(centerX - 2, y + 1, baseZ + z).setType(Material.GLASS);
            world.getBlockAt(centerX + 2, y + 1, baseZ + z).setType(Material.GLASS);
        }
    }

    /**
     * A solid floor with fences across the lane every four blocks: jump over each of them.
     */
    private void buildFenceJumps(World world, int centerX, int y, int baseZ, ParkourSection section) {
        for (int z = section.startZ; z < section.endZ; z++) {
            for (int x = -1; x <= 1; x++) {
                world.getBlockAt(centerX + x, y, baseZ + z).setType(Material.SMOOTH_STONE);
            }
            if ((z - section.startZ) % 4 == 3) {
                for (int x = -1; x <= 1; x++) {
                    world.getBlockAt(centerX + x, y + 1, baseZ + z).setType(Material.OAK_FENCE);
                }
            }
        }
    }

    /**
     * A tower with a ladder, a short platform on top and a staircase down to the base level.
     */
    private void buildLadderClimb(World world, int centerX, int y, int baseZ, ParkourSection section) {
        int towerZ = section.startZ + 2;
        int height = 4;
        for (int dy = 0; dy <= height; dy++) {
            world.getBlockAt(centerX, y + dy, baseZ + towerZ).setType(PATH_BLOCK);
            if (dy > 0) {
                Block ladder = world.getBlockAt(centerX, y + dy, baseZ + towerZ - 1);
                ladder.setType(Material.LADDER, false);
                org.bukkit.block.data.Directional data = (org.bukkit.block.data.Directional) ladder.getBlockData();
                data.setFacing(BlockFace.NORTH);   // the ladder leans on the tower, which is to its south
                ladder.setBlockData(data, false);
            }
        }
        world.getBlockAt(centerX, y, baseZ + towerZ - 1).setType(PATH_BLOCK);
        buildBridge(world, centerX, y + height, baseZ + towerZ, baseZ + towerZ + 1);
        int z = towerZ + 2;
        for (int dy = height - 1; dy >= 0 && z < section.endZ + 3; dy--) {
            buildBridge(world, centerX, y + dy, baseZ + z, baseZ + z);
            z += 1;
        }
        buildBridge(world, centerX, y, baseZ + z, baseZ + section.endZ - 1);
    }

    /**
     * Blocks that alternate left and right of the lane with a gap of one or two blocks.
     */
    private void buildZigzag(World world, int centerX, int y, int baseZ, ParkourSection section) {
        int side = 1;
        for (int z = section.startZ + 1; z < section.endZ - 2; z += 2) {
            world.getBlockAt(centerX + side, y, baseZ + z).setType(PATH_BLOCK);
            world.getBlockAt(centerX, y, baseZ + z + 1).setType(Material.AIR);
            side = -side;
        }
        shiftBackToCentre(world, centerX, y, baseZ + section.endZ - 1, 1);
    }

    /**
     * A one-block-wide beam of half slabs with a few missing blocks to jump over.
     */
    private void buildNarrowBeam(World world, int centerX, int y, int baseZ, ParkourSection section) {
        for (int z = section.startZ; z < section.endZ; z++) {
            boolean hole = (z - section.startZ) % 6 == 5;
            world.getBlockAt(centerX, y, baseZ + z).setType(hole ? Material.AIR : Material.STONE_BRICK_SLAB);
        }
    }

    private void buildFinishLine(World world, int startX, int startY, int startZ) {
        for (int x = -courseWidth; x <= -1; x++) {
            for (int z = courseLength; z <= courseLength + 3; z++) {
                world.getBlockAt(startX + x, startY, startZ + z).setType(Material.GOLD_BLOCK);
            }
        }

        for (int x = 1; x <= courseWidth; x++) {
            for (int z = courseLength; z <= courseLength + 3; z++) {
                world.getBlockAt(startX + x, startY, startZ + z).setType(Material.GOLD_BLOCK);
            }
        }

        for (int x = -courseWidth; x <= courseWidth; x++) {
            if (x == 0) continue;
            world.getBlockAt(startX + x, startY + 3, startZ + courseLength + 2).setType(Material.GLOWSTONE);
        }
    }

    private void setupCheckpoints(World world) {
        int startX = courseStartLocation.getBlockX();
        int startY = courseStartLocation.getBlockY();
        int startZ = courseStartLocation.getBlockZ();

        player1Checkpoints.put(0, new Location(world, startX - (courseWidth / 2), startY + 1, startZ + 1));
        player2Checkpoints.put(0, new Location(world, startX + (courseWidth / 2), startY + 1, startZ + 1));

        for (int i = 1; i < totalCheckpoints - 1; i++) {
            int checkpointZ = checkpointPositions.get(i);

            world.getBlockAt(startX - (courseWidth / 2), startY, startZ + checkpointZ).setType(Material.EMERALD_BLOCK);
            world.getBlockAt(startX + (courseWidth / 2), startY, startZ + checkpointZ).setType(Material.EMERALD_BLOCK);

            player1Checkpoints.put(i, new Location(world, startX - (courseWidth / 2), startY + 1, startZ + checkpointZ));
            player2Checkpoints.put(i, new Location(world, startX + (courseWidth / 2), startY + 1, startZ + checkpointZ));
        }

        player1Checkpoints.put(totalCheckpoints - 1, new Location(world, startX - (courseWidth / 2), startY + 1, startZ + courseLength + 1));
        player2Checkpoints.put(totalCheckpoints - 1, new Location(world, startX + (courseWidth / 2), startY + 1, startZ + courseLength + 1));
    }

    private void teleportPlayersToStart() {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        if (player1 != null && player1Checkpoints.containsKey(0)) {
            player1.teleport(player1Checkpoints.get(0));
        }

        if (player2 != null && player2Checkpoints.containsKey(0)) {
            player2.teleport(player2Checkpoints.get(0));
        }
    }

    private void resetPlayerProgress() {
        playerCheckpoints.put(player1UUID, 0);
        playerCheckpoints.put(player2UUID, 0);
        playerStartTimes.clear();
        playerCompletionTimes.clear();
    }

    private void showInstructions() {
        Player player1 = getPlayer1();
        Player player2 = getPlayer2();

        String header = "&6⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯⎯";
        MessageUtil.sendMessage(player1, header);
        MessageUtil.sendMessage(player2, header);

        MessageUtil.sendMessage(player1, "&6Parkour &e- Minigame Instructions");
        MessageUtil.sendMessage(player2, "&6Parkour &e- Minigame Instructions");

        MessageUtil.sendMessage(player1, "&7• Race to the finish line against your opponent");
        MessageUtil.sendMessage(player2, "&7• Race to the finish line against your opponent");

        MessageUtil.sendMessage(player1, "&7• Hit each &aEmerald Checkpoint &7to track your progress");
        MessageUtil.sendMessage(player2, "&7• Hit each &aEmerald Checkpoint &7to track your progress");

        MessageUtil.sendMessage(player1, "&7• Use the &aEnder Pearl &7to return to your last checkpoint");
        MessageUtil.sendMessage(player2, "&7• Use the &aEnder Pearl &7to return to your last checkpoint");

        MessageUtil.sendMessage(player1, "&7• Use the &cBarrier &7to forfeit if you're stuck");
        MessageUtil.sendMessage(player2, "&7• Use the &cBarrier &7to forfeit if you're stuck");

        MessageUtil.sendMessage(player1, "&7• Reach the &6Gold Finish Line &7first to win!");
        MessageUtil.sendMessage(player2, "&7• Reach the &6Gold Finish Line &7first to win!");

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
                    MessageUtil.sendMessage(player1, "&eRace starting in " + countdown + "...");
                    MessageUtil.sendMessage(player2, "&eRace starting in " + countdown + "...");

                    player1.playSound(player1.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);
                    player2.playSound(player2.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);

                    if (player1Checkpoints.containsKey(0)) player1.teleport(player1Checkpoints.get(0));
                    if (player2Checkpoints.containsKey(0)) player2.teleport(player2Checkpoints.get(0));

                    countdown--;
                } else {
                    MessageUtil.sendMessage(player1, "&aGO! Race to the finish!");
                    MessageUtil.sendMessage(player2, "&aGO! Race to the finish!");

                    player1.playSound(player1.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
                    player2.playSound(player2.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);

                    long startTime = System.currentTimeMillis();
                    playerStartTimes.put(player1UUID, startTime);
                    playerStartTimes.put(player2UUID, startTime);

                    gameActive = true;
                    this.cancel();
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!gameActive) return;

        Player player = event.getPlayer();
        if (!isParticipant(player)) return;

        player.setFallDistance(0);

        handleCheckpoints(player);
        handleFalling(player);
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!gameActive) return;

        Player player = event.getPlayer();
        if (!isParticipant(player)) return;

        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        ItemStack item = event.getItem();
        if (item == null) return;

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        String displayName = meta.getDisplayName();

        if (displayName.equals(CHECKPOINT_ITEM_NAME)) {
            event.setCancelled(true);
            teleportToLastCheckpoint(player);
        } else if (displayName.equals(FORFEIT_ITEM_NAME)) {
            event.setCancelled(true);
            handleForfeit(player);
        }
    }

    private void handleForfeit(Player player) {
        UUID playerUUID = player.getUniqueId();
        UUID opponentUUID = playerUUID.equals(player1UUID) ? player2UUID : player1UUID;

        Player opponent = Bukkit.getPlayer(opponentUUID);

        if (opponent != null) {
            MessageUtil.sendMessage(player, "&cYou have forfeited the race!");
            MessageUtil.sendMessage(opponent, "&aYour opponent has forfeited the race! You win!");

            endGame(opponentUUID);
        }
    }

    private void handleCheckpoints(Player player) {
        UUID playerUUID = player.getUniqueId();
        int currentCheckpoint = playerCheckpoints.getOrDefault(playerUUID, 0);
        Map<Integer, Location> checkpoints = playerUUID.equals(player1UUID) ? player1Checkpoints : player2Checkpoints;
        Block blockBelow = player.getLocation().subtract(0, 1, 0).getBlock();

        if (blockBelow.getType() == Material.EMERALD_BLOCK) {
            for (int i = 1; i < totalCheckpoints - 1; i++) {
                Location checkpointLoc = checkpoints.get(i);

                if (isBlockNearCheckpoint(blockBelow, checkpointLoc.clone().subtract(0, 1, 0))) {
                    if (i > currentCheckpoint) {
                        playerCheckpoints.put(playerUUID, i);
                        MessageUtil.sendMessage(player, "&aCheckpoint " + i + " reached!");
                        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
                    }
                    break;
                }
            }
        }

        if (blockBelow.getType() == Material.GOLD_BLOCK) {
            if (hasAllCheckpoints(playerUUID)) {
                handleFinish(player);
            } else {
                MessageUtil.sendMessage(player, "&cYou must hit all checkpoints before finishing!");
            }
        }
    }

    private boolean hasAllCheckpoints(UUID playerUUID) {
        int playerCheckpoint = playerCheckpoints.getOrDefault(playerUUID, 0);
        return playerCheckpoint >= totalCheckpoints - 2;
    }

    private boolean isBlockNearCheckpoint(Block block, Location checkpointLoc) {
        return block.getX() == checkpointLoc.getBlockX() &&
                block.getY() == checkpointLoc.getBlockY() &&
                block.getZ() == checkpointLoc.getBlockZ();
    }

    private void handleFalling(Player player) {
        if (player.getLocation().getY() < courseStartLocation.getY() - 10) {
            teleportToLastCheckpoint(player);
        }
    }

    private void teleportToLastCheckpoint(Player player) {
        UUID playerUUID = player.getUniqueId();
        int checkpoint = playerCheckpoints.getOrDefault(playerUUID, 0);
        Map<Integer, Location> checkpoints = playerUUID.equals(player1UUID) ? player1Checkpoints : player2Checkpoints;

        if (checkpoints.containsKey(checkpoint)) {
            player.teleport(checkpoints.get(checkpoint));
            MessageUtil.sendMessage(player, "&eReturned to checkpoint " + checkpoint);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 1.0f);
        } else {
            player.teleport(checkpoints.get(0));
            MessageUtil.sendMessage(player, "&eReturned to the start");
        }
    }

    private void handleFinish(Player player) {
        UUID playerUUID = player.getUniqueId();

        if (playerCompletionTimes.containsKey(playerUUID)) {
            return;
        }

        long finishTime = System.currentTimeMillis();
        long startTime = playerStartTimes.getOrDefault(playerUUID, finishTime);
        long completionTime = finishTime - startTime;
        playerCompletionTimes.put(playerUUID, completionTime);

        String timeString = formatTime(completionTime);
        MessageUtil.sendMessage(player, "&6You finished the parkour in " + timeString + "!");

        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        createFinishFireworks(player.getLocation());

        checkRaceEnd();
    }

    private String formatTime(long millis) {
        long seconds = millis / 1000;
        long ms = millis % 1000;
        return seconds + "." + ms + "s";
    }

    private void createFinishFireworks(Location location) {
        World world = location.getWorld();
        if (world == null) return;

        world.spawnParticle(Particle.TOTEM_OF_UNDYING, location.add(0, 1, 0), 50, 1, 1, 1, 0.3);
        world.spawnParticle(Particle.FLAME, location, 30, 0.5, 0.5, 0.5, 0.05);
    }

    private void checkRaceEnd() {
        boolean player1Finished = playerCompletionTimes.containsKey(player1UUID);
        boolean player2Finished = playerCompletionTimes.containsKey(player2UUID);

        if (player1Finished && player2Finished) {
            long player1Time = playerCompletionTimes.get(player1UUID);
            long player2Time = playerCompletionTimes.get(player2UUID);

            if (player1Time <= player2Time) {
                endGame(player1UUID);
            } else {
                endGame(player2UUID);
            }
            return;
        }

        if (player1Finished && !player2Finished) {
            startFinishTimeout(player2UUID);
        } else if (player2Finished && !player1Finished) {
            startFinishTimeout(player1UUID);
        }
    }

    private void startFinishTimeout(UUID playerUUID) {
        new BukkitRunnable() {
            int countdown = 30;

            @Override
            public void run() {
                if (!gameActive) {
                    this.cancel();
                    return;
                }

                if (playerCompletionTimes.containsKey(playerUUID)) {
                    this.cancel();
                    checkRaceEnd();
                    return;
                }

                Player player = Bukkit.getPlayer(playerUUID);

                if (countdown <= 0) {
                    this.cancel();

                    UUID winnerUUID = playerUUID.equals(player1UUID) ? player2UUID : player1UUID;
                    endGame(winnerUUID);

                    if (player != null) {
                        MessageUtil.sendMessage(player, "&cTime's up! Your opponent wins the race.");
                    }
                    return;
                }

                if (countdown <= 5 || countdown == 10 || countdown == 20) {
                    if (player != null) {
                        MessageUtil.sendMessage(player, "&eYour opponent already finished! You have " + countdown + " seconds left.");
                    }
                }

                countdown--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    private boolean isParticipant(Player player) {
        return player.getUniqueId().equals(player1UUID) || player.getUniqueId().equals(player2UUID);
    }

    @Override
    public void endGame(UUID winnerUUID) {
        if (!gameActive) return;

        gameActive = false;

        Player player1 = getPlayer1();
        Player player2 = getPlayer2();
        Player winner = Bukkit.getPlayer(winnerUUID);

        super.endGame(winnerUUID);

        if (player1 != null && player2 != null && winner != null) {
            String winnerName = winner.getName();
            MessageUtil.sendMessage(player1, "&6Parkour Race has ended! &aWinner: &e" + winnerName);
            MessageUtil.sendMessage(player2, "&6Parkour Race has ended! &aWinner: &e" + winnerName);

            if (playerCompletionTimes.containsKey(player1UUID)) {
                String timeStr = formatTime(playerCompletionTimes.get(player1UUID));
                MessageUtil.sendMessage(player1, "&eYour time: &b" + timeStr);
                MessageUtil.sendMessage(player2, "&ePlayer 1's time: &b" + timeStr);
            } else {
                MessageUtil.sendMessage(player1, "&eYou did not finish the course.");
                MessageUtil.sendMessage(player2, "&ePlayer 1 did not finish the course.");
            }

            if (playerCompletionTimes.containsKey(player2UUID)) {
                String timeStr = formatTime(playerCompletionTimes.get(player2UUID));
                MessageUtil.sendMessage(player1, "&ePlayer 2's time: &b" + timeStr);
                MessageUtil.sendMessage(player2, "&eYour time: &b" + timeStr);
            } else {
                MessageUtil.sendMessage(player1, "&ePlayer 2 did not finish the course.");
                MessageUtil.sendMessage(player2, "&eYou did not finish the course.");
            }

            winner.playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);

            Player loser = winner.equals(player1) ? player2 : player1;
            if (loser != null) {
                loser.playSound(loser.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            }
        }

        teleportToSafeLocation();
        restorePlayerInventories();

        PlayerMoveEvent.getHandlerList().unregister(this);
        PlayerInteractEvent.getHandlerList().unregister(this);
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