package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.game.Foes;
import com.snowikss.fadedworld.game.Quests;
import com.snowikss.fadedworld.network.FoesPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** The journal of enemies on this side: pages of the diary for those that have been killed. */
@OnlyIn(Dist.CLIENT)
public final class FoeBook {
    private static final String ID = "foe:";
    private static List<Quests.Quest> pages = List.of();
    private static int ours;

    public static void onPacket(FoesPacket p) {
        List<Quests.Quest> out = new ArrayList<>();
        ours = 0;
        for (Map.Entry<String, Integer> e : p.killed().entrySet()) {
            var type = EntityType.byString(e.getKey());
            if (type.isEmpty()) continue;
            Foes.Page page = Foes.page(e.getKey());
            if (Foes.ours(e.getKey())) ours++;
            // how many times: in the place of the seconds, an enemy has no hurry
            out.add(new Quests.Quest(ID + e.getKey(), Quests.FOE, Quests.PICTURE, Items.AIR, type.get().getDescription().getString(), page.text(), List.of(), page.tip(), null, e.getValue()));
        }
        out.sort(Comparator.<Quests.Quest>comparingInt(q -> Foes.order(kind(q))).thenComparing(Quests.Quest::title));
        pages = List.copyOf(out);
        for (Quests.Quest q : pages) if (kind(q).equals(p.fresh())) QuestBanner.foe(q);
    }

    static void reset() {
        pages = List.of();
        ours = 0;
    }

    static List<Quests.Quest> pages() {
        return pages;
    }

    /** The id of the kind. */
    static String kind(Quests.Quest q) {
        return q.id().substring(ID.length());
    }

    static String head() {
        return "Враги: записано " + ours + " из " + Foes.all();
    }

    private FoeBook() {}
}
