package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.card.MissionCard;

public record PutMissionCardOnTopEvent(MissionCard card) implements SandboxEvent {
}
