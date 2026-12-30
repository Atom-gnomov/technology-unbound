package unboundtech.client;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.UnboundTech;
import unboundtech.common.UTBlocks;
import unboundtech.common.UTItems;

/**
 * Модели предметов-блоков. Отдельный клиентский подписчик вместо
 * {@code @SidedProxy}: серверной половины у мода пока нет, а
 * {@link ModelRegistryEvent} и так приходит только на клиенте.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class UTModels {

    private static final ModelResourceLocation PDA_HELD = new ModelResourceLocation(
            UnboundTech.MODID + ":mechanist_pda_held", "inventory");

    private UTModels() {
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public static void onWorldDrawn(net.minecraftforge.client.event.RenderWorldLastEvent event) {
        net.minecraft.entity.Entity eye = net.minecraft.client.Minecraft.getMinecraft().getRenderViewEntity();
        if (eye != null) {
            RenderMechanistArtisan.warnings(eye, event.getPartialTicks());
            BeamView.draw(eye, event.getPartialTicks());
        }
    }

    /**
     * Аркебуза и пулемёт: обёртка модели пишет TransformType до
     * TEISR-рендера, потому что движение положено только в руках.
     */
    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public static void onModelBake(net.minecraftforge.client.event.ModelBakeEvent event) {
        for (Item gun : new Item[]{UTItems.fluxArquebus, UTItems.mechanistArquebus,
                UTItems.fluxMachinegun, UTItems.disintegrator}) {
            ModelResourceLocation key = new ModelResourceLocation(
                    gun.getRegistryName(), "inventory");
            net.minecraft.client.renderer.block.model.IBakedModel base =
                    event.getModelRegistry().getObject(key);
            if (base != null) {
                event.getModelRegistry().putObject(key, new PerspectiveCapture(base));
            }
        }
        ModelResourceLocation flat = new ModelResourceLocation(
                UTItems.mechanistPda.getRegistryName(), "inventory");
        event.getModelRegistry().putObject(flat, new unboundtech.client.pda.PdaModel(
                event.getModelRegistry().getObject(flat), event.getModelRegistry().getObject(PDA_HELD)));
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public static void registerModels(ModelRegistryEvent event) {
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityFluxBullet.class,
                        RenderFluxBullet::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityTechnoSpirit.class,
                        RenderTechnoSpirit::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityMortarShell.class,
                        manager -> new net.minecraft.client.renderer.entity.RenderSnowball<>(
                                manager, net.minecraft.init.Items.FIRE_CHARGE,
                                net.minecraft.client.Minecraft.getMinecraft()
                                        .getRenderItem()));
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityFluxColossus.class,
                        RenderFluxColossus::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityMechanistServitor.class,
                        RenderMechanistServitor::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityMechanistOverseer.class,
                        RenderMechanistOverseer::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityPylonCore.class,
                        RenderPylonCore::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityFluxPuddle.class,
                        RenderFluxPuddle::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityThaumonaut.class,
                        RenderThaumonaut::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityHarpoon.class,
                        RenderHarpoon::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityRiftTurret.class,
                        RenderRiftTurret::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityMechanistArtisan.class,
                        RenderMechanistArtisan::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityVisClot.class,
                        RenderVisClot::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityRadTentacle.class,
                        RenderRadTentacle::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityRadSpit.class,
                        manager -> new RenderRadSpit<>(manager, 1.3F));
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(
                        unboundtech.common.entities.EntityDecayBolt.class,
                        manager -> new RenderRadSpit<>(manager, 0.8F));
        net.minecraftforge.fml.client.registry.RenderingRegistry
                .registerEntityRenderingHandler(unboundtech.common.entities.EntitySporeSac.class,
                        manager -> new net.minecraft.client.renderer.entity.RenderSnowball<>(manager, UTItems.sporeSac,
                                net.minecraft.client.Minecraft.getMinecraft().getRenderItem()));
        ModelLoader.setCustomStateMapper(UTBlocks.contaminatedWater,
                new net.minecraft.client.renderer.block.statemap.StateMap.Builder()
                        .ignore(net.minecraftforge.fluids.BlockFluidBase.LEVEL).build());
        TESRAwakeningPedestal.register();
        TESRTemplateBench.register();
        TESRRiftPress.register();
        UTItems.colossusHeart.setTileEntityItemStackRenderer(new RenderColossusHeart());
        RenderMechanistMortar.register();
        TESRSingulator.register();
        TESRAspectSynthesizer.register();
        // Револьвер: Java-модель через TEISR (школа Flan's Mod) — json
        // builtin/entity даёт только display-повороты.
        UTItems.mechanistPda.setTileEntityItemStackRenderer(new unboundtech.client.pda.PdaHand());
        ModelLoader.registerItemVariants(UTItems.mechanistPda, PDA_HELD);
        UTItems.fluxRevolver.setTileEntityItemStackRenderer(
                new RenderFluxRevolver());
        UTItems.fluxArquebus.setTileEntityItemStackRenderer(
                new RenderFluxArquebus("flux_arquebus"));
        UTItems.mechanistArquebus.setTileEntityItemStackRenderer(
                new RenderFluxArquebus("mechanist_arquebus"));
        UTItems.fluxMachinegun.setTileEntityItemStackRenderer(
                new RenderFluxMachinegun());
        UTItems.disintegrator.setTileEntityItemStackRenderer(new RenderDisintegrator());
        for (Block block : UTBlocks.all()) {
            if (UTBlocks.itemless(block)) {
                continue;
            }
            Item item = Item.getItemFromBlock(block);
            if (block == UTBlocks.riftEmblem) {
                for (unboundtech.common.rift.RiftKind kind : unboundtech.common.rift.RiftKind.values()) {
                    ModelLoader.setCustomModelResourceLocation(item, kind.ordinal(),
                            new ModelResourceLocation(block.getRegistryName() + "_" + kind.key, "inventory"));
                }
                continue;
            }
            if (block instanceof unboundtech.common.blocks.BlockRiftStyled) {
                unboundtech.common.blocks.BlockRiftStyled stone = (unboundtech.common.blocks.BlockRiftStyled) block;
                for (int meta = 0; meta < stone.looks(); meta++) {
                    ModelLoader.setCustomModelResourceLocation(item, meta, new ModelResourceLocation(
                            UnboundTech.MODID + ":" + stone.look(meta), "inventory"));
                }
                continue;
            }
            ModelLoader.setCustomModelResourceLocation(item, 0,
                    new ModelResourceLocation(block.getRegistryName(), "inventory"));
        }
        for (int mode = 0; mode < unboundtech.common.items.ItemIchorIridiumBlade.MODES; mode++) {
            ModelLoader.setCustomModelResourceLocation(UTItems.ichorIridiumBlade, mode,
                    new ModelResourceLocation(UTItems.ichorIridiumBlade.getRegistryName() + "_" + mode, "inventory"));
        }
        for (Item item : UTItems.all()) {
            if (item == UTItems.ichorIridiumBlade) {
                continue;
            }
            for (int kind = 1; item instanceof unboundtech.common.items.ItemSixAspects
                    && kind < unboundtech.common.items.ItemSixAspects.KINDS; kind++) {
                ModelLoader.setCustomModelResourceLocation(item, kind, new ModelResourceLocation(
                        item.getRegistryName() + "_" + kind, "inventory"));
            }
            for (int kind = 1; item == UTItems.transmutationSheet
                    && kind < unboundtech.common.Transmutation.values().length; kind++) {
                ModelLoader.setCustomModelResourceLocation(item, kind, new ModelResourceLocation(
                        item.getRegistryName() + "_" + kind, "inventory"));
            }
            ModelLoader.setCustomModelResourceLocation(item, 0,
                    new ModelResourceLocation(item.getRegistryName(), "inventory"));
        }
    }
}
