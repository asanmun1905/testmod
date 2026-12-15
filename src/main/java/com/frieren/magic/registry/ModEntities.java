package com.frieren.magic.registry;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.entity.ClothesDissolvingPotionEntity;
import com.frieren.magic.entity.ManaWrenEntity;
import com.frieren.magic.entity.MimicEntity;
import com.frieren.magic.entity.SpellCasterDummyEntity;
import com.frieren.magic.entity.VollzanbelProjectileEntity;
import com.frieren.magic.entity.ZoltraakProjectileEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, FrierenMagic.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<ZoltraakProjectileEntity>> ZOLTRAAK_PROJECTILE =
            ENTITIES.register("zoltraak_projectile", () ->
                    EntityType.Builder.<ZoltraakProjectileEntity>of(ZoltraakProjectileEntity::new, MobCategory.MISC)
                            .sized(0.35f, 0.35f)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build("zoltraak_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<VollzanbelProjectileEntity>> VOLLZANBEL_PROJECTILE =
            ENTITIES.register("vollzanbel_projectile", () ->
                    EntityType.Builder.<VollzanbelProjectileEntity>of(VollzanbelProjectileEntity::new, MobCategory.MISC)
                            .sized(0.45f, 0.45f)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build("vollzanbel_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<ClothesDissolvingPotionEntity>> CLOTHES_DISSOLVING_POTION_PROJECTILE =
            ENTITIES.register("clothes_dissolving_potion_projectile", () ->
                    EntityType.Builder.<ClothesDissolvingPotionEntity>of(ClothesDissolvingPotionEntity::new, MobCategory.MISC)
                            .sized(0.25f, 0.25f)
                            .clientTrackingRange(64)
                            .updateInterval(10)
                            .build("clothes_dissolving_potion_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<ManaWrenEntity>> MANA_WREN =
            ENTITIES.register("mana_wren", () ->
                    EntityType.Builder.of(ManaWrenEntity::new, MobCategory.CREATURE)
                            .sized(0.45f, 0.65f)
                            .clientTrackingRange(8)
                            .build("frieren_magic:mana_wren"));

    public static final DeferredHolder<EntityType<?>, EntityType<MimicEntity>> MIMIC =
            ENTITIES.register("mimic", () ->
                    EntityType.Builder.<MimicEntity>of(MimicEntity::new, MobCategory.MONSTER)
                            .sized(0.9f, 0.9f)
                            .clientTrackingRange(32)
                            .updateInterval(3)
                            .build("mimic"));

    public static final DeferredHolder<EntityType<?>, EntityType<MimicEntity>> ARCHIVE_MIMIC =
            ENTITIES.register("archive_mimic", () ->
                    EntityType.Builder.<MimicEntity>of(MimicEntity::new, MobCategory.MONSTER)
                            .sized(0.9f, 0.9f)
                            .clientTrackingRange(32)
                            .updateInterval(3)
                            .build("archive_mimic"));

    public static final DeferredHolder<EntityType<?>, EntityType<SpellCasterDummyEntity>> ZOLTRAAK_SINGLE_CASTER =
            registerDummyCaster("zoltraak_single_caster");

    public static final DeferredHolder<EntityType<?>, EntityType<SpellCasterDummyEntity>> ZOLTRAAK_RAPID_CASTER =
            registerDummyCaster("zoltraak_rapid_caster");

    public static final DeferredHolder<EntityType<?>, EntityType<SpellCasterDummyEntity>> ZOLTRAAK_LARGE_CASTER =
            registerDummyCaster("zoltraak_large_caster");

    public static final DeferredHolder<EntityType<?>, EntityType<SpellCasterDummyEntity>> VOLLZANBEL_CASTER =
            registerDummyCaster("vollzanbel_caster");

    public static final DeferredHolder<EntityType<?>, EntityType<SpellCasterDummyEntity>> DEFENSIVE_BARRIER_CASTER =
            registerDummyCaster("defensive_barrier_caster");

    public static final DeferredHolder<EntityType<?>, EntityType<SpellCasterDummyEntity>> PERMANENT_BARRIER_CASTER =
            registerDummyCaster("permanent_barrier_caster");

    private static DeferredHolder<EntityType<?>, EntityType<SpellCasterDummyEntity>> registerDummyCaster(String name) {
        return ENTITIES.register(name, () ->
                EntityType.Builder.<SpellCasterDummyEntity>of(SpellCasterDummyEntity::new, MobCategory.MISC)
                        .sized(0.6f, 1.8f)
                        .clientTrackingRange(64)
                        .updateInterval(2)
                        .build(name));
    }
}
