package com.frieren.magic.registry;

import com.frieren.magic.spell.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class ModSpells {
    private static final Map<String, Spell> SPELLS = new HashMap<>();

    // Magia de Combate Canónica de Frieren
    public static final Spell ZOLTRAAK = register(new ZoltraakSpell());
    public static final Spell JUDRADJIM = register(new JudradjimSpell());
    public static final Spell VOLLZANBEL = register(new VollzanbelSpell());
    public static final Spell REELSEIDEN = register(new ReelseidenSpell());
    public static final Spell DEFENSIVE_BARRIER = register(new DefensiveBarrierSpell());
    public static final Spell FLIGHT = register(new FlightSpell());
    public static final Spell JILWER = register(new JilwerSpell());
    public static final Spell WALDGOSE = register(new WaldgoseSpell());
    public static final Spell BARGLAND = register(new BarglandSpell());
    public static final Spell SORGANEIL = register(new SorganeilSpell());

    // Magia Folclórica y Percepción Sensorial
    public static final Spell TEXTILE_CLEANSING = register(new TextileCleansingSpell());
    public static final Spell FLOWER_BED = register(new FlowerBedSpell());
    public static final Spell RUST_CLEAN = register(new RustCleanSpell());
    public static final Spell SEE_THROUGH = register(new SeeThroughSpell());
    public static final Spell LOST_ACCESSORIES = register(new LostAccessoriesSpell());
    public static final Spell STAFF_REPAIR = register(new StaffRepairSpell());

    // Magia Canónica Avanzada - Nuevos Hechizos
    public static final Spell BRONZE_CLEANSING = register(new BronzeCleansingSpell());
    public static final Spell MIMIC_DETECTION = register(new MimicDetectionSpell());
    public static final Spell HIMMELSNACHT = register(new HimmelsnachtSpell());
    public static final Spell GOLDENHERZ = register(new GoldenherzSpell());
    public static final Spell BLACK_HOLE = register(new BlackHoleSpell());
    public static final Spell CATASTRAVIA = register(new CatastraviaSpell());
    public static final Spell DAOSDORG = register(new DaosdorgSpell());
    public static final Spell NEPHTEAR = register(new NephtearSpell());
    public static final Spell MEDROZOBALT = register(new MedrozobaltSpell());
    public static final Spell DOOM = register(new DoomSpell());

    public static Spell register(Spell spell) {
        SPELLS.put(spell.getId(), spell);
        return spell;
    }

    public static Optional<Spell> getSpell(String id) {
        return Optional.ofNullable(SPELLS.get(id));
    }

    public static Map<String, Spell> getAllSpells() {
        return Collections.unmodifiableMap(SPELLS);
    }
}
