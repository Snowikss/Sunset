package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Ember Forge: forges a Core Key by hand and upgrades relics.
 * It has no inventory on purpose: pipes, hoppers and machines cannot feed it, only a Keeper's hands.
 */
public class EmberForgeBlock extends Block {
    public static final int NEED_DARK = 12, NEED_EMBER = 8, NEED_LIGHT = 4;

    public EmberForgeBlock(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult use(BlockState bs, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || player instanceof FakePlayer) return InteractionResult.FAIL;
        ServerLevel sl = (ServerLevel) level;
        WorldState state = WorldState.get(sp.server);
        ItemStack in = player.getItemInHand(hand);
        if (in.getItem() instanceof RelicItem) {
            upgrade(sp, sl, pos, in);
            return InteractionResult.CONSUME;
        }
        if (hand == InteractionHand.MAIN_HAND && ShardForge.use(sp, sl, pos, in)) return InteractionResult.CONSUME;
        int[] load = state.forgeLoads.computeIfAbsent(pos.asLong(), k -> new int[4]);
        int slot = in.is(ModItems.DARK_SHARD.get()) ? 0 : in.is(ModItems.SMOLDERING_EMBER.get()) ? 1 : in.is(ModItems.LIGHT_SHARD.get()) ? 2 : -1;
        if (slot >= 0) {
            if (!CoreKeys.keyNeeded(state)) {
                sp.displayClientMessage(Component.literal("Ключ сейчас не нужен Ядру. Кузня ждёт.").withStyle(ChatFormatting.GRAY), true);
                return InteractionResult.CONSUME;
            }
            int need = new int[]{NEED_DARK, NEED_EMBER, NEED_LIGHT}[slot];
            int n = Math.min(in.getCount(), need - load[slot]);
            if (n > 0) {
                in.shrink(n);
                load[slot] += n;
                state.setDirty();
                level.playSound(null, pos, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            progress(sp, load);
            return InteractionResult.CONSUME;
        }
        if (in.isEmpty() && player.isShiftKeyDown()) {
            if (load[0] < NEED_DARK || load[1] < NEED_EMBER || load[2] < NEED_LIGHT) {
                progress(sp, load);
                return InteractionResult.CONSUME;
            }
            MiniGames.start(sp, MiniGames.Kind.FORGE, pos, true);
            return InteractionResult.CONSUME;
        }
        progress(sp, load);
        return InteractionResult.CONSUME;
    }

    /** The strikes are over: three good ones of five are enough for the Key. Cold metal keeps everything that was put in. */
    static void struck(ServerPlayer p, ServerLevel level, BlockPos pos, int score) {
        WorldState state = WorldState.get(p.server);
        int[] load = state.forgeLoads.get(pos.asLong());
        if (load == null || load[0] < NEED_DARK || load[1] < NEED_EMBER || load[2] < NEED_LIGHT) return;
        level.playSound(null, pos, ModSounds.BUILD_FORGE_STRIKE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.0);
        if (score < 30) {
            p.displayClientMessage(Component.literal("Металл остыл. Всё цело, попробуй ещё раз.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        state.forgeLoads.remove(pos.asLong());
        state.setDirty();
        Block.popResource(level, pos.above(), new ItemStack(ModItems.CORE_KEY.get()));
        boolean fine = score >= 80;
        if (fine) Block.popResource(level, pos.above(), new ItemStack(ModItems.SMOLDERING_EMBER.get(), 2));
        level.playSound(null, pos, ModSounds.BUILD_FORGE_DONE.get(), SoundSource.BLOCKS, 1.2F, 0.9F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_RING, pos, 5, 32);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 40, 0.3, 0.4, 0.3, 0.05);
        p.displayClientMessage(Component.literal(fine ? "Ключ Ядра выкован. Чистая работа: часть угольков уцелела." : "Ключ Ядра выкован.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        state.addJournal(p.getGameProfile().getName() + " выковал Ключ Ядра.");
    }

    private static void progress(ServerPlayer p, int[] l) {
        boolean full = l[0] >= NEED_DARK && l[1] >= NEED_EMBER && l[2] >= NEED_LIGHT;
        p.displayClientMessage(Component.literal("Ключ: осколки Тьмы " + l[0] + "/" + NEED_DARK + " · угольки " + l[1] + "/" + NEED_EMBER
                + " · осколки Света " + l[2] + "/" + NEED_LIGHT + (full ? " · присядь и куй пустой рукой" : ""))
                .withStyle(full ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
    }

    private static void upgrade(ServerPlayer p, ServerLevel level, BlockPos pos, ItemStack relic) {
        int lvl = Relics.level(relic);
        if (lvl >= Relics.MAX_LEVEL) {
            p.displayClientMessage(Component.literal("Сильнее эту реликвию не сделать.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        int light = 4 * lvl, dark = 2 * lvl;
        if (count(p, ModItems.LIGHT_SHARD.get()) < light || count(p, ModItems.DARK_SHARD.get()) < dark) {
            p.displayClientMessage(Component.literal("Для уровня " + (lvl + 1) + " нужно: осколки Света ×" + light + ", осколки Тьмы ×" + dark + ".")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        take(p, ModItems.LIGHT_SHARD.get(), light);
        take(p, ModItems.DARK_SHARD.get(), dark);
        Relics.setLevel(relic, lvl + 1);
        level.playSound(null, pos, ModSounds.BUILD_FORGE_DONE.get(), SoundSource.BLOCKS, 1.0F, 1.1F);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 20, 0.2, 0.3, 0.2, 0.03);
        p.displayClientMessage(Component.literal("Уровень " + (lvl + 1) + ": " + ((RelicItem) relic.getItem()).kind.at(lvl + 1) + ". Надень её: ПКМ.").withStyle(ChatFormatting.GOLD), true);
    }

    static int count(Player p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    static void take(Player p, Item item, int n) {
        for (ItemStack s : p.getInventory().items) {
            if (n <= 0) return;
            if (!s.is(item)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            WorldState ws = WorldState.get(sl.getServer());
            int[] l = ws.forgeLoads.remove(pos.asLong());
            if (l != null) {
                // Nothing is lost forever: the loaded materials drop back.
                if (l[0] > 0) Block.popResource(level, pos, new ItemStack(ModItems.DARK_SHARD.get(), l[0]));
                if (l[1] > 0) Block.popResource(level, pos, new ItemStack(ModItems.SMOLDERING_EMBER.get(), l[1]));
                if (l[2] > 0) Block.popResource(level, pos, new ItemStack(ModItems.LIGHT_SHARD.get(), l[2]));
                ws.setDirty();
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (r.nextInt(3) == 0) level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.2 + r.nextDouble() * 0.6, pos.getY() + 1.02, pos.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0.01, 0);
    }
}
