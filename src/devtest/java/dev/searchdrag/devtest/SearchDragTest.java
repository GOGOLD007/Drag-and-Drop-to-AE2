package dev.searchdrag.devtest;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.client.gui.AEBaseScreen;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import com.mojang.logging.LogUtils;
import dev.searchdrag.SearchFields;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * Dev-only self-test driver. With SEARCHDRAG_SELFTEST=terminal (or crafting, pattern) it creates a flat creative
 * world, builds an energy cell, cable and that AE2 terminal, and opens it. While the terminal is open it writes
 * {@code searchdrag-test/state.txt} every tick: the search box's position in window pixels and its text, so a
 * script can drag onto it with real mouse input and check the result. Writing a name into
 * {@code searchdrag-test/shot} takes a screenshot with that name.
 */
@Mod("searchdragtest")
public final class SearchDragTest {
    private static final Logger LOG = LogUtils.getLogger();

    private final String terminal = System.getenv("SEARCHDRAG_SELFTEST");
    private final Path dir = FMLPaths.GAMEDIR.get().resolve("searchdrag-test");
    private int ticks;
    private int stage;
    private int stageStart;
    private String lastState = "";

    public SearchDragTest() {
        if (terminal == null || FMLEnvironment.dist != Dist.CLIENT) {
            return;
        }
        LOG.info("searchdrag self-test enabled for terminal '{}'", terminal);
        MinecraftForge.EVENT_BUS.addListener(this::onTick);
    }

    private void next() {
        stage++;
        stageStart = ticks;
        LOG.info("searchdrag self-test stage {}", stage);
    }

    private void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        try {
            switch (stage) {
                case 0 -> {
                    if (mc.screen instanceof TitleScreen && ticks > 40) {
                        createWorld(mc);
                        next();
                    }
                }
                case 1 -> {
                    if (mc.player != null && mc.getSingleplayerServer() != null && ticks - stageStart > 60) {
                        mc.getSingleplayerServer().execute(() -> build(mc));
                        next();
                    }
                }
                case 2 -> {
                    if (ticks - stageStart > 60) {
                        mc.getSingleplayerServer().execute(() -> open(mc));
                        next();
                    }
                }
                default -> {
                    writeState(mc);
                    takeScreenshotIfAsked(mc);
                }
            }
        } catch (Exception e) {
            LOG.error("searchdrag self-test failed", e);
        }
    }

    private void createWorld(Minecraft mc) {
        String name = "searchdrag-" + System.currentTimeMillis();
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(1L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions());
    }

    private BlockPos cablePos(ServerPlayer player) {
        return player.blockPosition().east(3).above();
    }

    private void build(Minecraft mc) {
        ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        player.setYRot(-90); // face east, toward the terminal
        BlockPos cable = cablePos(player);
        level.setBlock(cable.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState(), 3);
        PartHelper.setPart(level, cable, null, player, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        var part = switch (terminal) {
            case "crafting" -> AEParts.CRAFTING_TERMINAL.asItem();
            case "pattern" -> AEParts.PATTERN_ENCODING_TERMINAL.asItem();
            case "access" -> AEParts.PATTERN_ACCESS_TERMINAL.asItem();
            default -> AEParts.TERMINAL.asItem();
        };
        PartHelper.setPart(level, cable, Direction.WEST, player, part);
        LOG.info("searchdrag self-test built {} at {}", terminal, cable);
    }

    private void open(Minecraft mc) {
        ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        BlockPos cable = cablePos(player);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(cable).add(-0.45, 0, 0), Direction.WEST, cable, false);
        var result = level.getBlockState(cable).use(level, player, InteractionHand.MAIN_HAND, hit);
        LOG.info("searchdrag self-test opened terminal: {}", result);
    }

    private void writeState(Minecraft mc) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("screen=").append(mc.screen == null ? "none" : mc.screen.getClass().getName()).append('\n');
        if (mc.screen instanceof AEBaseScreen<?> screen) {
            double scale = mc.getWindow().getGuiScale();
            List<EditBox> boxes = SearchFields.find(screen);
            for (EditBox box : boxes) {
                sb.append("box=").append((int) ((box.getX() + box.getWidth() / 2.0) * scale)).append(',')
                        .append((int) ((box.getY() + box.getHeight() / 2.0) * scale)).append('\n');
                sb.append("text=").append(box.getValue()).append('\n');
                sb.append("focused=").append(box.isFocused()).append('\n');
            }
            sb.append("repoSearch=").append(repoSearch(screen)).append('\n');
            sb.append("window=").append(mc.getWindow().getWidth()).append('x').append(mc.getWindow().getHeight())
                    .append(" scale=").append(scale).append('\n');
        }
        String state = sb.toString();
        if (!state.equals(lastState)) {
            lastState = state;
            Files.createDirectories(dir);
            Path tmp = dir.resolve("state.tmp");
            Files.writeString(tmp, state);
            Files.move(tmp, dir.resolve("state.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            LOG.info("searchdrag self-test state:\n{}", state);
        }
    }

    /** The search string the ME terminal's item repo is actually filtering by, to prove the box's responder ran. */
    private static String repoSearch(Object screen) {
        for (Class<?> c = screen.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField("repo");
                f.setAccessible(true);
                Object repo = f.get(screen);
                return String.valueOf(repo.getClass().getMethod("getSearchString").invoke(repo));
            } catch (NoSuchFieldException e) {
                // keep looking
            } catch (ReflectiveOperationException e) {
                return "?";
            }
        }
        return "-";
    }

    private void takeScreenshotIfAsked(Minecraft mc) throws IOException {
        Path request = dir.resolve("shot");
        if (Files.exists(request)) {
            String name = Files.readString(request).strip();
            Files.delete(request);
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(),
                    msg -> LOG.info("searchdrag self-test screenshot: {}", msg.getString()));
        }
    }
}
