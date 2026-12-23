package com.ruletas.block;

import com.ruletas.RuletasMod;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, RuletasMod.ID);

    public static final RegistryObject<Block> CENIZA = BLOCKS.register("ceniza", () -> new AshBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).noCollission().noOcclusion().instabreak()
                    .replaceable().pushReaction(PushReaction.DESTROY).sound(SoundType.SAND)));

    /** Roca del meteorito (con grietas de lava) y su núcleo fundido: solo se usan como bloques que caen. */
    public static final RegistryObject<Block> METEORITO = BLOCKS.register("meteorito", () -> new Block(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3f).lightLevel(s -> 8)));
    public static final RegistryObject<Block> METEORITO_NUCLEO = BLOCKS.register("meteorito_nucleo", () -> new Block(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3f).lightLevel(s -> 15)));

    private ModBlocks() {}
}
