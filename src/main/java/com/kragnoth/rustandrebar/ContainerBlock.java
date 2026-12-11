package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A wall section of a shipping container: trapezoid-corrugated steel in one finish. Built up block by block into
 * a box of any size; the frame (top and bottom rails, corner posts, corner castings) is drawn by the client's
 * connected-texture wrapper wherever a face has no more container of the same finish beside it in its plane, so a
 * 6x3 wall gets its rails and posts by itself. Each face may also show a rust hole or a patch plate.
 */
public class ContainerBlock extends Block {
    public static final MapCodec<ContainerBlock> CODEC = simpleCodec(p -> new ContainerBlock(p, "red"));
    private final String finish;

    public ContainerBlock(Properties properties, String finish) {
        super(properties);
        this.finish = finish;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    public String finish() {
        return finish;
    }

    /** True when the two are parts of one container: container blocks of the same finish. */
    public static boolean sameContainer(BlockState a, BlockState b) {
        return a.getBlock() instanceof ContainerBlock ca && b.getBlock() instanceof ContainerBlock cb && ca.finish.equals(cb.finish);
    }
}
