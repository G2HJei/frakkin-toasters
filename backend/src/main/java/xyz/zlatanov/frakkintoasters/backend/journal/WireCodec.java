package xyz.zlatanov.frakkintoasters.backend.journal;

import lombok.val;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.InterimProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;

import java.util.List;

public final class WireCodec {

    private final ValueCodec codec = new ValueCodec(TypeRegistry.wire());

    public ValueCodec values() {
        return codec;
    }

    public JsonNode game(GameProjection game) {
        return codec.write(game, GameProjection.class);
    }

    public JsonNode update(LiveUpdateProjection update) {
        return codec.write(update, LiveUpdateProjection.class);
    }

    public ArrayNode interim(List<InterimProjection> interim) {
        val games = JsonNodeFactory.instance.arrayNode();
        interim.forEach(game -> games.add(codec.write(game, InterimProjection.class)));
        return games;
    }

    public JsonNode report(GameReport report) {
        return codec.write(report, GameReport.class);
    }
}
