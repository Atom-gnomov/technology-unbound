package unboundtech.common.radiation;

import net.minecraft.util.math.MathHelper;

/** Числа Рад-Щупальца (`docs/design/radiation.md` §5). Игру не трогает, поэтому проверяется тестом. */
public final class TentacleRules {

    /** Столько тиков оно лезет из земли и столько же оседает. */
    public static final int GROW = 40;
    /** Замах перед плевком и перед хлыстом: по нему видно, что сейчас будет. */
    public static final int WINDUP = 10;
    /** Весь приём вместе с замахом. */
    public static final int ACT = 20;

    public static final double SPIT_RANGE = 8.0;
    public static final int SPIT_EVERY = 40;
    public static final float SPIT_DAMAGE = 6.0F;
    public static final int SPIT_DOSE = 400;

    public static final double WHIP_RANGE = 4.0;
    public static final int WHIP_EVERY = 100;
    public static final float WHIP_DAMAGE = 8.0F;

    public static final double AURA_RANGE = 3.0;
    public static final int AURA_DOSE = 60;

    /** Ближе этого второе не вырастет. */
    public static final int APART = 128;
    /** Кто ближе, тому и засчитают, если добил не игрок. */
    public static final int CREDIT = 64;
    /** Сколько стоит после грозы, прежде чем осесть. */
    public static final int LINGER = 1_200;

    /** Больше игра существу не даёт. */
    private static final float MOST_HEALTH = 1024.0F;

    private static final int[] HEALTH = {60, 100, 160, 240, 360};
    private static final float[] SHARE = {1.0F, 0.5F, 0.25F, 0.0F};

    private TentacleRules() {
    }

    /** @param killed сколько таких игрок уже убил за сегодня */
    public static float health(int tier, int killed, boolean tainted) {
        return Math.min(MOST_HEALTH, HEALTH[MathHelper.clamp(tier, 1, HEALTH.length) - 1]
                * (1.0F + 0.5F * MathHelper.clamp(killed, 0, SHARE.length - 1)) * (tainted ? 1.5F : 1.0F));
    }

    /** Доля добычи и опыта: полная, половина, четверть, ничего. */
    public static float share(int killed) {
        return SHARE[MathHelper.clamp(killed, 0, SHARE.length - 1)];
    }

    public static int experience(int tier, int killed) {
        return Math.round(40 * MathHelper.clamp(tier, 1, HEALTH.length) * share(killed));
    }

    /** Чью добычу роняет: в Искажении на тир выше, но не выше пятого. */
    public static int lootTier(int tier, boolean tainted) {
        return MathHelper.clamp(tainted ? tier + 1 : tier, 1, HEALTH.length);
    }

    /** У новичка защиты ещё нет, поэтому первый тир вокруг себя не облучает. */
    public static boolean aura(int tier) {
        return tier > 1;
    }

    /** Дробная часть отдаётся шансом, иначе половина от одной вещи всегда была бы нулём. */
    public static int portion(int whole, float share, float roll) {
        float part = whole * share;
        int sure = (int) part;
        return roll < part - sure ? sure + 1 : sure;
    }
}
