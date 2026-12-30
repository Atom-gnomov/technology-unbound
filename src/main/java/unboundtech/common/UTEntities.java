package unboundtech.common;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import unboundtech.UnboundTech;
import unboundtech.common.entities.EntityFluxBullet;
import unboundtech.common.entities.EntityFluxColossus;
import unboundtech.common.entities.EntityFluxPuddle;
import unboundtech.common.entities.EntityHarpoon;
import unboundtech.common.entities.EntityMechanistArtisan;
import unboundtech.common.entities.EntityMechanistOverseer;
import unboundtech.common.entities.EntityMechanistServitor;
import unboundtech.common.entities.EntityMortarShell;
import unboundtech.common.entities.EntityPylonCore;
import unboundtech.common.entities.EntityRadSpit;
import unboundtech.common.entities.EntityRadTentacle;
import unboundtech.common.entities.EntityRiftTurret;
import unboundtech.common.entities.EntityTechnoSpirit;
import unboundtech.common.entities.EntityThaumonaut;
import unboundtech.common.entities.EntityVisClot;

/** Сущности мода. */
public final class UTEntities {

    private UTEntities() {
    }

    public static void register() {
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "flux_bullet"),
                EntityFluxBullet.class, "flux_bullet", 0, UnboundTech.instance,
                64, 1, true);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "techno_spirit"),
                EntityTechnoSpirit.class, "unboundtech.techno_spirit", 1, UnboundTech.instance,
                64, 3, true, 0x6E419A, 0xF7B03C);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "mortar_shell"),
                EntityMortarShell.class, "mortar_shell", 2, UnboundTech.instance,
                96, 1, true);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "flux_colossus"),
                EntityFluxColossus.class, "unboundtech.flux_colossus", 3, UnboundTech.instance,
                96, 2, true);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "mechanist_servitor"),
                EntityMechanistServitor.class, "unboundtech.mechanist_servitor", 4, UnboundTech.instance,
                64, 2, true, 0xB48E3C, 0x6FD8F0);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "pylon_core"),
                EntityPylonCore.class, "unboundtech.pylon_core", 5, UnboundTech.instance,
                96, 10, false);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "flux_puddle"),
                EntityFluxPuddle.class, "unboundtech.flux_puddle", 6, UnboundTech.instance,
                64, 20, false);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "mechanist_overseer"),
                EntityMechanistOverseer.class, "unboundtech.mechanist_overseer", 7, UnboundTech.instance,
                64, 2, true, 0x8F6A24, 0xFF9034);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "thaumonaut"),
                EntityThaumonaut.class, "unboundtech.thaumonaut", 8, UnboundTech.instance,
                64, 2, true, 0x5E5348, 0xC896EA);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "rift_turret"),
                EntityRiftTurret.class, "unboundtech.rift_turret", 9, UnboundTech.instance,
                64, 2, true, 0x4C4C56, 0xE45A40);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "harpoon"),
                EntityHarpoon.class, "unboundtech.harpoon", 10, UnboundTech.instance,
                64, 1, false);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "mechanist_artisan"),
                EntityMechanistArtisan.class, "unboundtech.mechanist_artisan", 11, UnboundTech.instance,
                64, 2, true, 0x5A3823, 0xCBA64C);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "vis_clot"),
                EntityVisClot.class, "unboundtech.vis_clot", 12, UnboundTech.instance,
                64, 10, true);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "rad_tentacle"),
                EntityRadTentacle.class, "unboundtech.rad_tentacle", 13, UnboundTech.instance,
                64, 2, false, 0x272B26, 0x86F03A);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "rad_spit"),
                EntityRadSpit.class, "unboundtech.rad_spit", 14, UnboundTech.instance,
                64, 10, true);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "spore_sac"),
                unboundtech.common.entities.EntitySporeSac.class, "unboundtech.spore_sac", 15, UnboundTech.instance,
                64, 10, true);
        EntityRegistry.registerModEntity(
                new ResourceLocation(UnboundTech.MODID, "decay_bolt"),
                unboundtech.common.entities.EntityDecayBolt.class, "unboundtech.decay_bolt", 16, UnboundTech.instance,
                64, 10, true);
    }
}
