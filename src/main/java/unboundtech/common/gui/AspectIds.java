package unboundtech.common.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import thaumcraft.api.aspects.Aspect;

/**
 * Номера аспектов для пересылки на экран: место тега в алфавитном списке,
 * считая с единицы. Набор аспектов у сервера и клиента общий, значит и номера.
 */
public final class AspectIds {

    private static List<String> tags = Collections.emptyList();

    private AspectIds() {
    }

    private static List<String> tags() {
        if (tags.size() != Aspect.aspects.size()) {
            List<String> sorted = new ArrayList<>(Aspect.aspects.keySet());
            Collections.sort(sorted);
            tags = sorted;
        }
        return tags;
    }

    /** @return номер аспекта; 0, если аспекта нет */
    public static int of(Aspect aspect) {
        return aspect == null ? 0 : tags().indexOf(aspect.getTag()) + 1;
    }

    public static Aspect byId(int id) {
        return id < 1 || id > tags().size() ? null : Aspect.getAspect(tags().get(id - 1));
    }
}
