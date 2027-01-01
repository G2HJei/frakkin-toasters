package xyz.zlatanov.frakkintoasters.backend.wire;

import lombok.val;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import xyz.zlatanov.frakkintoasters.bot.talk.Bracket;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.CanPass;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Claim;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Denial;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.GiveOrder;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Offer;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.OrderRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Playing;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Promise;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Question;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Question.About;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Refusal;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Refusal.Asked;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.RollRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Suspect;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText.Template;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Arrays;

/**
 * The lines the bots say and understand in the chat, for the helper that writes them there: the bots read their text
 * back, so it lives in core alone ({@link LineText}), and the frontend's test checks its own against the samples.
 */
final class TalkSchema {

    private TalkSchema() {
    }

    static ObjectNode json() {
        val talk = JsonNodeFactory.instance.objectNode();
        val templates = talk.putObject("templates");
        Arrays.stream(Template.values()).forEach(template -> templates.put(template.name(), template.text()));
        // the least strength of each kind of card a pledge counts
        val brackets = talk.putObject("brackets");
        Arrays.stream(Bracket.values()).forEach(bracket -> brackets.put(bracket.name(), bracket.least()));
        val cards = talk.putObject("cards");
        LineText.CARDS.forEach(card -> cards.put(card.name(), LineText.name(card)));
        // those of them a solo may ask for
        val soloCards = talk.putArray("soloCards");
        LineText.CARDS.stream().filter(SkillCardType::playableBeforeSkillCheck).forEach(card -> soloCards.add(card.name()));
        val locations = talk.putObject("locations");
        LineText.LOCATIONS.forEach(location -> locations.put(location.name(), LineText.name(location)));
        val characters = talk.putObject("characters");
        Arrays.stream(Character.values()).forEach(character -> characters.put(character.name(), LineText.name(character)));
        val samples = talk.putArray("samples");
        Arrays.stream(Template.values()).forEach(template -> {
            val line = sample(template);
            named(line, samples.addObject().put("template", template.name())).put("text", LineText.write(line));
        });
        return talk;
    }

    private static Line sample(Template template) {
        return switch (template) {
            case PLEDGE -> new Pledge(1, 0, 2);
            case PLAYING -> new Playing(new Pledge(0, 2, 1));
            case SOLO -> new Solo(null);
            case SOLO_WITH -> new Solo(SkillCardType.GUTS_AND_INITIATIVE);
            case OFFER -> new Offer(SkillCardType.STRATEGIC_PLANNING);
            case SAVE_CANT_PASS -> new Save(Save.Reason.CANT_PASS);
            case SAVE_COSTS_LITTLE -> new Save(Save.Reason.COSTS_LITTLE);
            case ORDER -> new OrderRequest(null);
            case ORDER_ESCORT -> new OrderRequest(new Promise(Promise.Kind.ESCORT));
            case ORDER_ATTACK -> new OrderRequest(new Promise(Promise.Kind.ATTACK));
            case ORDER_PLAY_CARD -> new OrderRequest(new Promise(Promise.Kind.PLAY_CARD));
            case ORDER_USE_LOCATION -> new OrderRequest(new Promise(Promise.Kind.USE_LOCATION, Location.PRESIDENTS_OFFICE));
            case ORDER_LEAVE_SICKBAY -> new OrderRequest(new Promise(Promise.Kind.LEAVE_SICKBAY));
            case ORDER_LEAVE_MEDICAL_CENTER -> new OrderRequest(new Promise(Promise.Kind.LEAVE_MEDICAL_CENTER));
            case ROLL -> new RollRequest();
            case CYLON -> new Claim(Character.KARA_STARBUCK_THRACE, true);
            case HUMAN -> new Claim(Character.SAUL_TIGH, false);
            case DENIAL -> new Denial();
            case ASK_ADD -> new Question(About.ADD, null);
            case ASK_ADD_TO -> new Question(About.ADD, Character.LAURA_ROSLIN);
            case ASK_SAVE -> new Question(About.SAVE, null);
            case ASK_SAVE_TO -> new Question(About.SAVE, Character.LAURA_ROSLIN);
            case ASK_SUSPECT -> new Question(About.SUSPECT, null);
            case ASK_SUSPECT_TO -> new Question(About.SUSPECT, Character.LAURA_ROSLIN);
            case ASK_PLAY -> new Question(About.PLAY, SkillCardType.JURY_RIGGED, null);
            case ASK_PLAY_TO -> new Question(About.PLAY, SkillCardType.JURY_RIGGED, Character.LAURA_ROSLIN);
            case CAN_PASS -> new CanPass();
            case SUSPECT -> new Suspect(Character.SAUL_TIGH);
            case SUSPECT_NOBODY -> new Suspect(null);
            case GIVE_ORDER -> new GiveOrder(Character.SAUL_TIGH);
            case WONT_ADD -> new Refusal(Asked.ADD);
            case WONT_PLAY -> new Refusal(Asked.PLAY, SkillCardType.JURY_RIGGED);
            case WONT_GIVE_ORDER -> new Refusal(Asked.ORDER);
        };
    }

    // what the line puts in its template's placeholders
    private static ObjectNode named(Line line, ObjectNode sample) {
        return switch (line) {
            case Pledge(var high, var mid, var low) -> sample.put("high", high).put("mid", mid).put("low", low);
            case Playing(var cards) -> named(cards, sample);
            case Solo(var card) when card != null -> sample.put("card", card.name());
            case Offer(var card) -> sample.put("card", card.name());
            case OrderRequest(var promise) when promise != null && promise.location() != null ->
                    sample.put("location", promise.location().name());
            case Claim(var character, var ignored) -> sample.put("character", character.name());
            case Solo ignored -> sample;
            case Save ignored -> sample;
            case OrderRequest ignored -> sample;
            case RollRequest ignored -> sample;
            case Denial ignored -> sample;
            case Question(var ignored, var card, var to) -> {
                if (to != null) {
                    sample.put("character", to.name());
                }
                yield card == null ? sample : sample.put("card", card.name());
            }
            case Suspect(var character) when character != null -> sample.put("character", character.name());
            case Suspect ignored -> sample;
            case GiveOrder(var character) -> sample.put("character", character.name());
            case Refusal(var ignored, var card) when card != null -> sample.put("card", card.name());
            case Refusal ignored -> sample;
            case CanPass ignored -> sample;
        };
    }
}
