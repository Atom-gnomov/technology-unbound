package unboundtech.client.gui;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileAethericEngine;
import unboundtech.common.tiles.TileBusNode;
import unboundtech.common.tiles.TileCartridgeLine;
import unboundtech.common.tiles.TileEssentiaVaultController;
import unboundtech.common.tiles.TileFluxCondenser;
import unboundtech.common.tiles.TileInductionCrucible;
import unboundtech.common.tiles.TileMachine;
import unboundtech.common.tiles.TileMechanistMortar;
import unboundtech.common.tiles.TileResonantSplitter;
import unboundtech.common.tiles.TileSingulator;

/** Какой экран у какой машины. */
@SideOnly(Side.CLIENT)
public final class UTGuiFactory {

    private static final Map<Class<? extends TileMachine>, Function<ContainerMachine, GuiMachine>>
            SCREENS = new HashMap<>();

    static {
        SCREENS.put(TileAethericEngine.class, GuiAethericEngine::new);
        SCREENS.put(TileFluxCondenser.class, GuiFluxCondenser::new);
        SCREENS.put(TileResonantSplitter.class, GuiResonantSplitter::new);
        SCREENS.put(TileInductionCrucible.class, GuiInductionCrucible::new);
        SCREENS.put(TileBusNode.class, GuiBusNode::new);
        SCREENS.put(TileEssentiaVaultController.class, GuiVaultController::new);
        SCREENS.put(unboundtech.common.tiles.TilePhialStation.class, GuiPhialStation::new);
        SCREENS.put(unboundtech.common.tiles.TileEssentiaBurner.class, GuiEssentiaBurner::new);
        SCREENS.put(unboundtech.common.tiles.TileTemplateBench.class, GuiTemplateBench::new);
        SCREENS.put(TileSingulator.class, GuiSingulator::new);
        SCREENS.put(TileCartridgeLine.class, GuiCartridgeLine::new);
        SCREENS.put(TileMechanistMortar.class, GuiMechanistMortar::new);
        SCREENS.put(unboundtech.common.tiles.TileAspectSynthesizer.class, GuiAspectSynthesizer::new);
    }

    private UTGuiFactory() {
    }

    public static GuiMachine create(ContainerMachine container) {
        return SCREENS.get(container.getTile().getClass()).apply(container);
    }
}
