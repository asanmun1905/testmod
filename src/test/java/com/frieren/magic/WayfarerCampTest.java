package com.frieren.magic;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.*;

class WayfarerCampTest {
    @Test
    void templateAndItsLootArePackagedTogether() throws IOException {
        var loader = getClass().getClassLoader();
        try (var input = loader.getResourceAsStream("data/frieren_magic/structure/wayfarer_camp.nbt")) {
            assertNotNull(input);
            try (var nbt = new GZIPInputStream(input)) {
                assertEquals(10, nbt.read(), "Structure template must have a compound root");
                String template = new String(nbt.readAllBytes(), StandardCharsets.ISO_8859_1);
                assertTrue(template.contains("frieren_magic:chests/wayfarer_camp"));
                assertTrue(template.contains("frieren_magic:blue_moon_weed"));
            }
        }
        try (var config = loader.getResourceAsStream("data/frieren_magic/worldgen/structure/wayfarer_camp.json");
             var loot = loader.getResourceAsStream("data/frieren_magic/loot_table/chests/wayfarer_camp.json")) {
            assertNotNull(config);
            assertNotNull(loot);
            String definition = new String(config.readAllBytes(), StandardCharsets.UTF_8);
            // In 1.21.1, JigsawPlacement only adds the root piece when size is positive.
            assertTrue(Pattern.compile("\"size\"\\s*:\\s*[1-9]\\d*").matcher(definition).find());
        }
    }
}
