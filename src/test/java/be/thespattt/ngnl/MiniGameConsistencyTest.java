package be.thespattt.ngnl;

import be.thespattt.ngnl.minigame.MiniGameType;
import be.thespattt.ngnl.player.faction.FactionType;
import be.thespattt.ngnl.role.RoleType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that every mini-game is wired, that the fixed TODOs stay fixed and that the resource pack carries the
 * icons used by rock-paper-scissors and chess.
 */
class MiniGameConsistencyTest {

    private static final String GAMES = "src/main/java/be/thespattt/ngnl/minigame/games/";

    @Test
    void everyMiniGameTypeIsStartedByTheEngine() throws IOException {
        String engine = TestFiles.read("src/main/java/be/thespattt/ngnl/minigame/MiniGameEngine.java");
        for (MiniGameType type : MiniGameType.values()) {
            assertTrue(engine.contains("case " + type.name() + ":") || engine.contains("case " + type.name() + " ->"),
                    "MiniGameEngine has no case for " + type);
        }
        assertEquals(13, MiniGameType.values().length, "Oracle Card was removed: 13 mini-games remain");
        assertFalse(java.util.Arrays.stream(MiniGameType.values()).anyMatch(type -> type.name().contains("ORACLE")));
    }

    @Test
    void fixedMiniGamesHaveNoTodoLeft() throws IOException {
        for (String file : new String[]{"SpleefMiniGame", "SumoMiniGame", "SpleggMiniGame", "ParkourMiniGame", "MemoryMiniGame",
                "WordChainBattleMiniGame", "ChessMiniGame", "RockPaperScissorsGame"}) {
            assertFalse(TestFiles.read(GAMES + file + ".java").contains("TODO"), file + " still has a TODO");
        }
        assertFalse(TestFiles.read("src/main/java/be/thespattt/ngnl/command/commands/NGNLCommand.java").contains("TODO: Implement settings GUI"));
    }

    @Test
    void wordChainChecksTheBundledDictionaryOnly() throws IOException {
        String game = TestFiles.read(GAMES + "WordChainBattleMiniGame.java");
        assertTrue(game.contains("dictionary.contains("));
        assertFalse(game.contains("HttpURLConnection"), "the word check must not call a web API");
    }

    @Test
    void timeoutMustLetEndGameNotifyTheEngine() throws IOException {
        // endGame() returns early when isActive is already false: timeoutGame() must not clear it first,
        // otherwise the engine never learns that the game ended and the players stay "in a mini-game" forever.
        String base = TestFiles.read("src/main/java/be/thespattt/ngnl/minigame/MiniGameBase.java");
        int start = base.indexOf("public void timeoutGame()");
        String body = base.substring(start, base.indexOf("public boolean hasPlayer", start));
        assertFalse(body.contains("isActive = false;"));
        assertTrue(body.contains("endGame(winnerUUID)"));
    }

    @Test
    void tetoIsAnOldDeus() {
        assertEquals(FactionType.OLD_DEUS, RoleType.TETO.getFaction());
    }

    @Test
    void cardTextsCoverEveryRoleForThePacklessFallback() throws IOException {
        YamlConfiguration texts = YamlConfiguration.loadConfiguration(TestFiles.reader("src/main/resources/cards/texts.yml"));
        ConfigurationSection roles = texts.getConfigurationSection("roles");
        assertNotNull(roles);
        for (RoleType role : RoleType.values()) {
            String base = role.name() + ".";
            assertNotNull(roles.getString(base + "name"), role + " has no name");
            assertFalse(roles.getMapList(base + "mining").isEmpty(), role + " has no mining text");
            assertFalse(roles.getMapList(base + "finale").isEmpty(), role + " has no finale text");
        }
    }

    @Test
    void packContainsRockPaperScissorsAndChessModels() throws IOException {
        java.util.List<String> names = new java.util.ArrayList<>(java.util.List.of("rps_rock", "rps_paper", "rps_scissors"));
        for (String color : new String[]{"white", "black"}) {
            for (String piece : new String[]{"pawn", "rook", "knight", "bishop", "queen", "king"}) {
                names.add("chess_" + color + "_" + piece);
            }
        }
        try (ZipFile zip = new ZipFile(TestFiles.path("src/main/resources/resourcepack/NGNL-ResourcePack.zip").toFile())) {
            for (String name : names) {
                for (String path : new String[]{"assets/ngnl/items/" + name + ".json", "assets/ngnl/models/item/" + name + ".json",
                        "assets/ngnl/textures/item/" + name + ".png"}) {
                    ZipEntry entry = zip.getEntry(path);
                    assertNotNull(entry, "pack entry missing: " + path);
                }
            }
        }
    }
}
