package unboundtech.mech;

import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;
import unboundtech.common.mech.MechKit;

public class MechKitTest {

    private static final Path ASSETS = Paths.get("src/main/resources/assets/unboundtech");

    @Test
    public void everyPieceHasNamesAndIcon() throws IOException {
        for (String lang : new String[]{"ru_ru", "en_us"}) {
            String text = new String(Files.readAllBytes(ASSETS.resolve("lang/" + lang + ".lang")),
                    StandardCharsets.UTF_8);
            for (MechKit kit : MechKit.values()) {
                assertTrue(lang + " " + kit.id, text.contains("unboundtech.mech." + kit.id + "="));
            }
        }
        for (MechKit kit : MechKit.values()) {
            assertTrue(kit.id, Files.exists(ASSETS.resolve("models/item/mech/" + kit.id + ".json")));
        }
    }
}
