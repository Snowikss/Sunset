package com.snowikss.fadedworld.act1;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Everything act 1 hears from the game. Breaking, building and clicks on blocks are closed in GameEvents, together with the other places of our own. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID)
public final class Act1Events {
    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) Act1.tick(e.getServer());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        Act1.clear();
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Act1.onLogin(p);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Act1.onLogout(p);
    }

    /** Gone by another command or a death: the player gets back what was theirs. */
    @SubscribeEvent
    public static void moved(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && (e.getFrom() == Act1.DIMENSION || e.getFrom() == Act1.RAID) && !Act1.isHere(p.level())) {
            Act1.gone(p);
            Act1.enter(p);
        }
    }

    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !Act1.isHere(p.level())) {
            com.snowikss.fadedworld.game.Scheduler.later(2, () -> {
                ServerPlayer now = p.server.getPlayerList().getPlayer(p.getUUID());
                if (now != null && !Act1.isHere(now.level()) && Act1State.get(now.server).guests.contains(now.getStringUUID())) Act1.gone(now);
                if (now != null) Act1.enter(now);
            });
        }
    }

    @SubscribeEvent
    public static void hurt(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Act1.isHere(p.level()) && !e.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void strike(AttackEntityEvent e) {
        if (!Act1.isHere(e.getEntity().level())) return;
        e.setCanceled(true);
        if (e.getEntity() instanceof ServerPlayer p) Foes.hit(p, e.getTarget());
    }

    /** Things of act 0 stay in the bag: no lanterns, pearls or bows here. */
    @SubscribeEvent
    public static void item(PlayerInteractEvent.RightClickItem e) {
        if (Act1.isHere(e.getLevel()) && !(e.getItemStack().getItem() instanceof DuskBow)) e.setCanceled(true);
    }

    /** What the house gave cannot be lost: thrown away, it is back in the bag a moment later. */
    @SubscribeEvent
    public static void thrown(net.minecraftforge.event.entity.item.ItemTossEvent e) {
        if (Foes.own(e.getEntity().getItem())) e.setCanceled(true);
    }

    /** From GameEvents: a click on a block of this world. */
    public static void used(ServerPlayer p, net.minecraft.core.BlockPos pos, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND) Act1.onUse(p, pos);
    }

    private static boolean host(CommandSourceStack s) {
        return s.hasPermission(2) || s.getEntity() instanceof ServerPlayer p && s.getServer().isSingleplayerOwner(p.getGameProfile());
    }

    private static int tell(CommandSourceStack s, String text, ChatFormatting colour) {
        s.sendSuccess(() -> Component.literal(text).withStyle(colour), false);
        return 1;
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("act1")
                .then(Commands.literal("start").executes(c -> {
                    String wrong = Act1.start(c.getSource().getPlayerOrException());
                    return wrong == null ? 1 : tell(c.getSource(), wrong, ChatFormatting.GRAY);
                }))
                .then(Commands.literal("leave").executes(c -> Act1.own(c.getSource().getServer()) ? tell(c.getSource(), "Это мир акта 1. Выйти можно через меню паузы.", ChatFormatting.GRAY) : Act1.leave(c.getSource().getPlayerOrException()) ? 1
                        : tell(c.getSource(), "Ты не в акте 1. Войти: /act1 start", ChatFormatting.GRAY)))
                .then(Commands.literal("reset").requires(Act1Events::host).executes(c -> {
                    Act1.reset(c.getSource().getServer());
                    return tell(c.getSource(), "Акт 1 начат заново.", ChatFormatting.LIGHT_PURPLE);
                }))
                .then(Commands.literal("debug").requires(Act1Events::host).executes(c ->
                        tell(c.getSource(), Act1.toggleDebug(c.getSource().getPlayerOrException()) ? "Числа показаны." : "Числа скрыты.", ChatFormatting.GRAY)))
                .then(Commands.literal("light").requires(Act1Events::host).then(Commands.argument("seconds", IntegerArgumentType.integer(5, 3600)).executes(c -> {
                    int n = IntegerArgumentType.getInteger(c, "seconds");
                    Act1.setLight(n);
                    return tell(c.getSource(), "Запас на свету: " + n + " с.", ChatFormatting.GRAY);
                })))
                .then(Commands.literal("attack").requires(Act1Events::host).executes(c -> tell(c.getSource(), Act1.attack(c.getSource().getServer()) ? "Свет идёт." : "Пока нечего отбивать.", ChatFormatting.GRAY)))
                .then(Commands.literal("land").requires(Act1Events::host).then(Commands.argument("number", IntegerArgumentType.integer(1)).executes(c -> {
                    Act1.raidLand(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "number"));
                    return 1;
                })))
                .then(Commands.literal("test").requires(s -> s.hasPermission(2)).executes(c -> tell(c.getSource(), Act1.selfTest(c.getSource().getServer()), ChatFormatting.GRAY))));
    }

    private Act1Events() {}
}
