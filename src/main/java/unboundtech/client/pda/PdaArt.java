package unboundtech.client.pda;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.block.material.MapColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.UnboundTech;
import unboundtech.common.items.ItemMechanistPda;
import unboundtech.common.pda.PdaNet;

/**
 * Рисует экран КПК: местность, значки Разломов, стрелку к цели. Значки лежат
 * справа на листе панели (tools/gen_pda.py, {@code sheet}).
 */
@SideOnly(Side.CLIENT)
public final class PdaArt {

    public static final ResourceLocation SHEET =
            new ResourceLocation(UnboundTech.MODID, "textures/gui/mechanist_pda.png");
    public static final int SHEET_W = 512;
    public static final int SHEET_H = 256;
    private static final int LEFT = 320;

    private static final Map<Integer, int[]> INK = new HashMap<>();

    private final int size;
    private final java.util.function.Predicate<PdaNet.Signal> shown;
    private DynamicTexture picture;
    private ResourceLocation name;
    private int drawnZoom = -1;
    private int drawnX;
    private int drawnZ;
    private int drawnVersion = -1;

    /**
     * @param size точек на стороне карты
     * @param shown какие Разломы показывать
     */
    public PdaArt(int size, java.util.function.Predicate<PdaNet.Signal> shown) {
        this.size = size;
        this.shown = shown;
    }

    /** Номера биомов раздаёт мир, в другом они могут достаться другим. */
    static void forget() {
        INK.clear();
    }

    // ================= местность =================

    /** Карта вокруг игрока со всеми отметками; левый верхний угол в нуле. */
    public void draw(EntityPlayer player, int zoom, @Nullable ItemMechanistPda.Goal goal,
                     float partial, @Nullable BlockPos chosen) {
        int scale = ItemMechanistPda.SCALE[zoom];
        double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * partial;
        double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partial;
        this.redraw(zoom, MathHelper.floor(x / scale), MathHelper.floor(z / scale));
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(this.name);
        Gui.drawModalRectWithCustomSizedTexture(0, 0, 0.0F, 0.0F, this.size, this.size, this.size, this.size);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        Minecraft.getMinecraft().getTextureManager().bindTexture(SHEET);
        for (int i = PdaData.signals().size() - 1; i >= 0; i--) {   // ближние поверх дальних
            PdaNet.Signal next = PdaData.signals().get(i);
            int px = this.place(next.entrance.getX(), scale, this.drawnX);
            int pz = this.place(next.entrance.getZ(), scale, this.drawnZ);
            int rim = next.small ? 4 : 6;
            if (this.shown.test(next) && px >= rim && pz >= rim && px < this.size - rim && pz < this.size - rim) {
                sign(next, px, pz);
                if (next.origin.equals(chosen)) {
                    part(px - 9, pz - 9, 48, 32, 19, 19);
                }
            }
        }
        if (goal != null) {
            this.goal(goal, scale);
        }
        int middle = this.size / 2;
        GlStateManager.pushMatrix();
        GlStateManager.translate(middle, middle, 0.0F);
        GlStateManager.rotate(MathHelper.wrapDegrees(player.rotationYaw + 180.0F), 0.0F, 0.0F, 1.0F);
        GlStateManager.translate(-4.5F, -5.0F, 0.0F);
        part(0, 0, 16, 32, 9, 9);
        GlStateManager.popMatrix();
    }

    /** Точка карты для этой координаты. */
    private int place(int block, int scale, int middle) {
        return Math.floorDiv(block, scale) - middle + this.size / 2;
    }

    /** Разлом под курсором или {@code null}. */
    @Nullable
    public PdaNet.Signal under(int mouseX, int mouseY, int zoom) {
        for (PdaNet.Signal next : PdaData.signals()) {
            int scale = ItemMechanistPda.SCALE[zoom];
            int reach = next.small ? 4 : 6;
            if (this.shown.test(next)
                    && Math.abs(this.place(next.entrance.getX(), scale, this.drawnX) - mouseX) <= reach
                    && Math.abs(this.place(next.entrance.getZ(), scale, this.drawnZ) - mouseY) <= reach) {
                return next;
            }
        }
        return null;
    }

    /** Кольцо вокруг цели, а если она за краем — уголок у рамки в её сторону. */
    private void goal(ItemMechanistPda.Goal goal, int scale) {
        int px = this.place(goal.entrance.getX(), scale, this.drawnX);
        int pz = this.place(goal.entrance.getZ(), scale, this.drawnZ);
        int low = 8;
        int high = this.size - 9;
        if (px >= low && pz >= low && px <= high && pz <= high) {
            part(px - 9, pz - 9, 48, 32, 19, 19);
            return;
        }
        double dx = px - this.size / 2.0;
        double dz = pz - this.size / 2.0;
        double fit = (this.size / 2.0 - 10.0) / Math.max(Math.abs(dx), Math.abs(dz));
        int at = (int) Math.round(this.size / 2.0 + dx * fit);
        int down = (int) Math.round(this.size / 2.0 + dz * fit);
        part(at - 5, down - 5, goal.kind.ordinal() * 16, 0, 11, 11);
        GlStateManager.pushMatrix();
        GlStateManager.translate(at + 0.5F, down + 0.5F, 0.0F);
        GlStateManager.rotate((float) Math.toDegrees(Math.atan2(dx, -dz)), 0.0F, 0.0F, 1.0F);
        GlStateManager.translate(-3.5F, -10.0F, 0.0F);
        part(0, 0, 72, 32, 7, 5);
        GlStateManager.popMatrix();
    }

    private void redraw(int zoom, int x, int z) {
        if (this.picture == null) {
            this.picture = new DynamicTexture(this.size, this.size);
            this.name = Minecraft.getMinecraft().getTextureManager()
                    .getDynamicTextureLocation("unboundtech_pda", this.picture);
        }
        if (zoom == this.drawnZoom && x == this.drawnX && z == this.drawnZ
                && this.drawnVersion == PdaData.version) {
            return;
        }
        this.drawnZoom = zoom;
        this.drawnX = x;
        this.drawnZ = z;
        this.drawnVersion = PdaData.version;
        int[] out = this.picture.getTextureData();
        for (int row = 0; row < this.size; row++) {
            for (int col = 0; col < this.size; col++) {
                int px = x - this.size / 2 + col;
                int pz = z - this.size / 2 + row;
                PdaNet.Tile tile = PdaData.land(zoom, px >> 5, pz >> 5);
                out[row * this.size + col] = tile == null ? blank(px, pz)
                        : ink(tile.biomes, (px & 31) + 1, (pz & 31) + 1, px, pz);
            }
        }
        this.picture.updateDynamicTexture();
    }

    /** Местность ещё не пришла: тёмная сетка. */
    private static int blank(int x, int z) {
        return (x & 15) == 0 || (z & 15) == 0 ? 0xFF1C2622 : 0xFF11161A;
    }

    private static int ink(short[] land, int col, int row, int x, int z) {
        int[] here = ink(land[row * PdaNet.ROW + col]);
        int[] north = ink(land[(row - 1) * PdaNet.ROW + col]);
        int[] west = ink(land[row * PdaNet.ROW + col - 1]);
        int grain = (x * 73856093 ^ z * 19349663) >>> 7 & 15;
        int colour = here[grain < here[3] ? 1 : 0];
        // свет сверху-слева, как на обычной карте: перепад высот между биомами
        int rise = here[2] * 2 - north[2] - west[2];
        double light = rise > 40 ? 1.16 : rise < -40 ? 0.78 : 1.0;
        if (here[4] != 0 && here[4] != north[4] | here[4] != west[4]) {
            light = 0.84;   // берег
        }
        return shade(colour, light);
    }

    private static int shade(int colour, double light) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            out |= Math.min(255, (int) ((colour >> shift & 255) * light)) << shift;
        }
        return out;
    }

    /** Чем рисовать биом: цвет, крапинка, высота, густота крапинок из 16, вода ли это. */
    private static int[] ink(short id) {
        return INK.computeIfAbsent((int) id, key -> mix(Biome.getBiome(key)));
    }

    private static int[] mix(@Nullable Biome biome) {
        if (biome == null) {
            return new int[]{0x6B6B6B, 0x5A5A5A, 0, 3, 0};
        }
        Set<Type> types = BiomeDictionary.getTypes(biome);
        int height = (int) (biome.getBaseHeight() * 100.0F);
        if (types.contains(Type.OCEAN) || types.contains(Type.RIVER)) {
            if (types.contains(Type.SNOWY)) {
                return new int[]{0xA6C4E6, 0xC6DAF0, 0, 4, 1};
            }
            return height < -150 ? new int[]{0x2C4C94, 0x305299, 0, 3, 1}
                    : new int[]{0x3C66B4, 0x416CBA, 0, 3, 1};
        }
        int ground = 0x7FB238;
        try {
            MapColor top = biome.topBlock.getMapColor(null, BlockPos.ORIGIN);
            ground = top == MapColor.GRASS ? shade(biome.getGrassColorAtPos(BlockPos.ORIGIN), 0.86)
                    : shade(top.colorValue, 0.9);
        } catch (RuntimeException e) {
            // чужому биому понадобился настоящий мир: останется обычная трава
        }
        if (types.contains(Type.SNOWY)) {
            return new int[]{0xE6ECF0, types.contains(Type.FOREST) || types.contains(Type.CONIFEROUS)
                    ? 0x5E7A66 : 0xD2DCE4, height, types.contains(Type.FOREST) ? 6 : 3, 0};
        }
        if (types.contains(Type.FOREST) || types.contains(Type.JUNGLE)) {
            return new int[]{shade(ground, 0.8), shade(ground, 0.58), height, 6, 0};
        }
        if (types.contains(Type.MOUNTAIN)) {
            return new int[]{shade(ground, 0.88), 0x8C8C88, height, 6, 0};
        }
        if (types.contains(Type.SWAMP)) {
            return new int[]{shade(ground, 0.72), 0x46588A, height, 4, 0};
        }
        return new int[]{ground & 0xFFFFFF, shade(ground, 0.92), height, 3, 0};
    }

    // ================= значки =================

    /** Кусок листа значков; {@code u} от левого края листа значков. */
    public static void part(int x, int y, int u, int v, int w, int h) {
        Gui.drawModalRectWithCustomSizedTexture(x, y, LEFT + u, v, w, h, SHEET_W, SHEET_H);
    }

    /** Значок цеха серединой в точке; лист уже привязан. */
    public static void sign(PdaNet.Signal signal, int x, int y) {
        if (signal.small) {
            part(x - 3, y - 3, signal.kind.ordinal() * 16, 16, 7, 7);
        } else {
            part(x - 5, y - 5, signal.kind.ordinal() * 16, 0, 11, 11);
        }
        if (signal.cleared) {
            part(x - 1, y - 1, 0, 32, 9, 8);
        }
    }

    /** Стрелка к цели: вверх значит вперёд по взгляду. Середина в нуле. */
    public static void needle(EntityPlayer player, BlockPos to, float partial) {
        double dx = to.getX() + 0.5 - player.posX;
        double dz = to.getZ() + 0.5 - player.posZ;
        float yaw = player.prevRotationYaw
                + MathHelper.wrapDegrees(player.rotationYaw - player.prevRotationYaw) * partial;
        GlStateManager.pushMatrix();
        GlStateManager.rotate((float) Math.toDegrees(Math.atan2(-dx, dz)) - yaw, 0.0F, 0.0F, 1.0F);
        GlStateManager.translate(-5.5F, -5.5F, 0.0F);
        part(0, 0, 32, 32, 11, 11);
        GlStateManager.popMatrix();
    }
}
