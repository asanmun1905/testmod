package com.frieren.magic.gametest;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.spell.BeamTiming;
import com.frieren.magic.spell.DefensiveBarrierSpell;
import com.mojang.authlib.GameProfile;
import com.frieren.magic.entity.ZoltraakProjectileEntity;
import com.frieren.magic.registry.ModEntities;
import com.frieren.magic.spell.BarrierPlane;
import com.frieren.magic.spell.ZoltraakSpell;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(FrierenMagic.MOD_ID)
@PrefixGameTestTemplate(false)
public class BarrierTests {
    @GameTest(template = "archive_test")
    public static void largeErodesRimBeforeCenter(GameTestHelper h) {
        var shield = h.spawnWithNoFreeWill(ModEntities.DEFENSIVE_BARRIER_CASTER.get(), 1, 1, 1);
        shield.setPos(shield.position().add(0, 15, 0));
        var plane = BarrierPlane.of(shield, 1);
        var point = plane.center();
        var center = plane.at(point);
        var contact = new BarrierPlane.Contact(shield, point, plane.normal(), point, center, plane.normal().scale(-1));
        for (int i = 0; i < 40; i++)
            DefensiveBarrierSpell.absorb(h.getLevel(), contact, "zoltraak_large", 2);
        h.assertTrue(shield.holes() == 0, "High mana shield opened under sustained fire");
        shield.consumeBarrierMana(3300);
        float reserve = shield.getBarrierIntegrity();
        for (int i = 0; i < 12; i++)
            com.frieren.magic.spell.DefensiveBarrierSpell.absorb(h.getLevel(), contact, "zoltraak_large", 2);
        h.assertTrue(shield.holes() != 0 && (shield.holes() & center.bit()) == 0, "Rim must give way first");
        for (int i = 0; i < 22; i++)
            com.frieren.magic.spell.DefensiveBarrierSpell.absorb(h.getLevel(), contact, "zoltraak_large", 2);
        h.assertTrue(BarrierPlane.of(shield, 1).at(point) == null, "Center did not open");
        h.assertTrue(Math.abs(reserve - shield.getBarrierIntegrity() - 68f/4500) < .0001, "Charged once per cell");
        h.succeed();
    }

    @GameTest(template = "archive_test")
    public static void closeLargeSealWearsBarrier(GameTestHelper h) {
        var shield = stationaryShield(h);
        Vec3 normal = BarrierPlane.of(shield, 1).normal();
        var caster = largeCaster(h, shield.getEyePosition().add(normal.scale(3)), normal);
        try {
            float integrity = shield.getBarrierIntegrity();
            int active = (int) Math.ceil(20 * ModConfig.ZOLTRAAK_LARGE_CHARGE_SEC.get());
            if (active % 8 == 0) active += 2; // The mock has no connection for the periodic cast packet.
            new ZoltraakSpell().tickSustained(caster, h.getLevel(), active);
            h.assertTrue(shield.getBarrierIntegrity() < integrity, "Barrier before muzzle took no wear");
        } finally {
            ZoltraakSpell.setVariantOverride(caster.getUUID(), "auto");
        }
        h.succeed();
    }

    @GameTest(template = "archive_test")
    public static void largeBurstReachesTargetWhenFacetOpensBeforeArrival(GameTestHelper h) {
        var shield = stationaryShield(h);
        Vec3 normal = BarrierPlane.of(shield, 1).normal();
        var caster = largeCaster(h, shield.getEyePosition().add(normal.scale(6)), normal);
        var target = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 1, 1, 1);
        target.setPos(shield.position().subtract(normal.scale(2)));
        target.setNoGravity(true);
        float health = target.getHealth();
        var eye = caster.getEyePosition();
        var contact = BarrierPlane.first(h.getLevel(), caster, eye, shield.getEyePosition(), 1);
        h.assertTrue(contact != null, "Initial shot must be blocked");
        try {
            new ZoltraakSpell().cast(caster, h.getLevel(), 20);
        } finally {
            ZoltraakSpell.setVariantOverride(caster.getUUID(), "auto");
        }
        shield.consumeBarrierMana(3400);
        h.runAfterDelay(2, () -> DefensiveBarrierSpell.absorb(h.getLevel(), contact, "zoltraak_single", 18));
        h.runAfterDelay(BeamTiming.BURST_TICKS + 2, () -> {
            h.assertTrue(target.getHealth() < health, "Burst stayed clipped to a facet that had already opened");
            h.assertTrue(health - target.getHealth() < ModConfig.ZOLTRAAK_LARGE_BURST_DAMAGE.get(),
                    "A small gap passed a full beam");
            h.succeed();
        });
    }

    @GameTest(template = "archive_test")
    public static void coneUsesLocalRadiusAndWearsMultipleCells(GameTestHelper h) {
        var shield = stationaryShield(h);
        var plane = BarrierPlane.of(shield, 1);
        Vec3 start = plane.center().add(plane.normal().scale(6));
        Vec3 end = shield.getEyePosition();
        var contact = BarrierPlane.firstCone(h.getLevel(), null, start, end, 1, .15, .25);
        h.assertTrue(contact != null && contact.owner() == shield, "Cone missed shield");
        shield.consumeBarrierMana(3400);
        DefensiveBarrierSpell.absorb(h.getLevel(), contact, "zoltraak_single", 18);
        h.assertTrue(BarrierPlane.firstCone(h.getLevel(), null, start, end, 1, .05, .03) == null,
                "Narrow cone should fit through the gap");
        var wide = BarrierPlane.firstCone(h.getLevel(), null, start, end, 1, .15, .25);
        h.assertTrue(wide != null, "Cone lost contact with adjacent facets");
        DefensiveBarrierSpell.absorbWide(h.getLevel(), wide, "vollzanbel", 65, 1.65);
        h.assertTrue(Long.bitCount(shield.holes()) > 2, "Cone only damaged one facet");
        h.assertTrue(BarrierPlane.of(shield, 1).at(plane.center().add(plane.right().scale(2.40)).add(plane.up().scale(BarrierPlane.HEIGHT * .5))) != null,
                "Cone damaged a facet outside the footprint");
        h.succeed();
    }

    private static com.frieren.magic.entity.SpellCasterDummyEntity stationaryShield(GameTestHelper h) {
        var shield = h.spawnWithNoFreeWill(ModEntities.DEFENSIVE_BARRIER_CASTER.get(), 1, 1, 1);
        shield.setPos(shield.position().add(0, 12, 0));
        shield.setYRot(0);
        shield.setYHeadRot(0);
        shield.setXRot(0);
        shield.setNoGravity(true);
        return shield;
    }

    private static ServerPlayer largeCaster(GameTestHelper h, Vec3 eye, Vec3 shieldNormal) {
        var level = h.getLevel();
        var caster = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "large-caster"),
                ClientInformation.createDefault());
        caster.setPos(eye.subtract(0, caster.getEyeHeight(), 0));
        caster.setYRot((float) Math.toDegrees(Math.atan2(shieldNormal.x, -shieldNormal.z)));
        caster.setXRot(0);
        ZoltraakSpell.setVariantOverride(caster.getUUID(), "large");
        return caster;
    }

    @GameTest(template = "archive_test")
    public static void eggFacesPlacerDirection(GameTestHelper h) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        player.setYRot(127f);
        player.setXRot(64f);
        var egg = com.frieren.magic.registry.ModItems.DEFENSIVE_BARRIER_CASTER_SPAWN_EGG.get();
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, egg.getDefaultInstance());
        var pos = h.absolutePos(new net.minecraft.core.BlockPos(1, 0, 1));
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos),
                net.minecraft.core.Direction.UP, pos, false);
        egg.useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, hit));
        h.runAfterDelay(3, () -> {
            var mobs = h.getLevel().getEntitiesOfClass(com.frieren.magic.entity.SpellCasterDummyEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(2));
            h.assertTrue(mobs.size() == 1, "Missing caster");
            h.assertTrue(mobs.getFirst().getLookAngle().dot(Vec3.directionFromRotation(0, 127f)) > .999,
                    "Caster facing wrong direction");
            h.succeed();
        });
    }

    @GameTest(template = "archive_test")
    public static void hexCoverage(GameTestHelper h) {
        Vec3 n = new Vec3(.6, 0, .8), x = new Vec3(-.8, 0, .6), y = new Vec3(0, 1, 0);
        var full = new BarrierPlane(Vec3.ZERO, n, x, y, 1);
        var depleted = new BarrierPlane(Vec3.ZERO, n, x, y, .2f);
        int gaps = 0;
        for (var c : BarrierPlane.CELLS) {
            Vec3 point = x.scale(c.x()).add(y.scale(c.y()));
            Vec3 a = point.add(n.scale(4)).add(x);
            Vec3 b = point.subtract(n.scale(4)).subtract(x);
            var hit = full.intersect(a,b);
            h.assertTrue(hit != null && hit.distanceTo(point) < 1e-5, "Missed a visible facet");
            h.assertTrue(full.intersect(b,a) == null, "Blocked outgoing shot");
            if (depleted.intersect(a,b) == null) gaps++;
        }
        h.assertTrue(gaps == 0, "Unhit cells vanished at low mana");
        h.assertTrue(full.intersect(n.add(x.scale(3)), x.scale(3).subtract(n)) == null, "Invisible rim");
        h.assertTrue(full.intersect(x,x.scale(-1)) == null, "Parallel shot");
        var center = full.at(Vec3.ZERO);
        var broken = new BarrierPlane(Vec3.ZERO, n, x, y, 1, center.bit());
        Vec3 sharedEdge = y.scale(BarrierPlane.HEIGHT / 2);
        h.assertTrue(broken.intersect(n, n.scale(-1)) == null, "Broken facet still blocks");
        h.assertTrue(broken.intersect(sharedEdge.add(n), sharedEdge.subtract(n)) != null,
                "Broken facet hid the intact neighbor's edge");
        h.succeed();
    }

    @GameTest(template = "archive_test")
    public static void stopZoltraak(GameTestHelper h) {
        var shield = h.spawnWithNoFreeWill(ModEntities.DEFENSIVE_BARRIER_CASTER.get(), 1, 1, 1);
        // Trace in open air above the test structure’s enclosing blocks.
        shield.setPos(shield.position().add(0, 12, 0));
        shield.setYRot(0);
        shield.setYHeadRot(0);
        shield.setXRot(0);
        var plane = BarrierPlane.of(shield, 1);
        Vec3 n = plane.normal(), point = plane.center();
        var caster = h.spawnWithNoFreeWill(ModEntities.ZOLTRAAK_LARGE_CASTER.get(), 1, 1, 1);
        caster.setPos(shield.position().add(n.scale(6)));
        var eye = caster.getEyePosition();
        for (double offset : new double[]{1.45, 2.5}) {
            var path = ZoltraakSpell.beamPath(caster, eye, eye.subtract(n.scale(offset)), n.scale(-1), 8, 1, offset > 2);
            h.assertTrue(path.shield() != null && path.end().distanceTo(point) < .001, "Beam crossed shield " + path.end() + " block=" + path.block().getType() + " plane=" + plane);
            h.assertTrue(!path.shield().inFront(shield.position()), "Owner exposed");
        }
        Vec3 side = plane.right().scale(3);
        Vec3 a = eye.add(side), b = shield.getEyePosition().add(side);
        h.assertTrue(BarrierPlane.first(h.getLevel(), caster, a, b, 1) == null, "Narrow shot hit empty air");
        var graze = BarrierPlane.first(h.getLevel(), caster, a, b, 1, 1.5);
        h.assertTrue(graze != null && graze.axisPoint().distanceTo(point.add(side)) < .001
                && graze.point().distanceTo(point) < 2.8, "Wide shot missed the visible edge or bent its axis");
        Vec3 grazeOffset = graze.point().subtract(point);
        h.assertTrue(graze.cell().contains(grazeOffset.dot(plane.right()), grazeOffset.dot(plane.up())),
                "Wide shot reported the wrong facet");
        for (boolean rapid : new boolean[]{true, false}) {
            var bolt = new ZoltraakProjectileEntity(ModEntities.ZOLTRAAK_PROJECTILE.get(), h.getLevel());
            bolt.setOwner(caster);
            bolt.setRapid(rapid);
            bolt.setPos(point.add(n.scale(1.7)));
            bolt.setDeltaMovement(n.scale(-5));
            bolt.tick();
            h.assertTrue(bolt.isRemoved() && bolt.position().distanceTo(point) < .001, "Fast bolt crossed shield");
        }
        h.assertTrue(shield.getBarrierIntegrity() < 1, "No mana spent");
        shield.consumeBarrierMana(3400);
        var centerHit = BarrierPlane.first(h.getLevel(), caster, eye, shield.getEyePosition(), 1);
        com.frieren.magic.spell.DefensiveBarrierSpell.absorb(h.getLevel(), centerHit, "zoltraak_single", 10);
        h.assertTrue(BarrierPlane.of(shield, 1).at(point) != null, "Facet broke prematurely");
        com.frieren.magic.spell.DefensiveBarrierSpell.absorb(h.getLevel(), centerHit, "zoltraak_single", 10);
        h.assertTrue(BarrierPlane.first(h.getLevel(), caster, eye, shield.getEyePosition(), 1) == null,
                "Adjacent cells sealed the hole");
        h.assertTrue(BarrierPlane.first(h.getLevel(), caster, eye, shield.getEyePosition(), 1, 3.2) != null,
                "One missing cell released the whole beam");
        Vec3 neighbor = plane.up().scale(BarrierPlane.HEIGHT);
        h.assertTrue(BarrierPlane.first(h.getLevel(), caster, eye.add(neighbor), shield.getEyePosition().add(neighbor), 1) != null,
                "Neighbor lost collision");
        shield.shatterBarrierFor(20);
        h.assertTrue(BarrierPlane.first(h.getLevel(), caster, eye, shield.getEyePosition(), 1) == null, "Broken shield blocks");
        h.succeed();
    }
}
