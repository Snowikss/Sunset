package com.snowikss.fadedmarks;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Watches the player through the client only, so it works on any server. */
final class Watcher {
    private static final int MOB_NEAR = 16, SOUND_NEAR = 24;
    private static final Set<Item> FINDS = Set.of(Items.DIAMOND, Items.EMERALD, Items.ANCIENT_DEBRIS, Items.NETHERITE_INGOT, Items.ECHO_SHARD);
    private static final List<String> SCARY = List.of("ambient.cave", "warden", "sculk_shrieker", "ghast", "wither",
            "fadedworld:ambient.dark", "fadedworld:wall.pulse", "fadedworld:root.", "fadedworld:ambush.", "fadedworld:entity.weeper", "fadedworld:entity.whisperer", "fadedworld:player.heartbeat");

    private final KeyMapping markKey = new KeyMapping("key.fadedmarks.mark", InputConstants.KEY_F10, "key.categories.fadedmarks");
    private final Obs obs = new Obs();
    private final ExecutorService disk = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "fadedmarks-files");
        t.setDaemon(true);
        return t;
    });

    private Session session;
    private Sample now;
    /** We pressed record, so we also press stop. */
    private boolean ours;
    private boolean asked, told, hadVideo;
    private int ticksInWorld, ticks;

    private float yaw, pitch, health;
    private double mouseX, mouseY;
    private boolean dead;
    private ResourceKey<Level> dimension;
    private Set<Item> seen;

    void keys(RegisterKeyMappingsEvent e) {
        e.register(markKey);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        boolean inWorld = mc.player != null && mc.level != null;
        ticks++;
        if (inWorld) ticksInWorld++;
        if (inWorld && ticks % 200 == 1) obs.connect();
        if (ticks % 40 == 0) obs.sync();

        if (session != null && session.video && !obs.recording) finish(mc, obs.savedAs);
        if (session != null && !session.video && (obs.recording || !inWorld)) finish(mc, null);
        if (!inWorld && !obs.recording) ours = false;
        if (inWorld) {
            // Given up after ten seconds: marks by the clock are better than none.
            boolean late = ticksInWorld > 200;
            if (obs.ready && !obs.recording && !asked && ticksInWorld > 20) {
                asked = true;
                if (Config.AUTO_RECORD.get()) {
                    ours = true;
                    obs.startRecording();
                }
            }
            if (session == null && (obs.recording || late && !hadVideo)) begin(mc);
        }
        if (session == null || !inWorld) return;
        while (markKey.consumeClick()) mark(mc);
        if (session.video && obs.paused()) {
            now = null;
            return;
        }
        watch(mc, mc.player);
    }

    private void begin(Minecraft mc) {
        session = new Session(obs.recording);
        now = null;
        seen = null;
        dead = false;
        dimension = mc.level.dimension();
        health = mc.player.getHealth();
        FadedMarks.LOG.info("Marks started, {}", session.video ? "OBS is recording" : "without OBS");
        if (session.video) {
            hadVideo = true;
            toast(mc, "OBS пишет", markKey.getTranslatedKeyMessage().getString() + ": пометить момент");
        } else if (!told) {
            told = true;
            String why = obs.ready ? "OBS подключён, но запись не идёт" : obs.problem.isEmpty() ? "OBS не отвечает" : obs.problem;
            mc.player.displayClientMessage(Component.literal("[Метки] Видео не пишется: " + why + ". Метки идут по часам.").withStyle(ChatFormatting.GOLD), false);
        }
    }

    private void finish(Minecraft mc, String video) {
        if (now != null) session.add(now);
        now = null;
        boolean worth = session.size() > 5;
        disk.execute(session.save(obs.fps, session.video ? video : null));
        // Marks by the clock end exactly when our recording begins, so only the end of a video clears this.
        if (session.video) ours = false;
        session = null;
        if (worth) toast(mc, "Метки сохранены", video != null ? "Лежат рядом с видео" : "Папка marks в папке игры");
    }

    private void mark(Minecraft mc) {
        double at = session.now(obs);
        int number = session.mark(at);
        mc.player.displayClientMessage(Component.literal("★ Метка " + number + "  " + MarkFiles.time((int) at)).withStyle(ChatFormatting.GOLD), true);
    }

    private void toast(Minecraft mc, String title, String text) {
        SystemToast.add(mc.getToasts(), SystemToast.SystemToastIds.PERIODIC_NOTIFICATION, Component.literal(title), Component.literal(text));
    }

    private void watch(Minecraft mc, LocalPlayer p) {
        double time = session.now(obs);
        if (now == null || now.second != (int) time) {
            if (now != null) {
                now.mic = obs.takeMic();
                now.voice = Voice.take();
                surroundings(mc, p, time);
                session.add(now);
                if (session.size() % 60 == 0) disk.execute(session.save(obs.fps, null));
            }
            now = new Sample((int) time);
        }

        boolean turned = Math.abs(p.getYRot() - yaw) + Math.abs(p.getXRot() - pitch) > 0.05;
        yaw = p.getYRot();
        pitch = p.getXRot();
        double mx = mc.mouseHandler.xpos(), my = mc.mouseHandler.ypos();
        boolean mouse = mc.screen != null && (mx != mouseX || my != mouseY);
        mouseX = mx;
        mouseY = my;
        boolean walks = p.input.up || p.input.down || p.input.left || p.input.right || p.input.jumping;
        boolean digs = mc.gameMode != null && mc.gameMode.isDestroying();
        now.moving |= walks;
        now.digging |= digs;
        now.input |= turned || mouse || walks || digs || mc.options.keyAttack.isDown() || mc.options.keyUse.isDown() || mc.options.keyShift.isDown();
        now.screen |= mc.screen != null;
        now.paused |= mc.isPaused();

        if (p.getHealth() < health) {
            now.danger = true;
            if (p.getHealth() > 0 && p.getHealth() <= 6) session.moment(time, Moment.Kind.EVENT, "На волоске: мало здоровья", 30);
        }
        health = p.getHealth();
        if (p.isDeadOrDying() && !dead) session.moment(time, Moment.Kind.EVENT, "Ты умер", 5);
        dead = p.isDeadOrDying();
        if (mc.level.dimension() != dimension) {
            dimension = mc.level.dimension();
            session.moment(time, Moment.Kind.EVENT, "Другое измерение: " + dimension.location().getPath(), 5);
        }
    }

    /** Once a second, because looking for mobs is not free. */
    private void surroundings(Minecraft mc, LocalPlayer p, double time) {
        now.danger |= !mc.level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(MOB_NEAR),
                m -> m instanceof Enemy && m.isAlive() && !m.isInvisible() && (m.isAggressive() || p.hasLineOfSight(m))).isEmpty();

        boolean first = seen == null;
        if (first) seen = new HashSet<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty() || !(FINDS.contains(s.getItem()) || s.getRarity() == Rarity.RARE || s.getRarity() == Rarity.EPIC)) continue;
            if (seen.add(s.getItem()) && !first) session.moment(time, Moment.Kind.EVENT, "Впервые в руках: " + s.getItem().getDescription().getString(), 5);
        }
    }

    @SubscribeEvent
    public void key(InputEvent.Key e) {
        if (now != null) now.input = true;
    }

    @SubscribeEvent
    public void attack(AttackEntityEvent e) {
        if (now != null && e.getEntity().level().isClientSide && e.getTarget() instanceof Enemy) now.danger = true;
    }

    @SubscribeEvent
    public void place(PlayerInteractEvent.RightClickBlock e) {
        if (now != null && e.getLevel().isClientSide && e.getItemStack().getItem() instanceof BlockItem) now.placed++;
    }

    @SubscribeEvent
    public void chat(ClientChatReceivedEvent.System e) {
        if (session == null || e.isOverlay() || !(e.getMessage().getContents() instanceof TranslatableContents t)) return;
        if (t.getKey().startsWith("chat.type.advancement.") || t.getKey().startsWith("death.")) {
            session.moment(session.now(obs), Moment.Kind.EVENT, e.getMessage().getString(), 5);
        }
    }

    @SubscribeEvent
    public void sound(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        Sample sample = now;
        Session current = session;
        Minecraft mc = Minecraft.getInstance();
        if (s == null || sample == null || current == null || mc.player == null) return;
        ResourceLocation id = s.getLocation();
        if (id.getNamespace().equals("fadedworld")) story(current, id.getPath());
        boolean near = s.isRelative() || mc.player.distanceToSqr(s.getX(), s.getY(), s.getZ()) < SOUND_NEAR * SOUND_NEAR;
        if (near && (s.getSource() == SoundSource.HOSTILE || SCARY.stream().anyMatch(id.toString()::contains))) sample.scary = true;
    }

    /** Our own mod speaks through its sounds. The marks must not tell more than the player has just seen. */
    private void story(Session current, String sound) {
        String text = switch (sound) {
            case "core.ignite" -> "Разжигание Ядра";
            case "core.ignite_done" -> "Ядро разгорелось";
            case "event.siege" -> "Осада";
            case "event.won" -> "Победа";
            case "event.lost" -> "Поражение";
            case "event.citadel_taken" -> "Цитадель взята";
            case "ambush.burst" -> "Засада";
            case "entity.weeper.lunge" -> "Плакальщица бросается";
            case "player.fall" -> "Напарник упал";
            case "player.rescue" -> "Напарника подняли";
            default -> sound.startsWith("event.") ? "Что-то началось" : null;
        };
        if (text != null) current.moment(current.now(obs), Moment.Kind.EVENT, text, 30);
        else if (sound.startsWith("voice.")) current.moment(current.now(obs), Moment.Kind.STORY, "голос", 20);
    }

    @SubscribeEvent
    public void leave(ClientPlayerNetworkEvent.LoggingOut e) {
        // Also comes once while the title screen is being prepared, when there was no world.
        if (e.getPlayer() == null) return;
        ticksInWorld = 0;
        asked = false;
        hadVideo = false;
        if (ours) obs.stopRecording();
    }

    /** The window is closed: wait a little for OBS to finish the file, then write the marks. */
    @SubscribeEvent
    public void quit(GameShuttingDownEvent e) {
        if (session == null) return;
        if (session.video && ours) {
            obs.stopRecording();
            for (int i = 0; i < 50 && obs.recording; i++) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        if (now != null) session.add(now);
        disk.execute(session.save(obs.fps, session.video ? obs.savedAs : null));
        session = null;
        disk.shutdown();
        try {
            disk.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException stop) {
            Thread.currentThread().interrupt();
        }
    }
}
