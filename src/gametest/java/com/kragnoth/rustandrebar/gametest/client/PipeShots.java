package com.kragnoth.rustandrebar.gametest.client;

import com.kragnoth.rustandrebar.RustAndRebar;
import com.mojang.logging.LogUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** Dev client only ({@code tools/visual_test.sh}, hidden display): photographs the pipes, pumps and encased parts. */
@Mod(value = RustAndRebar.MODID, dist = Dist.CLIENT)
public final class PipeShots {
    private static final Logger LOG = LogUtils.getLogger();
    private static final BlockPos AT = new BlockPos(8, -60, 8);
    /** Camera position, then target, relative to {@link #AT}. */
    private static final double[][] CAMERAS = {{3.5, 3.2, 5.5, 3.5, 0.6, 0.5}, {3.5, 3.5, -5.5, 3.5, 0.6, -0.5}, {12.5, 3.5, 6, 12.5, 0.8, 0.5},
            {4.5, 4.5, -11.5, 4.5, 1.2, -17}, {2.5, 3, -13.2, 2.5, 0.9, -17}, {6.5, 3, -13.2, 6.5, 0.9, -17}};
    private static final String[] NAMES = {"pipes", "pipes_behind", "encased", "beside_copper", "beside_copper_left", "beside_copper_right"};

    private static int step, wait = 40, shot;
    private static String world, prefix = "";

    public PipeShots() {
        if (Boolean.getBoolean("rustandrebar.shots")) {
            NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick(Minecraft.getInstance()));
        }
    }

    private static void tick(Minecraft mc) {
        if (step == 2) {
            aim(mc);
        }
        if (wait-- > 0) {
            return;
        }
        if (step == 4) {
            mc.createWorldOpenFlows().openWorld(world, () -> LOG.error("SHOTS {} didn't open", world));
            step = 5;
        } else if (step == 5) {
            if (mc.player != null && mc.level != null && mc.screen == null) {
                shot = 0;
                step = 2;
                wait = 160;
            }
        } else if (step == 0) {
            if (mc.getOverlay() != null || mc.screen == null) {
                return;
            }
            mc.options.hideGui = true;
            mc.options.pauseOnLostFocus = false;
            world = "shots-" + System.currentTimeMillis();
            mc.createWorldOpenFlows().createFreshLevel(world,
                    new LevelSettings("shots", GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true,
                            WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), WorldPresets::createFlatWorldDimensions, mc.screen);
            step = 1;
        } else if (step == 1) {
            if (mc.player == null || mc.level == null || mc.screen != null) {
                return;
            }
            var server = mc.getSingleplayerServer();
            var uuid = mc.player.getUUID();
            server.execute(() -> {
                for (String c : List.of("time set noon", "gamerule advance_time false")) {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c);
                }
                server.getPlayerList().getPlayer(uuid).setGameMode(GameType.SPECTATOR);
                build(server.overworld());
                LOG.info("SHOTS built");
            });
            step = 2;
            wait = 160;
        } else if (shot < NAMES.length) {
            Screenshot.grab(mc.gameDirectory, prefix + NAMES[shot] + ".png", mc.getMainRenderTarget(), 1, m -> LOG.info("SHOTS {}", m.getString()));
            shot++;
            wait = 25;
        } else if (prefix.isEmpty()) {
            // quit to the title, open the world again and take the same pictures: everything must come back as it was
            prefix = "reloaded_";
            mc.disconnectFromWorld(net.minecraft.network.chat.Component.empty());
            step = 4;
            wait = 40;
        } else {
            LOG.info("SHOTS finished");
            mc.stop();
            step = 3;
            wait = Integer.MAX_VALUE;
        }
    }

    private static void aim(Minecraft mc) {
        double[] c = CAMERAS[Math.min(shot, CAMERAS.length - 1)];
        double dx = c[3] - c[0], dy = c[4] - c[1], dz = c[5] - c[2];
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        mc.player.snapTo(AT.getX() + c[0], AT.getY() + c[1] - mc.player.getEyeHeight(), AT.getZ() + c[2], yaw, pitch);
        mc.player.setDeltaMovement(0, 0, 0);
    }

    private static BlockState state(String id) {
        Identifier key = id.contains(":") ? Identifier.parse(id) : Identifier.fromNamespaceAndPath(RustAndRebar.MODID, id);
        Block block = BuiltInRegistries.BLOCK.getValue(key);
        if (block.defaultBlockState().isAir()) {
            LOG.error("SHOTS no block {}", key);
        }
        return block.defaultBlockState();
    }

    private static BlockState pipe(String id, Direction... open) {
        BlockState state = state(id);
        for (Direction d : Direction.values()) {
            Property<Boolean> side = net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(d);
            state = state.setValue(side, List.of(open).contains(d));
        }
        return state;
    }

    private static void build(ServerLevel level) {
        String industry = ModList.get().isLoaded("create") ? "create:" : "slagworks:";
        BlockState motor = state(industry + "creative_motor");
        Direction e = Direction.EAST, w = Direction.WEST;
        // drum, junction, pump, sight glass, inline pump, both encased pipes, drum
        set(level, 0, 0, 0, state("rusted_drum"));
        set(level, 1, 0, 0, pipe("rusted_fluid_pipe", w, e, Direction.UP));
        set(level, 1, 1, 0, pipe("rusted_fluid_pipe", Direction.DOWN, Direction.UP));
        set(level, 2, 0, 0, state("rusted_mechanical_pump").setValue(BlockStateProperties.FACING, e));
        set(level, 3, 0, 0, state("rusted_glass_fluid_pipe").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        BlockState inline = state("rusted_inline_pump").setValue(BlockStateProperties.FACING, e);
        for (Property<?> p : inline.getProperties()) {
            if (p.getName().equals("shaft")) {
                inline = with(inline, p, "z");
            }
        }
        set(level, 4, 0, 0, inline);
        set(level, 4, 0, -1, motor.setValue(BlockStateProperties.FACING, Direction.SOUTH));
        set(level, 5, 0, 0, pipe("rusted_casing_encased_fluid_pipe", w, e));
        set(level, 6, 0, 0, pipe("concrete_encased_fluid_pipe", w, e));
        set(level, 7, 0, 0, state("rusted_drum"));
        // the mechanical pump's cog, turned from behind
        set(level, 2, 0, -1, state(industry + "cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        set(level, 1, 0, -1, motor.setValue(BlockStateProperties.FACING, e));
        // encased shaft, cogwheel and large cogwheel on one turning line, then a plain casing
        set(level, 10, 0, 0, motor.setValue(BlockStateProperties.FACING, e));
        set(level, 11, 0, 0, state("rusted_encased_shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        set(level, 12, 0, 0, state("rusted_encased_cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        set(level, 13, 0, 0, state("rusted_encased_shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        set(level, 14, 0, 0, state("rusted_encased_large_cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        set(level, 15, 0, 0, state("rusted_casing"));
        // ours in front, the same line in the industry mod's own copper behind and above it, joined at the right end
        line(level, 0, -16, state("rusted_drum"), "rusted_fluid_pipe", "rusted_mechanical_pump", "rusted_glass_fluid_pipe", "rusted_casing_encased_fluid_pipe", industry);
        line(level, 2, -18, state(industry + "fluid_tank"), industry + "fluid_pipe", industry + "mechanical_pump", industry + "glass_fluid_pipe",
                industry + "encased_fluid_pipe", industry);
    }

    /** Tank, junction, bracketed pipe, turning pump, glass, encased pipe, pipe, a pipe of the other mod's, and an open end. */
    private static void line(ServerLevel level, int y, int z, BlockState tank, String pipe, String pump, String glass, String encased, String industry) {
        Direction e = Direction.EAST, w = Direction.WEST;
        set(level, 0, y, z, tank);
        set(level, 1, y, z, pipe(pipe, w, e, Direction.UP));
        set(level, 1, y + 1, z, pipe(pipe, Direction.DOWN, Direction.UP));
        set(level, 2, y, z, pipe(pipe, w, e));
        set(level, 3, y, z, state(pump).setValue(BlockStateProperties.FACING, e));
        set(level, 3, y, z - 1, state(industry + "cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        set(level, 2, y, z - 1, state(industry + "creative_motor").setValue(BlockStateProperties.FACING, e));
        set(level, 4, y, z, state(glass).setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        set(level, 5, y, z, pipe(encased, w, e));
        set(level, 6, y, z, pipe(pipe, w, e));
        set(level, 7, y, z, pipe(pipe.startsWith(industry) ? "rusted_fluid_pipe" : industry + "fluid_pipe", w, e));
        set(level, 8, y, z, pipe(pipe, w, e));
        BlockPos bracketed = AT.offset(2, y, z);
        String bracket = "data merge block %d %d %d {Bracket:{Name:\"%smetal_bracket\",Properties:{facing:\"south\",type:\"pipe\",axis_along_first:\"true\",waterlogged:\"false\"}}}";
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), bracket.formatted(bracketed.getX(), bracketed.getY(), bracketed.getZ(), industry));
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        return state.setValue(property, property.getValue(value).orElseThrow());
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlockAndUpdate(AT.offset(x, y, z), state);
    }
}
