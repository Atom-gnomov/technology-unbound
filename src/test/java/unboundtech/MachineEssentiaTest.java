package unboundtech;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import org.junit.BeforeClass;
import org.junit.Test;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import unboundtech.common.tiles.TileEssentiaVaultController;
import unboundtech.common.tiles.TileResonantSplitter;

/** Правила обмена эссенцией, на которых машины уже ошибались. */
public class MachineEssentiaTest {

    @BeforeClass
    public static void bootstrap() {
        Bootstrap.register();
    }

    private static TileResonantSplitter splitter() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("UTOutA", "terra");
        tag.setInteger("UTOutAmtA", 5);
        tag.setString("UTOutB", "vitreus");
        tag.setInteger("UTOutAmtB", 3);
        TileResonantSplitter tile = new TileResonantSplitter();
        tile.readCustomNBT(tag);
        return tile;
    }

    /** Тяга со всех сторон держала и выходную трубу: половины не уходили. */
    @Test
    public void splitterPullsOnlyFromBelow() {
        TileResonantSplitter tile = splitter();
        for (EnumFacing side : EnumFacing.VALUES) {
            boolean below = side == EnumFacing.DOWN;
            assertEquals(below, tile.canInputFrom(side));
            assertEquals(!below, tile.canOutputTo(side));
            if (!below) {
                assertEquals(0, tile.getSuctionAmount(side));
                assertNull(tile.getSuctionType(side));
            }
        }
    }

    /** Отказ не должен съедать то, что есть. */
    @Test
    public void refusedTakeKeepsTheEssentia() {
        TileResonantSplitter tile = splitter();
        assertFalse(tile.takeFromContainer(Aspect.EARTH, 8));
        assertEquals(5, tile.containerContains(Aspect.EARTH));
        assertTrue(tile.takeFromContainer(Aspect.EARTH, 5));
        assertEquals(0, tile.containerContains(Aspect.EARTH));
        assertEquals(3, tile.containerContains(Aspect.CRYSTAL));
    }

    /** Одна тяга на трубе и на шине: иначе узел у порта гонял запас по кругу. */
    @Test
    public void vaultSitsBetweenPlainAndLabelledJars() {
        assertTrue(TileEssentiaVaultController.SUCTION > 32);
        assertTrue(TileEssentiaVaultController.SUCTION < 64);
        assertEquals(TileEssentiaVaultController.SUCTION,
                new TileEssentiaVaultController().getMinimumSuction());
    }

    /** Несобранный накопитель ничего не принимает и не отдаёт. */
    @Test
    public void unbuiltVaultStaysShut() {
        TileEssentiaVaultController vault = new TileEssentiaVaultController();
        vault.setAspects(new AspectList().add(Aspect.AIR, 10));
        assertEquals(0, vault.getSuctionAmount(EnumFacing.UP));
        assertEquals(0, vault.takeEssentia(Aspect.AIR, 1, EnumFacing.UP));
        assertEquals(0, vault.addEssentia(Aspect.AIR, 1, EnumFacing.UP));
        assertEquals(10, vault.containerContains(Aspect.AIR));
    }
}
