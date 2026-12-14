"""Generate the original ruined archive structure template (Minecraft Java 1.21.1)."""

import gzip
import struct
from pathlib import Path
from random import Random

AIR = "air"
SIZE = (13, 10, 15)
CHEST = (9, 1, 12)
LOOT_TABLE = "frieren_magic:chests/ruined_archive"


def build_archive():
    blocks = {}
    random = Random(94837)

    def stone():
        return random.choices(
            ["stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks"],
            weights=[5, 3, 2],
        )[0]

    # Underground stacks with a stone ceiling and a side alcove.
    for z in range(8, 15):
        for x in range(1, 12):
            for y in range(5):
                boundary = x in (1, 11) or z in (8, 14) or y in (0, 4)
                blocks[x, y, z] = stone() if boundary else AIR
    for x in (2, 3, 4, 7, 8):
        for y in (1, 2):
            blocks[x, y, 13] = "bookshelf"
    for x in (7, 8, 9, 10):
        blocks[x, 1, 10] = stone()
        blocks[x, 2, 10] = stone()
    blocks[3, 1, 11] = "lectern"
    blocks[2, 1, 9] = "lantern"
    blocks[10, 1, 13] = "lantern"
    blocks[CHEST] = "chest[facing=west]"

    # Open courtyard and a broken entrance arch at the surface.
    for z in range(0, 14):
        for x in range(2, 11):
            blocks[x, 5, z] = stone()
            for y in (6, 7):
                blocks[x, y, z] = AIR
    for x in (1, 11):
        for z in range(1, 14):
            if (x, z) in {(1, 7), (1, 8), (11, 3), (11, 4), (11, 11)}:
                continue
            for y in range(5, 7 + (x + z) % 3):
                blocks[x, y, z] = stone()
    for x in (4, 8):
        for y in range(6, 10):
            blocks[x, y, 1] = stone()
    for x in (5, 7):
        blocks[x, 9, 1] = "chiseled_stone_bricks"
    for x, z in ((3, 3), (9, 7), (4, 11), (8, 13)):
        blocks[x, 6, z] = "moss_carpet"

    # A three-block-wide stair leads north to south and opens into the stacks.
    for z in range(4, 9):
        floor = 9 - z
        for x in range(5, 8):
            blocks[x, floor, z] = "stone_brick_stairs[facing=north]"
            for y in range(floor + 1, 8):
                blocks[x, y, z] = AIR
        for x in (4, 8):
            for y in range(floor, 6):
                blocks[x, y, z] = stone()

    return blocks


def nbt_string(value):
    encoded = value.encode("ascii")
    return struct.pack(">H", len(encoded)) + encoded


def tag(kind, name, payload):
    return bytes((kind,)) + nbt_string(name) + payload


def compound(*tags):
    return b"".join(tags) + b"\x00"


def list_tag(name, kind, payloads):
    return tag(9, name, struct.pack(">Bi", kind, len(payloads)) + b"".join(payloads))


def int_tag(name, value):
    return tag(3, name, struct.pack(">i", value))


def string_tag(name, value):
    return tag(8, name, nbt_string(value))


def int_list(name, values):
    return list_tag(name, 3, [struct.pack(">i", value) for value in values])


def block_state(description):
    name, _, properties = description.rstrip("]").partition("[")
    fields = [string_tag("Name", f"minecraft:{name}")]
    if properties:
        key, value = properties.split("=")
        fields.append(tag(10, "Properties", compound(string_tag(key, value))))
    return compound(*fields)


def encode_structure(blocks):
    palette = sorted(set(blocks.values()))
    state_indices = {name: index for index, name in enumerate(palette)}
    entries = []
    for x, y, z in sorted(blocks, key=lambda pos: (pos[1], pos[2], pos[0])):
        position = (x, y, z)
        fields = [int_list("pos", position), int_tag("state", state_indices[blocks[position]])]
        if position == CHEST:
            fields.append(tag(10, "nbt", compound(
                string_tag("id", "minecraft:chest"),
                string_tag("LootTable", LOOT_TABLE),
            )))
        entries.append(compound(*fields))

    return tag(10, "", compound(
        int_tag("DataVersion", 3955),
        int_list("size", SIZE),
        list_tag("palette", 10, [block_state(name) for name in palette]),
        list_tag("blocks", 10, entries),
        list_tag("entities", 10, []),
    ))


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[1]
    destination = root / "src/main/resources/data/frieren_magic/structure/ruined_archive.nbt"
    destination.write_bytes(gzip.compress(encode_structure(build_archive()), mtime=0))
