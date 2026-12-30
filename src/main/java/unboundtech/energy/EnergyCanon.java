package unboundtech.energy;

import unboundtech.UTLog;

/**
 * Канонические курсы конвертации энергии.
 *
 * Источник истины — канон дизайна в репо порта:
 * {@code docs/design/02_world_model.md} §3 (единая таблица курсов).
 *
 * ВСЕ конвертеры обязаны брать курсы отсюда — никакой предмет не хардкодит
 * собственный обменник. Значения переопределяются конфигом.
 *
 * <p><b>Терминология.</b> В моде НЕТ «ауры чанка»: классы
 * {@code AuraHelper}/{@code AuraChunk}/{@code AuraHandler} в порте — мёртвый
 * TC6-совместимый фасад (память, ничего не сохраняется и не читается).
 * Единственный источник вис в мире — <b>узлы</b> ({@code INode}) с
 * по-аспектной ёмкостью, поэтому курсы измеряются в «единицах аспекта узла».
 * См. канон §1.1.
 */
public final class EnergyCanon {

    /** Узел → EU: Эфирный Двигатель на спуске, EU за 1 ед. аспекта узла (Ignis/Potentia). */
    public static int EU_PER_NODE_ASPECT_SELL = 2_000;

    /** EU → узел: он же на подъёме, EU за 1 ед. аспекта узла. */
    public static int EU_PER_NODE_ASPECT_BUY = 8_000;

    /**
     * EU → вис в жезле: Сингулятор / иридиевый стержень (канон §3.1, строка 3).
     * Было 20 000; решением владельца курс снижен вдвое — обходной маршрут
     * (Двигатель за 8 000 плюс бесплатный набор жезлом) всё равно остаётся
     * дешевле, разрыв 25 %.
     */
    public static int EU_PER_VIS = 10_000;

    /**
     * Вис в жезле → EU: Фокус Заряда (канон §3.1, строка 4). Вдвое хуже
     * Эфирного Двигателя намеренно. Цикл EU → жезл → EU возвращает 10 %.
     */
    public static int EU_PER_WAND_VIS_BACK = 1_000;

    /**
     * Справочно (кода не требует): алюментум горит 6400 тиков (парити TC4,
     * восстановлено в порте 1.2.8.0) — генератор IC2 сам даёт с него ~16,000 EU.
     */
    public static final int EU_ALUMENTUM_REFERENCE = 16_000;

    // Курсы эссенции (Эссент. Горелка) и цена фиала удалены вместе с самими
    // объектами: решением владельца Фиал-станция и Эссент. Горелка вычеркнуты
    // из канона и из мода как бесполезные. Строка «Permutatio -> усиление UU»
    // была отменена раньше и по той же причине здесь отсутствует.

    /**
     * Флюкс-Конденсатор (T3): EU за 1 ед. `Praecantatio` с родного
     * Флюкс-Скруббера ТК (канон §3.1). ⚠️ Предварительно до замера темпа
     * скруббера. После вычеркивания горелки это ЕДИНСТВЕННЫЙ сток эссенции
     * в моде — и он принимает только Praecantatio, это принципиально.
     */
    public static int EU_PER_FLUX_ESSENTIA = 2_000;

    /**
     * Резонансный Расщепитель (T3): EU за операцию «1 составной → оба
     * компонента» (канон §3.4). Удешевлён с 6 000 решением владельца
     * (2026-12-27): 39 тиков по 32 EU, то есть полный ток LV. Нижняя граница —
     * половина курса Конденсатора: иначе отщеплять Praecantatio ради тока
     * стало бы выгоднее, чем бесплатной центрифугой.
     */
    public static int EU_PER_SPLIT = 1_200;

    /**
     * Аспектный Синтезатор (T5): EU за один примал в разложении аспекта. Вдвое
     * дороже виса в жезле: эссенцию можно запасать, продавать и тратить в наполнении.
     */
    public static int EU_PER_ESSENTIA_PRIMAL = 20_000;

    /** Аспекты сложнее этого Синтезатор не берёт. */
    public static int SYNTHESIS_PRIMAL_LIMIT = 16;

    /** Буфер Синтезатора: цена самого сложного аспекта обязана в него помещаться. */
    public static final int SYNTHESIZER_CAPACITY = 2_000_000;

    /**
     * Ёмкость буфера Эфирного Двигателя. Дублируется здесь намеренно: тайл нельзя
     * трогать из проверки конфига (она бежит в preInit, до реестра блоков), а
     * курс больше буфера делает машину мёртвой — условие «есть место под целую
     * порцию» не выполнится никогда.
     */
    public static final int AETHERIC_ENGINE_CAPACITY = 40_000;

    private EnergyCanon() {
    }

    /** Чем топят Эссентиальную Горелку (`essentia_burner.md` §5). */
    public static final thaumcraft.api.aspects.Aspect[] FUELS = {
            thaumcraft.api.aspects.Aspect.FIRE, thaumcraft.api.aspects.Aspect.ENERGY,
            thaumcraft.api.aspects.Aspect.ENTROPY, thaumcraft.api.aspects.Aspect.TREE,
            thaumcraft.api.aspects.Aspect.PLANT};

    /** Сколько EU даёт единица аспекта в Горелке; ноль, если он не горит. */
    public static int burnValue(thaumcraft.api.aspects.Aspect aspect) {
        if (aspect == thaumcraft.api.aspects.Aspect.FIRE || aspect == thaumcraft.api.aspects.Aspect.ENERGY) {
            return 2_000;
        }
        if (aspect == thaumcraft.api.aspects.Aspect.ENTROPY) {
            return 1_250;
        }
        return aspect == thaumcraft.api.aspects.Aspect.TREE || aspect == thaumcraft.api.aspects.Aspect.PLANT
                ? 500 : 0;
    }

    /**
     * «Второй закон таумодинамики»: цикл узел → EU → узел обязан терять >= 75%.
     * Кривой конфиг не роняет игру, но громко ругается в лог.
     */
    public static void validateSecondLaw() {
        if (EU_PER_NODE_ASPECT_BUY < 4 * EU_PER_NODE_ASPECT_SELL) {
            UTLog.warn("Energy config breaks the second law of thaumodynamics: "
                    + "recharging a node costs {} EU while draining it yields {} EU/unit "
                    + "(round-trip > 25%). Perpetuum mobile possible — fix unboundtech.cfg.",
                    EU_PER_NODE_ASPECT_BUY, EU_PER_NODE_ASPECT_SELL);
        }
        if (EU_PER_NODE_ASPECT_SELL > AETHERIC_ENGINE_CAPACITY) {
            UTLog.warn("Energy config: one node aspect is worth {} EU, which does not fit the "
                    + "Aetheric Engine buffer ({} EU) — the machine would never start. "
                    + "Lower eu_per_node_aspect_generated or the machine stays dead.",
                    EU_PER_NODE_ASPECT_SELL, AETHERIC_ENGINE_CAPACITY);
        }
        if (2 * EU_PER_SPLIT < EU_PER_FLUX_ESSENTIA) {
            UTLog.warn("Energy config: splitting an aspect costs {} EU, less than half of what the "
                    + "Flux Condenser pays for one Praecantatio ({} EU) — splitting for power beats "
                    + "the free centrifuge. Raise eu_per_split.", EU_PER_SPLIT, EU_PER_FLUX_ESSENTIA);
        }
        if (EU_PER_ESSENTIA_PRIMAL < 4 * EU_PER_FLUX_ESSENTIA) {
            UTLog.warn("Energy config: synthesizing one primal costs {} EU, less than four times what "
                    + "the Flux Condenser pays for one Praecantatio ({} EU). Raise eu_per_essentia_primal.",
                    EU_PER_ESSENTIA_PRIMAL, EU_PER_FLUX_ESSENTIA);
        }
        if ((long) EU_PER_ESSENTIA_PRIMAL * SYNTHESIS_PRIMAL_LIMIT > SYNTHESIZER_CAPACITY) {
            UTLog.warn("Energy config: the most complex aspect ({} primals at {} EU) does not fit the "
                    + "Aspect Synthesizer buffer ({} EU) — it would never be made.",
                    SYNTHESIS_PRIMAL_LIMIT, EU_PER_ESSENTIA_PRIMAL, SYNTHESIZER_CAPACITY);
        }
        if (EU_PER_VIS < EU_PER_NODE_ASPECT_SELL) {
            UTLog.warn("Energy config: wand vis ({} EU) is cheaper than node vis ({} EU) — "
                    + "direct wand charging would obsolete nodes. Fix unboundtech.cfg.",
                    EU_PER_VIS, EU_PER_NODE_ASPECT_SELL);
        }
    }
}
