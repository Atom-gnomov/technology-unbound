package unboundtech.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import unboundtech.UTLog;
import unboundtech.UnboundTech;
import unboundtech.common.mech.MechKit;

/** Свой значок вещам IC2 с механистской меткой: обёртка над моделями IC2. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class MechLook {

    private static final String ACTIVE = "nano_saber_active";

    private MechLook() {
    }

    private static List<String> icons() {
        List<String> names = new ArrayList<>();
        for (MechKit kit : MechKit.values()) {
            names.add(kit.id);
        }
        names.add(ACTIVE);
        return names;
    }

    @SubscribeEvent
    public static void onTooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        if (MechKit.of(event.getItemStack()) != null) {
            event.getToolTip().add(net.minecraft.client.resources.I18n.format("unboundtech.mech.tooltip"));
        }
    }

    @SubscribeEvent
    public static void onStitch(TextureStitchEvent.Pre event) {
        for (String name : icons()) {
            event.getMap().registerSprite(new ResourceLocation(UnboundTech.MODID, "items/mech/" + name));
        }
    }

    @SubscribeEvent
    public static void onBake(ModelBakeEvent event) {
        Map<String, IBakedModel> mine = new java.util.HashMap<>();
        for (String name : icons()) {
            try {
                net.minecraftforge.client.model.IModel model = ModelLoaderRegistry.getModel(
                        new ResourceLocation(UnboundTech.MODID, "item/mech/" + name));
                mine.put(name, model.bake(model.getDefaultState(), DefaultVertexFormats.ITEM,
                        ModelLoader.defaultTextureGetter()));
            } catch (Exception e) {
                UTLog.warn("Mechanist icon {} not baked: {}", name, e.toString());
            }
        }
        List<ModelResourceLocation> keys = new ArrayList<>();
        for (ModelResourceLocation key : event.getModelRegistry().getKeys()) {
            if (key.getNamespace().equals("ic2")) {
                keys.add(key);
            }
        }
        int wrapped = 0;
        for (ModelResourceLocation key : keys) {
            String path = key.getPath();
            String last = path.substring(path.lastIndexOf('/') + 1);
            IBakedModel look = mine.get(last);
            if (look != null) {
                event.getModelRegistry().putObject(key,
                        new Wrapped(event.getModelRegistry().getObject(key), look));
                wrapped++;
            }
        }
        UTLog.info("Mechanist icons: {} IC2 models wrapped", wrapped);
    }

    /** Всё от модели IC2; если на стеке метка, её переопределения отдают наш значок. */
    private static final class Wrapped implements IBakedModel {

        private final IBakedModel base;
        private final ItemOverrideList overrides;

        private Wrapped(IBakedModel base, IBakedModel look) {
            this.base = base;
            this.overrides = new ItemOverrideList(java.util.Collections.emptyList()) {
                @Override
                public IBakedModel handleItemState(IBakedModel model, ItemStack stack,
                        @Nullable World world, @Nullable EntityLivingBase holder) {
                    if (MechKit.of(stack) != null) {
                        return look;
                    }
                    return base.getOverrides().handleItemState(base, stack, world, holder);
                }
            };
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long rand) {
            return this.base.getQuads(state, side, rand);
        }

        @Override
        public boolean isAmbientOcclusion() {
            return this.base.isAmbientOcclusion();
        }

        @Override
        public boolean isGui3d() {
            return this.base.isGui3d();
        }

        @Override
        public boolean isBuiltInRenderer() {
            return this.base.isBuiltInRenderer();
        }

        @Override
        public TextureAtlasSprite getParticleTexture() {
            return this.base.getParticleTexture();
        }

        @Override
        public ItemOverrideList getOverrides() {
            return this.overrides;
        }

        @Override
        public org.apache.commons.lang3.tuple.Pair<? extends IBakedModel, javax.vecmath.Matrix4f>
                handlePerspective(net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType type) {
            return this.base.handlePerspective(type);
        }
    }
}
