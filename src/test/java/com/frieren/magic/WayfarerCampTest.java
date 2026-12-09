package com.frieren.magic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class WayfarerCampTest {
    @Test
    void templateKeepsItsLootAndFlowerPlantingSurface() throws IOException {
        var loader = getClass().getClassLoader();
        try (var input = loader.getResourceAsStream("data/frieren_magic/structure/wayfarer_camp.nbt")) {
            assertNotNull(input);
            CompoundTag template = NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
            var palette = template.getList("palette", Tag.TAG_COMPOUND);
            var blocks = template.getList("blocks", Tag.TAG_COMPOUND);

            CompoundTag chest = requireBlock(template, 6, 1, 4);
            CompoundTag flower = requireBlock(template, 2, 1, 7);
            CompoundTag soil = requireBlock(template, 2, 0, 7);
            assertEquals("minecraft:chest", palette.getCompound(chest.getInt("state")).getString("Name"));
            assertEquals("frieren_magic:chests/wayfarer_camp", chest.getCompound("nbt").getString("LootTable"));
            assertEquals("frieren_magic:blue_moon_weed", palette.getCompound(flower.getInt("state")).getString("Name"));
            assertEquals("minecraft:grass_block", palette.getCompound(soil.getInt("state")).getString("Name"));

            for (int i = 0; i < blocks.size(); i++) {
                int state = blocks.getCompound(i).getInt("state");
                assertTrue(state >= 0 && state < palette.size(), "Invalid palette entry at block " + i);
            }
        }
        try (var loot = loader.getResourceAsStream("data/frieren_magic/loot_table/chests/wayfarer_camp.json")) {
            assertNotNull(loot);
        }
    }

    private static CompoundTag requireBlock(CompoundTag template, int x, int y, int z) {
        var blocks = template.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            var block = blocks.getCompound(i);
            var pos = block.getList("pos", Tag.TAG_INT);
            if (pos.getInt(0) == x && pos.getInt(1) == y && pos.getInt(2) == z) return block;
        }
        return fail("Missing template block at " + x + ", " + y + ", " + z);
    }
}
