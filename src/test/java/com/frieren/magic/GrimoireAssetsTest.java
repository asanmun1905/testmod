package com.frieren.magic;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class GrimoireAssetsTest {
    @Test
    void everySpellBookUsesItsOwnTransparentSprite() throws Exception {
        Path assets = Path.of("src/main/resources/assets/frieren_magic");
        try (var models = Files.newDirectoryStream(assets.resolve("models/item"), "grimoire_*.json")) {
            int count = 0;
            for (var model : models) {
                String id = model.getFileName().toString().replace(".json", "");
                var json = JsonParser.parseString(Files.readString(model)).getAsJsonObject();
                assertEquals("frieren_magic:item/" + id,
                        json.getAsJsonObject("textures").get("layer0").getAsString(), id);
                var sprite = ImageIO.read(assets.resolve("textures/item/" + id + ".png").toFile());
                assertNotNull(sprite, id);
                assertEquals(sprite.getWidth(), sprite.getHeight(), id);
                assertEquals(0, sprite.getRGB(0, 0) >>> 24, id);
                count++;
            }
            assertTrue(count >= 22);
        }
    }
}
