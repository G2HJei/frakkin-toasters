package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.ally.AllyInPlay;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import java.util.List;
import java.util.Optional;

public interface AlliesView {

    List<AllyInPlay> inPlay();

    Optional<AllyInPlay> ally(AllyCard card);

    List<AllyInPlay> at(Location location);
}
