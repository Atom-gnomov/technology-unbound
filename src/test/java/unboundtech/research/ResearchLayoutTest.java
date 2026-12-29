package unboundtech.research;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/** Запись в занятой клетке порт отбрасывает, и из книги она пропадает. */
public class ResearchLayoutTest {

    @Test
    public void everyEntryHasItsOwnCell() throws Exception {
        String source = new String(Files.readAllBytes(Paths.get(
                "src/main/java/unboundtech/research/UTResearch.java")), StandardCharsets.UTF_8);
        Matcher entry = Pattern.compile("new ResearchItem\\(\\s*(\\w+), CATEGORY,.*?"
                + "\\n\\s+(-?\\d+, -?\\d+), \\d,", Pattern.DOTALL).matcher(source);
        Map<String, String> cells = new HashMap<>();
        while (entry.find()) {
            assertNull(entry.group(1) + " стоит в занятой клетке " + entry.group(2),
                    cells.put(entry.group(2), entry.group(1)));
        }
        assertTrue(cells.size() > 40);

        // С неизвестным родителем запись не откроется никогда.
        Matcher parents = Pattern.compile("setParents(?:Hidden)?\\(([^)]*)\\)").matcher(source);
        while (parents.find()) {
            for (String parent : parents.group(1).split(",")) {
                String key = parent.trim();
                if (!key.startsWith("\"")) {   // строками названы записи порта
                    assertTrue("нет записи " + key, cells.containsValue(key));
                }
            }
        }
    }
}
