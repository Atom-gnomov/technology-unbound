package unboundtech.compat.srp;

import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import unboundtech.CompatIds;

/**
 * Аспекты паразитам Scape and Run: Parasites, чтобы таумометр мог их осмотреть.
 * Мод берётся только через имена в реестре: его код закрытый.
 */
public final class SRPAspects {

    private static final String[] ASSIMILATED = {
            "sim_human", "sim_villager", "sim_adventurer", "sim_cow", "sim_sheep", "sim_pig",
            "sim_wolf", "sim_horse", "sim_bear", "sim_squid", "sim_enderman", "sim_bigspider"};

    private static final String[] PRIMITIVE = {
            "buglin", "pri_longarms", "pri_manducater", "pri_summoner", "pri_reeker",
            "pri_yelloweye", "pri_bolster", "pri_arachnida", "pri_devourer", "pri_vermin",
            "pri_tozoon"};

    private SRPAspects() {
    }

    /** Имена для открытия записи осмотром. */
    public static String[] entities() {
        String[] names = new String[ASSIMILATED.length + PRIMITIVE.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = CompatIds.SRP + ":" + (i < ASSIMILATED.length
                    ? ASSIMILATED[i] : PRIMITIVE[i - ASSIMILATED.length]);
        }
        return names;
    }

    public static void register() {
        for (String name : ASSIMILATED) {
            tag(name, new AspectList().add(Aspect.FLESH, 4).add(Aspect.EXCHANGE, 3)
                    .add(Aspect.ELDRITCH, 2));
        }
        for (String name : PRIMITIVE) {
            tag(name, new AspectList().add(Aspect.ELDRITCH, 4).add(Aspect.FLESH, 3)
                    .add(Aspect.HUNGER, 3));
        }
    }

    private static void tag(String name, AspectList aspects) {
        ThaumcraftApi.registerEntityTag(CompatIds.SRP + ":" + name, aspects);
    }
}
