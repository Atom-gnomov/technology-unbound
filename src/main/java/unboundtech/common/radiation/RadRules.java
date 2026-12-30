package unboundtech.common.radiation;

import net.minecraft.util.math.MathHelper;

/** Числа рад-грозы (`docs/design/radiation.md`). Игру не трогает, поэтому проверяется тестом. */
public final class RadRules {

    /** Гроза действует на столько блоков вокруг каждого игрока. */
    public static final int ZONE = 48;
    public static final int STORM = 12_000;
    /** Через столько тиков от начала выбирается очаг. */
    public static final int FOCUS_AFTER = 600;
    /** За столько гроза стихает, когда с очагом покончено. */
    public static final int CALM = 1_200;
    public static final int FOCUS_NEAR = 24;
    public static final int FOCUS_FAR = 40;
    /** Ближе этого к нашим механизмам очаг не встаёт. */
    public static final int FOCUS_CLEAR = 16;
    /** Дальше этого очаг игрока не касается: ни сообщения, ни столба. */
    public static final int FOCUS_HEARD = 128;

    public static final int DOSE_EVERY = 100;
    /** Чуть больше промежутка: иначе эффект гас бы между двумя дозами. */
    public static final int DOSE = 120;
    public static final int DOSE_CAP = 1_200;
    public static final int BITE = 200;
    public static final int FLESH_EATEN = 1_200;

    public static final int CLOUD_RADIUS = 3;
    public static final int CLOUD = 300;
    public static final float RISE = 0.25F;

    /** Споровый мешок и лопнувший Пузырник. */
    public static final int SPORES = 200;

    /** Корка: облучает на столько блоков во все стороны, крыша не спасает. */
    public static final int CRUST_RADIUS = 2;
    /** За секунду; сама секунда из этого и уйдёт. */
    public static final int CRUST_DOSE = 40;
    public static final int CRUST_CAP = 600;
    /** Горящий грязный алюментум; доза и потолок у него те же, что у корки. */
    public static final int FUME_RADIUS = 3;
    public static final int CRUST_CLOUD = 100;
    public static final int TENDRIL = 100;

    /** Гниющие Пустоши: столько мутантов держится вокруг игрока и на таком расстоянии их считают. */
    public static final int WASTE_CROWD = 12;
    public static final int WASTE_SIGHT = 64;
    /** Щупальце растёт, когда на столько блоков вокруг никого не осталось. */
    public static final int WASTE_HUNT = 32;
    /** Дальше этого от игроков мутант Пустошей пропадает. */
    public static final int WASTE_FORGET = 96;

    private static final int[] WAVE = {4, 6, 8, 10, 12};

    private RadRules() {
    }

    /** Сколько мобов встаёт в очаге; тир от 1 до 5. */
    public static int wave(int tier) {
        return WAVE[MathHelper.clamp(tier, 1, WAVE.length) - 1];
    }

    /** Доля дождей, которые оказываются грозой. */
    public static float chance(int tier, float perTier) {
        return MathHelper.clamp(perTier * MathHelper.clamp(tier, 1, WAVE.length), 0.0F, 1.0F);
    }

    /** Сколько тиков радиации останется после дозы. Большую чужую дозу не урезает. */
    public static int dose(int left, int add, int cap) {
        return Math.max(left, Math.min(cap, left + add));
    }

    /** Сторона света от 0 (север) по часовой стрелке до 7. */
    public static int heading(double dx, double dz) {
        return Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4.0)), 8);
    }

    /** Насколько жёлтое небо: в последнюю минуту сходит на нет. */
    public static float strength(long left) {
        return MathHelper.clamp(left / (float) CALM, 0.0F, 1.0F);
    }
}
