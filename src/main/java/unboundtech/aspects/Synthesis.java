package unboundtech.aspects;

import thaumcraft.api.aspects.Aspect;

/** Во что обходится аспект Синтезатору: число прималов в полном разложении. */
public final class Synthesis {

    /** Формулы у аспекта нет: чужой мод завёл его без составных частей. */
    public static final int UNKNOWN = -1;

    private Synthesis() {
    }

    /**
     * Прималы считаются с повторами: Potentia это 2, Machina 13.
     *
     * @param limit дальше считать незачем; ответ больше limit значит «слишком сложный»
     */
    public static int primals(Aspect aspect, int limit) {
        return primals(aspect, limit, 0);
    }

    private static int primals(Aspect aspect, int limit, int depth) {
        if (isPrimal(aspect)) {
            return 1;
        }
        Aspect[] parts = aspect == null ? null : aspect.getComponents();
        if (parts == null || parts.length != 2) {
            return UNKNOWN;
        }
        if (depth > limit) {
            return limit + 1;   // чужой аспект, составленный сам из себя
        }
        int sum = 0;
        for (Aspect part : parts) {
            int count = primals(part, limit, depth + 1);
            if (count == UNKNOWN) {
                return UNKNOWN;
            }
            sum += count;
            if (sum > limit) {
                return limit + 1;
            }
        }
        return sum;
    }

    /** Сам порт считает прималом всё, у чего нет частей, поэтому шестеро перечислены. */
    private static boolean isPrimal(Aspect aspect) {
        return aspect == Aspect.AIR || aspect == Aspect.EARTH || aspect == Aspect.FIRE
                || aspect == Aspect.WATER || aspect == Aspect.ORDER || aspect == Aspect.ENTROPY;
    }

    /** §4: свет дал бы вечный нитор, а порчу за деньги не печатаем. */
    public static boolean forbidden(Aspect aspect) {
        return aspect == Aspect.LIGHT || aspect == Aspect.TAINT;
    }
}
