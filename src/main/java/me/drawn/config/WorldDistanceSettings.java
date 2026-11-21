package me.drawn.config;

import org.jetbrains.annotations.Nullable;

public record WorldDistanceSettings(@Nullable Integer viewDistance, @Nullable Integer simulationDistance) {

    public static final WorldDistanceSettings EMPTY = new WorldDistanceSettings(null, null);

    public boolean isEmpty() {
        return viewDistance == null && simulationDistance == null;
    }

    public WorldDistanceSettings mergeOverlay(@Nullable WorldDistanceSettings overlay) {
        if (overlay == null || overlay.isEmpty()) {
            return this;
        }
        Integer view = overlay.viewDistance != null ? overlay.viewDistance : viewDistance;
        Integer sim = overlay.simulationDistance != null ? overlay.simulationDistance : simulationDistance;
        return new WorldDistanceSettings(view, sim);
    }

    public WorldDistanceSettings withoutView() {
        return new WorldDistanceSettings(null, simulationDistance);
    }

    public WorldDistanceSettings withoutSimulation() {
        return new WorldDistanceSettings(viewDistance, null);
    }

    public WorldDistanceSettings withView(@Nullable Integer view) {
        return new WorldDistanceSettings(view, simulationDistance);
    }

    public WorldDistanceSettings withSimulation(@Nullable Integer simulation) {
        return new WorldDistanceSettings(viewDistance, simulation);
    }
}