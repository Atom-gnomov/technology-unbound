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

    /** Страница без строки в языковом файле показывает игроку голый ключ. */
    @Test
    public void everyPageHasText() throws Exception {
        String source = read("src/main/java/unboundtech/research/UTResearch.java");
        java.util.Set<String> keys = new java.util.TreeSet<>();
        Matcher page = Pattern.compile("\"(unboundtech\\.research_page\\.\\w+\\.\\w+)\"").matcher(source);
        while (page.find()) {
            keys.add(page.group(1));
        }
        Matcher list = Pattern.compile("WHISPERS = \\{(.*?)\\}", Pattern.DOTALL).matcher(source);
        assertTrue(list.find());
        for (String name : list.group(1).trim().split("\\s*,\\s*")) {
            Matcher value = Pattern.compile("String " + name + " =\\s*\"(\\w+)\"").matcher(source);
            assertTrue(name, value.find());
            keys.add("unboundtech.research_page." + value.group(1) + ".w");
        }
        Matcher records = Pattern.compile(
                "record\\((\\w+), new AspectList.*?new ItemStack\\([\\w.]+\\), (\\d)\\)",
                Pattern.DOTALL).matcher(source);
        while (records.find()) {
            for (int i = 1; i <= Integer.parseInt(records.group(2)); i++) {
                keys.add("unboundtech.research_page." + records.group(1) + "." + i);
            }
        }
        assertTrue(keys.size() > 165);
        for (String lang : new String[]{"ru_ru", "en_us"}) {
            String text = "\n" + read("src/main/resources/assets/unboundtech/lang/" + lang + ".lang");
            for (String key : keys) {
                assertTrue(lang + ": нет " + key, text.contains("\n" + key + "="));
            }
        }
    }

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }
}
