package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.QuietHudPacket;
import com.snowikss.fadedworld.network.QuietHudPacket.Row;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** SPOILERS. The words and icons that the quiet place shows (see Quiet). Short, and always with numbers. */
public final class QuietCards {
    /** Cells of textures/gui/quiet_icons.png, see tools/gui/quiet_icons.py. */
    public static final int MASK = 1, FEAR = 8, DEEP = 14, CLOCK = 15, TREE = 16, OFFER = 17, EYE = 18, LOST = 21, UP = 22;
    static final List<String> GIFTS = List.of("shards", "mask", "mend", "forget", "calm", "ray", "way", "key");
    static final List<String> PRICES = List.of("fear", "growth", "tired", "sparks", "dim", "shy", "deep");

    static String gift(String id, int lvl) {
        return switch (id) {
            case "shards" -> "Осколки Тьмы: " + Quiet.shards(lvl) + (lvl >= 3 ? ", Звёздное стекло: 1" : ", Пепельная нить: " + (2 + lvl));
            case "mask" -> "Тени не замечают тебя 20 минут, если не подходить вплотную";
            case "mend" -> "С твоих вещей сойдёт всё искажение";
            case "forget" -> "Тьма забудет одну уловку, которой научилась у вас";
            case "calm" -> "Этой ночью на вас не нападут всерьёз";
            case "ray" -> "2 Луча в твоё древо";
            case "way" -> "Точное место ближайшей Цитадели";
            case "key" -> "Ключ Ядра для следующего Разжигания";
            default -> "?";
        };
    }

    static String price(String id, boolean cheap) {
        return switch (id) {
            case "fear" -> "Твоя озабоченность вырастет на " + (cheap ? 15 : 25);
            case "growth" -> "Тьма станет старше на " + (cheap ? 18 : 30) + " минут";
            case "tired" -> "Слабость на " + (cheap ? 6 : 10) + " минут";
            case "sparks" -> "Ядро потеряет " + (cheap ? 6 : 10) + "% искр до Разжигания";
            case "dim" -> "Круг света сожмётся до рассвета";
            case "shy" -> "Жители у Ядра отвыкнут от тебя";
            case "deep" -> "Тьма станет старше на " + (cheap ? 36 : 60) + " минут, озабоченность вырастет на " + (cheap ? 18 : 30);
            default -> "?";
        };
    }

    /** What the next age of the place brings. */
    static String next(int lvl) {
        return switch (lvl) {
            case 0 -> "Дальше здесь сможет вырасти Ключ Ядра";
            case 1 -> "Дальше: больше осколков, плоды зреют быстрее";
            case 2 -> "Дальше: Звёздное стекло среди даров";
            case 3 -> "Дальше: самые щедрые и быстрые плоды";
            default -> "Роща выросла полностью";
        };
    }

    static List<Row> deal(String gift, String price, int lvl, boolean cheap, boolean done) {
        return List.of(new Row(GIFTS.indexOf(gift), done ? "Получено" : "Получишь", gift(gift, lvl)),
                new Row(FEAR + PRICES.indexOf(price), done ? "Заплачено" : "Отдашь", price(price, cheap)));
    }

    static void look(ServerPlayer p, String title, List<Row> rows, float bar, String hint) {
        Net.to(p, new QuietHudPacket(QuietHudPacket.LOOK, title, rows, bar, hint, 0));
    }

    static void news(ServerPlayer p, String title, List<Row> rows, String hint, int ticks) {
        Net.to(p, new QuietHudPacket(QuietHudPacket.NEWS, title, rows, -1, hint, ticks));
    }

    static void enter(ServerPlayer p, String title, String hint) {
        Net.to(p, new QuietHudPacket(QuietHudPacket.ENTER, title, List.of(), -1, hint, 110));
    }

    static void state(ServerPlayer p, float noise, String word, int mask) {
        Net.to(p, new QuietHudPacket(QuietHudPacket.STATE, "", List.of(), noise, word, mask));
    }

    static String minutes(int seconds) {
        return Math.max(1, Math.round(seconds / 60F)) + " мин";
    }

    /** For the test pictures. */
    public static List<QuietHudPacket> demo(int k) {
        QuietHudPacket state = new QuietHudPacket(QuietHudPacket.STATE, "", List.of(), k == 1 ? 0.7F : 0.1F, k == 1 ? "Убери свет из рук" : "Тихо", k == 2 ? 1190 : 0);
        return List.of(state, switch (k) {
            case 0 -> new QuietHudPacket(QuietHudPacket.ENTER, "Тихая роща", List.of(), -1, "Здесь меняются. Говори тише, свет убери", 110);
            case 1 -> new QuietHudPacket(QuietHudPacket.LOOK, "", deal("key", "deep", 1, false, false), 0.57F, "Держи правую кнопку, чтобы сорвать. Только один", 200);
            case 2 -> new QuietHudPacket(QuietHudPacket.NEWS, "Сделка состоялась", deal("mask", "growth", 1, false, true), -1, "Новые плоды через 36 мин. Осколок Тьмы в дупло ускорит", 200);
            default -> new QuietHudPacket(QuietHudPacket.LOOK, "Тихая роща, ступень 2 из 5", List.of(new Row(UP, "", next(1)), new Row(LOST, "", "Здесь лежит твоё потерянное: 3. Возьми пустой рукой"),
                    new Row(OFFER, "", "Положи осколок Тьмы, лепесток или кость, и роща вырастет быстрее")), 0.4F, "", 200);
        });
    }

    private QuietCards() {}
}
