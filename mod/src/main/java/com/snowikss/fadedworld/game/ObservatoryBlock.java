package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Map;

/** Observatory: look into the Darkness. Shows its stage, what it has learned about you, and where the ruins are. */
public class ObservatoryBlock extends Block {
    private static final String[] DIRS = {"С", "СВ", "В", "ЮВ", "Ю", "ЮЗ", "З", "СЗ"};
    private static final Map<String, String> HABITS = Map.of(
            "light", "свет в руке", "pair", "вы всегда вдвоём", "trap", "ловушки", "blade", "Клинок Тьмы", "fall", "места падений");

    public ObservatoryBlock(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult use(BlockState bs, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer p)) return InteractionResult.CONSUME;
        WorldState s = WorldState.get(p.server);
        ServerLevel sl = (ServerLevel) level;
        level.playSound(null, pos, ModSounds.BUILD_OBSERVATORY.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        p.sendSystemMessage(Component.literal("— Обсерватория —").withStyle(ChatFormatting.GOLD));
        long toNext = DarknessGrowth.SECONDS_PER_STAGE - s.darkSeconds % DarknessGrowth.SECONDS_PER_STAGE;
        int stage = DarknessGrowth.stage(s);
        p.sendSystemMessage(Component.literal("Тьма: стадия " + stage + (stage < DarknessGrowth.MAX_STAGE ? " · следующая через ~" + (toNext / 60) + " мин." : ""))
                .withStyle(ChatFormatting.DARK_PURPLE));
        StringBuilder learned = new StringBuilder();
        StringBuilder close = new StringBuilder();
        for (var e : HABITS.entrySet()) {
            double v = s.habits.getOrDefault(e.getKey(), 0.0);
            if (s.adapted.contains(e.getKey())) learned.append(learned.isEmpty() ? "" : ", ").append(e.getValue());
            else if (v > DarknessMind.LEARN * 0.6) close.append(close.isEmpty() ? "" : ", ").append(e.getValue());
        }
        p.sendSystemMessage(Component.literal("Тьма привыкла к: " + (learned.isEmpty() ? "ничему" : learned)).withStyle(ChatFormatting.GRAY));
        if (!close.isEmpty()) p.sendSystemMessage(Component.literal("Скоро привыкнет к: " + close + ". Смените привычки.").withStyle(ChatFormatting.GRAY));
        if (s.corePos != null) {
            StringBuilder ruins = new StringBuilder();
            for (Ruins.Site site : Ruins.sites()) {
                BlockPos r = Ruins.position(sl, s, site);
                double dx = r.getX() - s.corePos.getX(), dz = r.getZ() - s.corePos.getZ();
                int idx = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0), 8);
                ruins.append(ruins.isEmpty() ? "" : " · ").append(DIRS[idx]).append(" ").append((int) Math.sqrt(dx * dx + dz * dz));
            }
            p.sendSystemMessage(Component.literal("Руины (сторона, блоков от Ядра): " + ruins).withStyle(ChatFormatting.GRAY));
            CoreKeys.sendHint(p, s);
        }
        return InteractionResult.CONSUME;
    }
}
