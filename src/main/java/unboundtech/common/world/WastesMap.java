package unboundtech.common.world;

import java.util.Random;

/**
 * Где лежат Гниющие Пустоши. Мир поделён на квадраты, в каждом не больше одного пятна, а в его
 * середине Кратер. Всё считается из сида, поэтому хранить нечего. Проверяется тестом.
 */
public final class WastesMap {

    /** Ближе этого к началу мира пятен нет: первым игрок зелёный дождь увидеть не должен. */
    public static final int CLEAR = 900;
    private static final int LEAST = 110;
    private static final int MOST = 180;
    /** Край неровный и выступает за радиус не больше чем на столько. */
    private static final double RAGGED = 0.35;
    public static final int MARGIN = 256;

    private WastesMap() {
    }

    /** Пятно квадрата или ничего, если оно вышло бы слишком близко к началу мира. */
    public static Spot spot(long seed, int spacing, int squareX, int squareZ) {
        if (spacing <= 0) {
            return null;
        }
        Random random = new Random(seed ^ squareX * 341873128712L ^ squareZ * 132897987541L ^ 0x57A57E5L);
        random.nextInt();
        int span = spacing - MARGIN * 2;
        // Середина кратна 16: так Кратер целиком ложится в один заход генератора.
        int x = squareX * spacing + MARGIN + random.nextInt(span) >> 4 << 4;
        int z = squareZ * spacing + MARGIN + random.nextInt(span) >> 4 << 4;
        Spot spot = new Spot(x, z, LEAST + random.nextInt(MOST - LEAST + 1), random.nextDouble() * Math.PI * 2.0,
                random.nextDouble() * Math.PI * 2.0, random.nextDouble() * Math.PI * 2.0);
        return (double) x * x + (double) z * z < (double) CLEAR * CLEAR ? null : spot;
    }

    public static final class Spot {
        public final int x;
        public final int z;
        public final int radius;
        private final double first;
        private final double second;
        private final double third;

        private Spot(int x, int z, int radius, double first, double second, double third) {
            this.x = x;
            this.z = z;
            this.radius = radius;
            this.first = first;
            this.second = second;
            this.third = third;
        }

        public boolean near(int fromX, int fromZ, int toX, int toZ) {
            double far = this.radius * (1.0 + RAGGED);
            return toX >= this.x - far && fromX <= this.x + far && toZ >= this.z - far && fromZ <= this.z + far;
        }

        public boolean holds(int blockX, int blockZ) {
            double dx = blockX - this.x;
            double dz = blockZ - this.z;
            double angle = Math.atan2(dz, dx);
            double edge = this.radius * (1.0 + 0.18 * Math.sin(3.0 * angle + this.first)
                    + 0.11 * Math.sin(5.0 * angle + this.second) + 0.05 * Math.sin(11.0 * angle + this.third));
            return dx * dx + dz * dz <= edge * edge;
        }
    }
}
