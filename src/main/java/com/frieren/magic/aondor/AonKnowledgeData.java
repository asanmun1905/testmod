package com.frieren.magic.aondor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Datos persistentes de Aones conocidos y niveles de maestría (0..5) por jugador (Fase E y F).
 */
public class AonKnowledgeData {

    public static final int MAX_MASTERY = 5;

    private final Set<String> learnedAons = new HashSet<>();
    private boolean allUnlocked;
    private final Map<String, Integer> masteryLevels = new HashMap<>();
    private final Map<String, Integer> masteryDraws = new HashMap<>();

    public static final Codec<AonKnowledgeData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.STRING.listOf().fieldOf("learned_aons").forGetter(d -> new ArrayList<>(d.learnedAons)),
                    Codec.BOOL.fieldOf("all_unlocked").forGetter(AonKnowledgeData::isAllUnlocked),
                    Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("mastery_levels", Map.of())
                            .forGetter(d -> new HashMap<>(d.masteryLevels)),
                    Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("mastery_draws", Map.of())
                            .forGetter(d -> new HashMap<>(d.masteryDraws))
            ).apply(instance, AonKnowledgeData::new)
    );

    public AonKnowledgeData() {
        this(List.of(), false, Map.of(), Map.of());
    }

    public AonKnowledgeData(List<String> learned, boolean allUnlocked,
                            Map<String, Integer> levels, Map<String, Integer> draws) {
        if (learned != null) this.learnedAons.addAll(learned);
        this.allUnlocked = allUnlocked;
        if (levels != null) this.masteryLevels.putAll(levels);
        if (draws != null) this.masteryDraws.putAll(draws);
    }

    public static int drawsRequiredForLevel(int level) {
        if (level <= 0) return 0;
        return level * (level + 1) / 2; // 1, 3, 6, 10, 15
    }

    public boolean isAllUnlocked() {
        return allUnlocked;
    }

    public void setAllUnlocked(boolean allUnlocked) {
        this.allUnlocked = allUnlocked;
    }

    public Set<String> getLearnedAons() {
        return Collections.unmodifiableSet(learnedAons);
    }

    public Map<String, Integer> getMasteryLevels() {
        return Collections.unmodifiableMap(masteryLevels);
    }

    public int getMasteryLevel(String id) {
        if (id == null) return 0;
        return Math.max(0, Math.min(MAX_MASTERY, masteryLevels.getOrDefault(id, 0)));
    }

    public int getMasteryDraws(String id) {
        if (id == null) return 0;
        return Math.max(0, masteryDraws.getOrDefault(id, 0));
    }

    public void setMasteryLevel(String id, int level) {
        if (id == null) return;
        int clamped = Math.max(0, Math.min(MAX_MASTERY, level));
        if (clamped == 0) {
            masteryLevels.remove(id);
            masteryDraws.remove(id);
        } else {
            masteryLevels.put(id, clamped);
            masteryDraws.put(id, drawsRequiredForLevel(clamped));
        }
    }

    public void setAllMastery(int level) {
        AonTemplateRegistry.ensureLoaded();
        for (AonTemplate tpl : AonTemplateRegistry.getAll()) {
            setMasteryLevel(tpl.id(), level);
        }
    }

    /**
     * Registra un trazado manual exitoso. Devuelve el nuevo nivel si subió, o -1 si no cambió.
     */
    public int recordManualDraw(String id) {
        if (id == null) return -1;
        int prevLvl = getMasteryLevel(id);
        int draws = getMasteryDraws(id) + 1;
        masteryDraws.put(id, draws);
        int newLvl = prevLvl;
        for (int lvl = prevLvl + 1; lvl <= MAX_MASTERY; lvl++) {
            if (draws >= drawsRequiredForLevel(lvl)) {
                newLvl = lvl;
            }
        }
        if (newLvl > prevLvl) {
            masteryLevels.put(id, newLvl);
            return newLvl;
        }
        return -1;
    }

    public boolean hasLearned(AonTemplate tpl) {
        if (tpl == null) return false;
        if (allUnlocked || !tpl.requiresLearned()) return true;
        return learnedAons.contains(tpl.id());
    }

    public boolean learn(String id) {
        return learnedAons.add(id);
    }

    public boolean forget(String id) {
        return learnedAons.remove(id);
    }

    public void clearAll() {
        learnedAons.clear();
        allUnlocked = false;
    }
}
