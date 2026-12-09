package com.frieren.magic.aondor;

import java.util.HashMap;
import java.util.Map;

/**
 * Base de lore, significado y descripción de efecto para los Aones del Códice de AonDor (Fase H).
 */
public final class AonLoreRegistry {

    public record AonEntryInfo(String effectDesc, String loreDesc, String modSynergy) {}

    private static final Map<String, AonEntryInfo> ENTRIES = new HashMap<>();

    static {
        ENTRIES.put("aon", new AonEntryInfo(
                "Pulso de Dor puro: repele enemigos y destruye proyectiles en el área.",
                "El Primer Aon, raíz de la ciudad de Elantris y de todos los demás Aones. Representa la presencia misma del Dor en Opelon.",
                "Como modificador (+Mod): +50% potencia y +35% radio."
        ));
        ENTRIES.put("ehe", new AonEntryInfo(
                "Proyecta una columna de fuego continua. Su tamaño regula el diámetro y su rotación inclina el chorro.",
                "Uno de los Aones elementales más antiguos, usado en Elantris para forjar, iluminar y defender las murallas.",
                "Como modificador (+Mod): imbuye fuego a los enemigos alcanzados."
        ));
        ENTRIES.put("daa", new AonEntryInfo(
                "Dispara una ráfaga de luz explosiva hacia adelante con gran empuje y daño mágico.",
                "Aon de poder ofensivo directo. Los elantrinos lo trazaban en el aire para repeler asaltos durante la era dorada de Arelon.",
                "Como modificador (+Mod): +15% de resonancia."
        ));
        ENTRIES.put("edo", new AonEntryInfo(
                "Erige una barrera luminosa sólida temporal que bloquea ataques y proyectiles.",
                "Aon de salvaguarda y amparo, base de los escudos y sellos protectores de la nobleza elantrina.",
                "Como modificador (+Mod): otorga Resistencia y Absorción breve al lanzador."
        ));
        ENTRIES.put("ashe", new AonEntryInfo(
                "Crea una esfera de luz fría que ilumina sin quemar ni dañar.",
                "El Aon más cotidiano de Elantris: iluminaba bibliotecas y salones sin humo ni calor excesivo.",
                "Como modificador (+Mod): marca con Glowing a los enemigos cercanos."
        ));
        ENTRIES.put("tia", new AonEntryInfo(
                "Teletransporta al lanzador en la dirección del plano hasta el alcance seguro configurado.",
                "Aon de desplazamiento espacial. Exige precisión extrema en la Línea del Abismo, pues un trazo errado puede desviar el destino.",
                "Como modificador (+Mod): +15% de resonancia."
        ));
        ENTRIES.put("ien", new AonEntryInfo(
                "Cura al lanzador y aliados cercanos en el área del plano.",
                "Aon de sabiduría y sanación. En manos de un elantrino instruido, repara heridas y alivia el cansancio.",
                "Como modificador (+Mod): añade curación y limpia efectos negativos."
        ));
        ENTRIES.put("rao", new AonEntryInfo(
                "Desata una oleada de espíritu que otorga Fuerza y Absorción al lanzador.",
                "Aon fundamental de espíritu y esencia; fue clave para restaurar el flujo del Dor en Elantris al completar la ciudad.",
                "Como modificador (+Mod): +50% potencia y +35% escala/radio."
        ));
        ENTRIES.put("omi", new AonEntryInfo(
                "Calma a las criaturas hostiles cercanas y regenera a aliados y animales.",
                "Aon del afecto y la armonía, utilizado en ceremonias y sanación emocional.",
                "Como modificador (+Mod): +15% de resonancia."
        ));
        ENTRIES.put("dii", new AonEntryInfo(
                "Acelera el crecimiento de cultivos, brotes y flora en un radio proporcional al tamaño.",
                "Aon de la madera y la vida vegetal, muy apreciado en los jardines colgantes de Arelon.",
                "Como modificador (+Mod): otorga Regeneración II breve."
        ));
        ENTRIES.put("shao", new AonEntryInfo(
                "Otorga invisibilidad y velocidad temporal al lanzador entre destellos ilusorios.",
                "Aon de transformación y espejismo, usado para ocultarse o cambiar de apariencia.",
                "Como modificador (+Mod): concede invisibilidad y velocidad al activar."
        ));
        ENTRIES.put("mea", new AonEntryInfo(
                "Purifica venenos, marchitamiento y debilidad, y sana a los aliados cercanos.",
                "Aon de la misericordia y del corazón compasivo.",
                "Como modificador (+Mod): añade curación y purificación."
        ));
        ENTRIES.put("ene", new AonEntryInfo(
                "Concede Celeridad, Velocidad y Salto mejorado al lanzador.",
                "Aon del ingenio y la oportunidad precisa en combate.",
                "Como modificador (+Mod): otorga Celeridad, Velocidad y Salto."
        ));
        ENTRIES.put("rii", new AonEntryInfo(
                "Detecta y cuantifica las menas minerales cercanas alrededor del plano.",
                "Aon de la riqueza y el metal; ayudaba a los artesanos a localizar vetas bajo las colinas de Opelon.",
                "Como modificador (+Mod): +15% de resonancia."
        ));
        ENTRIES.put("eno", new AonEntryInfo(
                "Extingue llamas, hidrata cultivos y empuja enemigos con una oleada acuática.",
                "Aon elemental del agua, esencial para abastecer fuentes y apagar incendios.",
                "Como modificador (+Mod): apaga fuego y ralentiza enemigos."
        ));
        ENTRIES.put("aan", new AonEntryInfo(
                "Emite un aura dorada de visión nocturna y claridad sobre el lanzador.",
                "Aon de la verdad y la sinceridad; su intrincada geometría simétrica refleja la pureza de intención.",
                "Como modificador (+Mod): +15% de resonancia."
        ));
    }

    private AonLoreRegistry() {}

    public static AonEntryInfo get(AonTemplate tpl) {
        if (tpl == null) {
            return new AonEntryInfo("Sin efecto.", "Sin registros.", "Ninguna.");
        }
        AonEntryInfo found = ENTRIES.get(tpl.id());
        if (found != null) return found;

        String eff = switch (tpl.effect()) {
            case "fire_column" -> "Columna de fuego direccional.";
            case "light_burst" -> "Ráfaga de luz explosiva.";
            case "light_wall" -> "Muro protector luminoso.";
            case "cool_light" -> "Luz fría sin calor.";
            case "teleport" -> "Teletransporte direccional.";
            case "heal" -> "Sanación de área.";
            default -> "Emite un aura menor de Dor (Visión Nocturna y destello armónico).";
        };
        String lore = "Aon clásico del alfabeto elantrino cuyo significado está ligado a \"" + tpl.gloss()
                + "\". Trazado con la Línea del Abismo, canaliza la energía del Dor según su forma e intención.";
        return new AonEntryInfo(eff, lore, "Como modificador (+Mod): +15% de resonancia.");
    }
}
