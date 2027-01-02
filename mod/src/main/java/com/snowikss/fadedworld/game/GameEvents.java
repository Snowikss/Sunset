package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.command.CoreCommand;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FadedWorld.MODID)
public final class GameEvents {

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent e) {
        CoreManager.film = Cinema::play;
        CoreManager.onServerStarted(e.getServer());
        NightEvents.onServerStarted(e.getServer());
        Machines.onServerStarted(e.getServer());
    }

    @SubscribeEvent
    public static void serverStopping(net.minecraftforge.event.server.ServerStoppingEvent e) {
        LightFolk.stopping();
        KindGuests.stopping();
        Outside.stopping();
        Umbra.stopping();
        Callings.stopping(e.getServer());
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent e) {
        CoreManager.onServerStopped();
        DarknessWorldgen.clear();
        Blight.clear();
        DarknessGrowth.clear();
        Rescue.clear();
        Companions.clear();
        Ambushes.clear();
        NightEvents.clear();
        Happenings.clear();
        Tale.clear();
        Memory.clear();
        Finale.clear();
        Citadels.clear();
        FalseLights.clear();
        CoreRecipes.clear();
        Settlers.clear();
        Quiet.clear();
        Passage.clear();
        Callings.clear();
        Shades.clear();
        Horde.clear();
        Crowd.clear();
        LightFolk.clear();
        KindGuests.clear();
        Fauna.clear();
        Outside.clear();
        Umbra.clear();
        Beasts.clear();
        DarkLanternArts.clear();
        ShardArts.clear();
        FightBar.clear();
    }

    // ---- the memory of the Core: nothing can be hurt, broken or built there

    @SubscribeEvent
    public static void memoryHurt(LivingAttackEvent e) {
        if (Memory.isMemory(e.getEntity().level()) && !e.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) e.setCanceled(true);
    }

    /** Places of our own that nobody may change. */
    private static boolean apart(Level l) {
        return Memory.isMemory(l) || Finale.isHere(l);
    }

    @SubscribeEvent
    public static void memoryBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof Level l && apart(l)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void memoryPlace(net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent e) {
        if (e.getLevel() instanceof Level l && apart(l)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void memoryBucket(net.minecraftforge.event.entity.player.FillBucketEvent e) {
        if (apart(e.getLevel())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void memoryUse(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!apart(e.getLevel())) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if (Memory.isMemory(e.getLevel()) && e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && e.getEntity() instanceof ServerPlayer sp) Memory.onUse(sp, e.getPos());
    }

    /** A fallen player cannot be hurt and cannot hit. */
    @SubscribeEvent
    public static void attack(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp && Rescue.isFallen(sp.getUUID())
                && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            e.setCanceled(true);
        }
        if (e.getSource().getEntity() instanceof ServerPlayer sp && Rescue.isFallen(sp.getUUID())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void animalTouched(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        if (!e.getLevel().isClientSide) Hunt.keep(e.getTarget());
    }

    @SubscribeEvent
    public static void animalBorn(net.minecraftforge.event.entity.living.BabyEntitySpawnEvent e) {
        for (var a : new net.minecraft.world.entity.Entity[]{e.getParentA(), e.getParentB(), e.getChild()}) if (a != null) Hunt.keep(a);
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        CoreManager.tick(e.getServer());
        Rescue.tick(e.getServer());
        Companions.tick(e.getServer());
        DarknessWorldgen.tick(e.getServer());
        Blight.tick(e.getServer());
        NightEvents.tick(e.getServer());
        Happenings.tick(e.getServer());
        Memory.tick(e.getServer());
        Finale.tick(e.getServer());
        Settlers.tick(e.getServer());
        Quiet.tick(e.getServer());
        Passage.tick(e.getServer());
        Callings.tick(e.getServer());
    }

    @SubscribeEvent
    public static void chunkLoad(ChunkEvent.Load e) {
        if (e.getLevel() instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD) {
            DarknessWorldgen.onChunkLoad(e.getChunk().getPos().toLong());
            Blight.onChunkLoad(e.getChunk().getPos().toLong());
        }
    }

    @SubscribeEvent
    public static void chunkUnload(ChunkEvent.Unload e) {
        if (e.getLevel() instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD) Blight.onChunkUnload(e.getChunk().getPos().toLong());
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            CoreManager.onLogin(sp);
            Rays.onLogin(sp);
            Packs.onLogin(sp);
            Callings.onLogin(sp);
            NightEvents.onLogin(sp);
            Memory.onLogin(sp);
            Machines.onLogin(sp);
            Settlers.onLogin(sp);
            Foes.onLogin(sp);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        Quests.forget(e.getEntity().getUUID());
        if (e.getEntity() instanceof ServerPlayer bp) Border.forget(bp);
        if (e.getEntity() instanceof ServerPlayer sp) {
            Callings.onLogout(sp);
            CoreManager.onLogout(sp);
            Rescue.forget(sp.getUUID());
            Companions.onLogout(sp);
            NightEvents.onLogout(sp);
            Memory.onLogout(sp);
            Depths.forget(sp.getUUID());
            Settlers.onLogout(sp);
            FightBar.onLogout(sp);
        }
    }

    @SubscribeEvent
    public static void reload(AddReloadListenerEvent e) {
        e.addListener(Lines.INSTANCE);
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        CoreCommand.register(e.getDispatcher());
    }

    @SubscribeEvent
    public static void chat(net.minecraftforge.event.ServerChatEvent e) {
        if (Settlers.onChat(e.getPlayer(), e.getRawText())) e.setCanceled(true);
    }

    /** Before the scene nothing hostile spawns; afterwards the lit circle is safe from natural spawns. */
    @SubscribeEvent
    public static void spawnCheck(MobSpawnEvent.PositionCheck e) {
        if (e.getLevel() instanceof ServerLevel m && apart(m) && e.getSpawnType() == MobSpawnType.NATURAL) e.setResult(Event.Result.DENY);
        if (!(e.getLevel() instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        if (e.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        if (e.getSpawnType() != MobSpawnType.NATURAL && e.getSpawnType() != MobSpawnType.CHUNK_GENERATION) return;
        WorldState state = WorldState.get(sl.getServer());
        if (CoreManager.isNaturalSpawnBlocked(state, e.getX(), e.getZ(), e.getSpawnType())) {
            e.setResult(Event.Result.DENY);
        }
    }

    /** Zombies, skeletons and the like do not see through the Wall either: nobody is shot at from where one cannot strike back. */
    @SubscribeEvent
    public static void target(net.minecraftforge.event.entity.living.LivingChangeTargetEvent e) {
        if (!(e.getNewTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy) || e.getEntity() instanceof DarkMonster) return;
        if (p.level().dimension() != Level.OVERWORLD || e.getEntity().level() != p.level()) return;
        WorldState s = WorldState.get(p.server);
        if (s.corePos == null || s.prelude) return;
        if (Border.distToCenter(s, p.position()) <= s.radius != Border.distToCenter(s, e.getEntity().position()) <= s.radius) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void sleep(PlayerSleepInBedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        WorldState state = WorldState.get(sp.server);
        if (state.phase.ordinal() <= Phase.FIRST_NIGHT.ordinal()) {
            e.setResult(Player.BedSleepingProblem.OTHER_PROBLEM);
            sp.displayClientMessage(Component.literal("Не спится. Кажется, кто-то смотрит из темноты.").withStyle(ChatFormatting.DARK_GRAY), true);
        } else if (e.getResultStatus() == null && e.getOptionalPos().isPresent()) Capers.asleep(sp, e.getPos());
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof Player p && !p.level().isClientSide) {
            if (p instanceof ServerPlayer sp) {
                Quiet.loud(sp, 25);
                Umbra.hit(sp);
                if (e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy) WispMoods.fight(sp, e.getEntity());
            }
            float mult = Distortion.toolFactor(p);
            if (p instanceof ServerPlayer sp) mult *= Callings.strikes(sp, e.getEntity(), e.getSource().getDirectEntity());
            if (p instanceof ServerPlayer sp) mult *= ShardArts.strike(sp, e.getEntity(), e.getSource().getDirectEntity() == p, e.getAmount());
            if (e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy) {
                mult *= Relics.damageBonus(p);
                if (e.getSource().getDirectEntity() == p) mult *= LightItems.toolBlow(p);
            }
            if (e.getEntity() instanceof DarkMonster) {
                mult *= Math.max(0.5F, 1F + Rays.stat(p, "dmg") / 100F);
                if (LightItems.holdingDarkBlade(p)) mult *= Rays.has(p, "s3") ? 2.2F : 1.75F;
            }
            e.setAmount(e.getAmount() * mult);
            if (p instanceof ServerPlayer sp && e.getSource().getDirectEntity() == p) e.setAmount(WispGifts.strike(sp, e.getEntity(), e.getAmount()));
        }
        if (e.getEntity() instanceof ServerPlayer victim) {
            float mult = Callings.suffers(victim, e.getSource().getEntity());
            mult *= ShardArts.suffer(victim, e.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity l ? l : null, e.getAmount());
            if (e.getSource().getEntity() instanceof DarkMonster) {
                mult *= Math.max(0.4F, 1F - Rays.stat(victim, "armor") / 100F);
                mult = Companions.onOwnerHurt(victim, (DarkMonster) e.getSource().getEntity(), mult, e.getAmount());
            }
            Companions.noteHurt(victim);
            WispMoods.hurt(victim);
            if (e.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity foe) {
                WispMoods.fight(victim, foe);
                WispGifts.struck(victim, foe);
            }
            if (e.getSource().getEntity() instanceof DarkMonster && Rays.has(victim, "sk2")) {
                for (ServerPlayer o : victim.serverLevel().players()) {
                    if (o != victim && o.distanceToSqr(victim) < 64) {
                        mult *= 0.85F;
                        break;
                    }
                }
            }
            e.setAmount(Might.suffer(victim, e.getSource(), e.getAmount(), mult));
        }
    }

    /** After everything that makes a blow stronger: how much a great one lets through. */
    @SubscribeEvent
    public static void wounded(net.minecraftforge.event.entity.living.LivingDamageEvent e) {
        if (!e.getEntity().level().isClientSide) e.setAmount(Might.wound(e.getEntity(), e.getSource(), e.getAmount()));
    }

    @SubscribeEvent
    public static void attackEntity(net.minecraftforge.event.entity.player.AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) Companions.onOwnerAttack(sp, e.getTarget());
    }

    @SubscribeEvent
    public static void blockBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer sp) {
            if (CoreManager.preludeLocks(sp)) {
                e.setCanceled(true);
                return;
            }
            Companions.onBreak(sp, e.getState(), e.getPos());
        }
    }

    @SubscribeEvent
    public static void blockBroken(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer sp)) return;
        Quiet.loud(sp, 18);
        Horde.dug(sp, e.getPos());
        if (e.isCanceled()) return;
        Callings.reaped(sp, e.getState(), e.getPos());
        Together.chopped(sp, e.getPos(), e.getState());
    }

    /** Those who sneak with something in hand still reach what grows in the quiet place. */
    @SubscribeEvent
    public static void quietTouch(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        var b = e.getLevel().getBlockState(e.getPos()).getBlock();
        if (b instanceof QuietBlocks.Fruit || b instanceof QuietBlocks.Hollow || b instanceof QuietBlocks.Bloom) e.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
    }

    @SubscribeEvent
    public static void itemExpired(net.minecraftforge.event.entity.item.ItemExpireEvent e) {
        Quiet.onLost(e.getEntity());
    }

    @SubscribeEvent
    public static void blockPlace(net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp && CoreManager.preludeLocks(sp)) e.setCanceled(true);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void planted(net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) Umbra.planted(sp, e.getPos(), e.getPlacedBlock());
    }

    /** Everybody comes back at the Core, whatever bed they slept in. A tick later: until then the connection still holds the dead one. */
    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || e.isEndConquered()) return;
        Scheduler.later(1, () -> {
            if (sp.isRemoved() || sp.hasDisconnected()) return;
            if (WorldState.get(sp.server).corePos != null) Rescue.toCore(sp);
            Callings.respawned(sp);
            Capers.returned(sp);
        });
    }

    /** How far away others see a player: a Shadow is easy to miss, and under the scarf there is nobody at all. */
    @SubscribeEvent
    public static void visibility(net.minecraftforge.event.entity.living.LivingEvent.LivingVisibilityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || e.getLookingEntity() instanceof Player) return;
        double d = Callings.noticed(sp);
        if (d <= 0) e.modifyVisibility(0);
        else if (d < 1000) e.modifyVisibility(Math.min(1, d / 16));
    }

    @SubscribeEvent
    public static void veiled(net.minecraftforge.event.entity.living.LivingChangeTargetEvent e) {
        if (e.getNewTarget() instanceof ServerPlayer sp && Callings.noticed(sp) <= 0) e.setCanceled(true);
        else if (e.getNewTarget() != null && Callings.blinded(e.getEntity())) e.setCanceled(true);
    }

    /** Whoever has her favour is not recognised. */
    @SubscribeEvent
    public static void favour(net.minecraftforge.event.entity.living.LivingChangeTargetEvent e) {
        if (e.getNewTarget() instanceof ServerPlayer sp && Umbra.blind(e.getEntity(), sp)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void breakSpeed(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed e) {
        float f = Distortion.get(e.getEntity().getMainHandItem());
        if (f > 0) e.setNewSpeed(e.getNewSpeed() * (1F - f / 100F * 0.5F));
        int m = Rays.stat(e.getEntity(), "mining");
        if (m > 0) e.setNewSpeed(e.getNewSpeed() * (1F + m / 100F));
    }

    @SubscribeEvent
    public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent e) {
        float f = Distortion.get(e.getItemStack());
        if (f >= 0.5F) {
            e.getToolTip().add(Component.literal("Искажение: " + Math.round(f) + "%").withStyle(ChatFormatting.DARK_PURPLE));
        }
        if (e.getItemStack().hasTag() && e.getItemStack().getTag().contains(Distortion.STITCH)) {
            e.getToolTip().add(Component.literal("Заштопано").withStyle(ChatFormatting.GOLD));
        }
    }

    @SubscribeEvent
    public static void dig(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed e) {
        if (!e.getEntity().level().isClientSide) Distortion.onDig(e.getEntity());
    }

    @SubscribeEvent
    public static void digStart(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) {
        if (!e.getLevel().isClientSide) Distortion.onDig(e.getEntity());
        if (e.getEntity() instanceof ServerPlayer sp) WispMoods.struck(sp, e.getPos());
    }

    @SubscribeEvent
    public static void fallenSafe(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && (Rescue.ignoresDamage(p, e.getSource()) || WispGifts.guarded(p, e.getSource()))) e.setCanceled(true);
    }

    /** Ender pearls and chorus fruit do not carry anyone through the Wall. */
    @SubscribeEvent
    public static void pearl(EntityTeleportEvent.EnderPearl e) {
        ServerPlayer p = e.getPlayer();
        if (!Border.mayBeAt(WorldState.get(p.server), p, new net.minecraft.world.phys.Vec3(e.getTargetX(), e.getTargetY(), e.getTargetZ()))) {
            e.setCanceled(true);
            p.displayClientMessage(Component.literal("Тьма глотает жемчуг.").withStyle(ChatFormatting.DARK_GRAY), true);
        }
    }

    @SubscribeEvent
    public static void chorus(EntityTeleportEvent.ChorusFruit e) {
        if (e.getEntityLiving() instanceof ServerPlayer p
                && !Border.mayBeAt(WorldState.get(p.server), p, new net.minecraft.world.phys.Vec3(e.getTargetX(), e.getTargetY(), e.getTargetZ()))) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (e.getSource().getEntity() instanceof ServerPlayer slayer) {
            ShardArts.killed(slayer, e.getEntity());
            Foes.killed(slayer, e.getEntity());
        }
        if (e.getEntity() instanceof DarkMonster dm && e.getSource().getEntity() instanceof ServerPlayer killer) {
            CoreManager.onShadowKilled(killer, dm);
            Umbra.shadowKilled(killer);
            DarkLanternItem.feed(killer);
            Companions.onShadowKill(killer, LightItems.holdingDarkBlade(killer));
            if (LightItems.holdingDarkBlade(killer)) DarknessMind.add(WorldState.get(killer.server), "blade", 6);
        }
        if (e.getEntity() instanceof ServerPlayer sp) {
            if (WispGifts.saves(sp, e.getSource()) || Finale.onDeath(sp)) e.setCanceled(true);
            else {
                Capers.died(sp, e.getSource());
                if (Rescue.onDeath(sp, e.getSource())) e.setCanceled(true);
            }
            if (!e.isCanceled()) Callings.died(sp);
        } else if (e.getSource().getEntity() instanceof ServerPlayer killer && LightItems.holdingDarkBlade(killer)
                && e.getEntity() instanceof DarkMonster && Rays.has(killer, "ls3") && killer.getRandom().nextFloat() < 0.25F) {
            e.getEntity().spawnAtLocation(new net.minecraft.world.item.ItemStack(com.snowikss.fadedworld.registry.ModItems.SMOLDERING_EMBER.get()));
            if (!Rays.has(killer, "s3")) addBladeConcern(killer);
        } else if (e.getSource().getEntity() instanceof ServerPlayer killer && LightItems.holdingDarkBlade(killer) && !Rays.has(killer, "s3")) {
            WorldState state = WorldState.get(killer.server);
            PlayerRecord r = state.player(killer.getUUID());
            r.concern = Math.min(100, r.concern + 3);
            state.setDirty();
        }
    }

    private static void addBladeConcern(ServerPlayer killer) {
        WorldState state = WorldState.get(killer.server);
        PlayerRecord r = state.player(killer.getUUID());
        r.concern = Math.min(100, r.concern + 3);
        state.setDirty();
    }

    private GameEvents() {}
}
