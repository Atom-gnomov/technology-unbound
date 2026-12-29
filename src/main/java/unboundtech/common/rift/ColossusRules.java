package unboundtech.common.rift;

/** Числа боя (`flux_colossus.md` §4–5) в одном месте и без Minecraft: их проверяют тесты. */
public final class ColossusRules {

    public static final int PYLONS = 4;
    public static final float HEALTH = 600.0F;

    /** Сколько забирает волна за раз и сколько за это прибавляется щита. */
    public static final double PULSE_EU = 100_000.0;
    public static final double EU_PER_SHIELD = 5_000.0;
    public static final float SHIELD_LIMIT = 60.0F;
    public static final float SHIELD_DECAY = 2.0F;

    private static final float[] REGEN = {0.0F, 0.5F, 1.0F, 1.5F, 2.0F};
    private static final float[] GUARD = {0.0F, 0.15F, 0.30F, 0.40F, 0.50F};
    private static final float FLOOR_STEP = 0.2F;

    private ColossusRules() {
    }

    /** Здоровья в секунду при стольких живых пилонах. */
    public static float regen(int live) {
        return REGEN[live];
    }

    /** Доля урона, которую гасит щит пилонов. */
    public static float guard(int live) {
        return GUARD[live];
    }

    /**
     * Ниже этой доли здоровья Колосс не опускается, пока пилоны живы. Регенерации
     * из карточки хватает против меча, но не против наносабли, а бой «в лоб» по
     * приёмке не должен опускать его ниже 80 %.
     */
    public static float floor(int live) {
        return FLOOR_STEP * live;
    }

    /** Фаза по живым пилонам: 1 «Страж», 2 «Перегрузка», 3 «Агония». */
    public static int phase(int live) {
        return live >= 3 ? 1 : live >= 1 ? 2 : 3;
    }

    /** Щит после волны, забравшей столько энергии. */
    public static float shieldAfterPulse(float shield, double drained) {
        return Math.min(SHIELD_LIMIT, shield + (float) (drained / EU_PER_SHIELD));
    }

    /** Итог удара: {остаток щита, урон здоровью}. */
    public static float[] take(float damage, float shield, int live, float health, float maxHealth) {
        float left = damage * (1.0F - guard(live));
        float soaked = Math.min(shield, left);
        left -= soaked;
        float allowed = live == 0 ? left : Math.max(0.0F, health - maxHealth * floor(live));
        return new float[]{shield - soaked, Math.min(left, allowed)};
    }

    /** Сколько сервиторов позвать: по двое на игрока, но не больше шести на арене. */
    public static int reinforcements(int players, int present) {
        return Math.max(0, Math.min(2 * Math.max(1, players), 6 - present));
    }
}
