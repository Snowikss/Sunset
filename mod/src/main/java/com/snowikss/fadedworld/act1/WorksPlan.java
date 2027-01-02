package com.snowikss.fadedworld.act1;

/** What the three kinds of loot are for, without Minecraft: pieces of the night build, sparks teach, keepsakes call others. */
public final class WorksPlan {
    public static final int NIGHT = 0, SPARK = 1, KEEP = 2;
    static final String[] LOOT = {"осколки ночи", "искры", "памятки"};

    /** A house in the glade: who builds it with the Porter (-1 = all of them), what each level costs in pieces of the night and what it gives. */
    public record House(String name, int owner, int[] price, String[] gives) {}

    static final int FLOWERS = 0, NEST = 1, SHOP = 2, POOL = 3;
    static final House[] HOUSES = {
            new House("Цветник", 0, new int[]{8, 16}, new String[]{"цветы растут вдвое быстрее и берегут дольше", "на вылазку каждый уходит с цветком"}),
            new House("Гнездо", 1, new int[]{8, 16}, new String[]{"искры и памятки на вылазке видно издали", "первые полминуты вылазки видно всех жителей"}),
            new House("Мастерская", 2, new int[]{10, 18}, new String[]{"ещё два места в карманах", "ноша больше не тяжелит шаг"}),
            new House("Лунная купель", -1, new int[]{14, 24}, new String[]{"первые полминуты вылазки свет не жжёт", "умения отдыхают на треть меньше"})};

    /** What sparks teach, for all players together. */
    static final int QUIET = 0, HARDY = 1, DEEP = 2, FAR = 3;
    static final String[] ARTS = {"Тихий шаг", "Стойкость", "Глубокая тень", "Длинный рывок"};
    static final String[] ARTS_GIVE = {"тебя слышат и замечают слабее", "свет и лучи жгут медленнее", "во тьме прячешься на 2 с дольше", "скользишь на 2 блока дальше"};
    static final int[] ARTS_PRICE = {3, 6, 10};
    static final int MOST = 6;

    /** Keepsakes for the next nameless shade. */
    static int hire(int have) {
        return 2 + have;
    }

    /** What lies in a chest of a raid: always the same for the same chest. */
    static int loot(int seed, int x, int z, int left) {
        double n = HomeLand.hash(x + seed % 7919, z - seed % 104729, 70 + left);
        return n < 0.58 ? NIGHT : n < 0.87 ? SPARK : KEEP;
    }

    private WorksPlan() {}
}
