package unboundtech.common.entities;

import unboundtech.common.rift.RiftKind;

/** Чем дерётся Мастеровой (`mechanist_artisan.md` §4): у каждого цеха свой инструмент. */
public enum ArtisanTool {

    /** Паяльник: укол на длину щупа. */
    IRON(12, 24, 22, 3.0F, 0.0F, false),
    /** Отбойный молоток: достаёт всех, кто перед ним. */
    DRILL(20, 34, 30, 3.0F, 45.0F, false),
    /** Недоделанный жезл: сгусток вис раз в три секунды. */
    WAND(14, 26, 34, 10.0F, 0.0F, true),
    /** Ковш: металл выплёскивается веером. */
    LADLE(16, 30, 36, 3.0F, 50.0F, false),
    /** Обрез: выстрел раз в четыре секунды. */
    SHOTGUN(16, 30, 50, 12.0F, 0.0F, true);

    /** За столько тиков до удара направление уже не меняется. */
    public static final int LOCK = 4;

    /** Тик удара и тик, когда инструмент опущен. */
    public final int hit;
    public final int end;
    /** Передышка до следующего замаха. */
    public final int rest;
    public final float reach;
    /** Половина угла веера в градусах; ноль, если бьёт по прямой. */
    public final float half;
    public final boolean ranged;

    ArtisanTool(int hit, int end, int rest, float reach, float half, boolean ranged) {
        this.hit = hit;
        this.end = end;
        this.rest = rest;
        this.reach = reach;
        this.half = half;
        this.ranged = ranged;
    }

    public static ArtisanTool of(RiftKind kind) {
        return values()[kind.ordinal()];
    }

    /**
     * Достаёт ли удар: {@code ahead} и {@code aside} — где стоит цель относительно
     * взгляда, {@code width} — её ширина.
     */
    public boolean reaches(double ahead, double aside, double width) {
        double far = Math.sqrt(ahead * ahead + aside * aside);
        if (far - width / 2.0 > this.reach) {
            return false;
        }
        if (this.half == 0.0F) {
            return ahead > -0.2 && Math.abs(aside) < 0.3 + width / 2.0;
        }
        return far < 0.6 || ahead / far > Math.cos(Math.toRadians(this.half));
    }
}
