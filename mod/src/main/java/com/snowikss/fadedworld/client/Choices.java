package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.network.ChoicePacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Two small plates over somebody who waits for an answer. No window: the player looks at one and presses "use".
 * {@link Speech} draws them on the screen, also when the question comes from behind a door.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Choices {
    /** By Speaker.choice(): columns of the picture and words. */
    static final int[][] SIGN = {{}, {0, 1}, {2, 3}, {4, 5}, {4, 5}, {4, 5}, {0, 1}, {6, 7}, {0, 1}, {0, 1}};
    static final String[][] WORD = {{}, {"Входите!", "Не сейчас"}, {"Отругать", "Простить"}, {"Там, где свет", "Там, где темно"}, {"Держит свет", "Держит Тьму"}, {"Да", "Не знаю"}, {"Возьмусь", "Не сегодня"}, {"Милость", "Вещи"}, {"Давай вместе", "Справлюсь"}, {"С радостью", "Не сейчас"}};
    static final double REACH = 16;
    private static int hovered = -1;
    private static boolean hoveredFirst;

    /** A new picture begins: nothing is looked at yet. */
    static void forget() {
        hovered = -1;
    }

    /** Is the crosshair on this plate? The offsets are counted from the crosshair; only one plate at a time can be chosen. */
    static boolean look(net.minecraft.world.entity.Entity w, boolean first, float dx, float dy, float half) {
        if (hovered >= 0 || Math.max(Math.abs(dx), Math.abs(dy)) > half) return false;
        hovered = w.getId();
        hoveredFirst = first;
        return true;
    }

    @SubscribeEvent
    public static void press(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem() || hovered < 0) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        Minecraft mc = Minecraft.getInstance();
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || mc.player == null) return;
        Net.CHANNEL.sendToServer(new ChoicePacket(hovered, hoveredFirst));
        mc.player.playSound(net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_ON, 0.6F, hoveredFirst ? 1.3F : 1.0F);
    }

    private Choices() {}
}
