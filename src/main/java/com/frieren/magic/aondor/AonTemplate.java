package com.frieren.magic.aondor;

import java.util.List;

/**
 * Plantilla data-driven de un Aon cargada desde JSON.
 */
public record AonTemplate(
        String id,
        String gloss,
        List<List<AonStroke.Pt>> strokes,
        float chasmU0,
        float chasmV0,
        float chasmU1,
        float chasmV1,
        ActivationMode activationMode,
        String effect,
        String sizeTo,
        String rotationTo,
        float manaCost,
        boolean requiresLearned,
        List<AonStroke.Pt> normalizedCloud,
        float[] distGrid,
        float gridNorm
) {
    public enum ActivationMode {
        AUTO,
        TOCAR_CENTRO
    }
}
