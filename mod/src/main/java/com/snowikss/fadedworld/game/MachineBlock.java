package com.snowikss.fadedworld.game;

import net.minecraft.sounds.SoundSource;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** A Core machine block (Light Drill or Shadow Mill). All its state lives in WorldState, so it works in unloaded chunks too. */
public class MachineBlock extends Block implements EntityBlock {
    /** Shown by the model: moving or idle, and the lights on its base. Machines keeps both up to date. */
    public static final BooleanProperty WORKING = BooleanProperty.create("working");
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, Machines.MAX_LEVEL);
    private final String kind;

    public MachineBlock(String kind, Properties p) {
        super(p);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(WORKING, false).setValue(LEVEL, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(WORKING, LEVEL);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MachineBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    public String kind() {
        return kind;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity who, ItemStack stack) {
        if (level instanceof ServerLevel sl) Machines.onPlaced(sl, pos, kind);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) Machines.onRemoved(sl, pos);
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState bs, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) Machines.use(sp, pos, sp.isShiftKeyDown(), sp.getMainHandItem());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private net.minecraft.sounds.SoundEvent sound() {
        return switch (kind) {
            case Machines.LIGHT -> ModSounds.MACHINE_LIGHT.get();
            case Machines.SHADOW -> ModSounds.MACHINE_SHADOW.get();
            case Machines.DUSK -> ModSounds.MACHINE_DUSK.get();
            case Machines.STAR -> ModSounds.MACHINE_STAR.get();
            default -> ModSounds.MACHINE_ECHO.get();
        };
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (!state.getValue(WORKING)) return;
        if (r.nextInt(12) == 0) level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound(), SoundSource.BLOCKS, 0.5F, 0.92F + r.nextFloat() * 0.16F, false);
        if (r.nextInt(3) != 0) return;
        double x = pos.getX() + 0.2 + r.nextDouble() * 0.6, z = pos.getZ() + 0.2 + r.nextDouble() * 0.6;
        switch (kind) {
            case Machines.LIGHT -> level.addParticle(ModParticles.LIGHT_MOTE.get(), x, pos.getY() + 1.05, z, 0, 0.02, 0);
            case Machines.SHADOW -> level.addParticle(ModParticles.DARK_WISP.get(), x, pos.getY() + 1.05, z, 0, 0.01, 0);
            case Machines.DUSK -> level.addParticle(ParticleTypes.WITCH, x, pos.getY() + 1.05, z, 0, 0.02, 0);
            case Machines.STAR -> level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, pos.getY() + 1.05, z, 0, 0.05, 0);
            default -> level.addParticle(ParticleTypes.SCULK_SOUL, x, pos.getY() + 1.05, z, 0, 0.01, 0);
        }
    }

    /** The item that places a machine: gated by Core stage and by the machine limit. */
    public static class MachineItem extends BuildingItem {
        public MachineItem(Block block, int needStage, Properties p) {
            super(block, needStage, 0, p);
        }

        @Override
        public void initializeClient(Consumer<IClientItemExtensions> out) {
            out.accept(new IClientItemExtensions() {
                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    return com.snowikss.fadedworld.client.model.MachineRenderer.Item.get();
                }
            });
        }

        @Override
        public InteractionResult place(BlockPlaceContext ctx) {
            if (ctx.getLevel() instanceof ServerLevel sl && ctx.getPlayer() != null && !ctx.getPlayer().isCreative()) {
                WorldState state = WorldState.get(sl.getServer());
                if (!Machines.canPlace(state)) {
                    ctx.getPlayer().displayClientMessage(Component.literal("Ядро не потянет больше машин: " + Machines.limit(state)
                            + ". Каждые 2 разжигания +1.").withStyle(ChatFormatting.GRAY), true);
                    return InteractionResult.FAIL;
                }
            }
            return super.place(ctx);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
            super.appendHoverText(stack, level, tip, flag);
            tip.add(Component.literal("ПКМ: забрать · Shift+ПКМ: режим · Shift+ПКМ осколком: смесь").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
