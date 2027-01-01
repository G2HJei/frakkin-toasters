package xyz.zlatanov.frakkintoasters.bot.talk;

import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.val;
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
import xyz.zlatanov.frakkintoasters.bot.talk.Line.RollRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Suspect;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The wording of the lines, for writing them into the chat and reading them back (agents/bots.md, "Talk"). A whole
 * sentence has to be a line: reading is strict about what it means, so a negation, a statement with a question mark or a
 * quotation is none, and lenient about its form: case, punctuation, "medium", number words, a character by one of his
 * names, a question by any of its usual words ({@link #QUESTIONS}).
 */
public final class LineText {

    /**
     * Each line's words, with a {@code {placeholder}} for each thing it names.
     */
    @Getter
    @Accessors(fluent = true)
    public enum Template {
        PLEDGE("I'll add {cards}"),
        PLAYING("I'm playing {cards}"),
        SOLO("I can solo pass this"),
        SOLO_WITH("I can solo pass this if somebody plays {card}"),
        OFFER("I'll play {card}"),
        SAVE_CANT_PASS("Let's save our cards: we can't pass this"),
        SAVE_COSTS_LITTLE("Let's save our cards: failing this costs little"),
        ORDER("Give me an Executive Order"),
        ORDER_ESCORT("Give me an Executive Order: I'll escort the civilian ships"),
        ORDER_ATTACK("Give me an Executive Order: I'll attack the Cylon ships"),
        ORDER_PLAY_CARD("Give me an Executive Order: I'll play a card"),
        ORDER_USE_LOCATION("Give me an Executive Order: I'll use {location}"),
        ORDER_LEAVE_SICKBAY("Give me an Executive Order: I'll leave Sickbay"),
        ORDER_LEAVE_MEDICAL_CENTER("Give me an Executive Order: I'll leave the Medical Center"),
        ROLL("Can somebody play Strategic Planning on my roll?"),
        CYLON("{character} is a Cylon"),
        HUMAN("{character} is human"),
        DENIAL("I'm human"),
        ASK_ADD("Can anyone add more?"),
        ASK_ADD_TO("{character}, can you add more?"),
        ASK_SAVE("Should we save our cards?"),
        ASK_SAVE_TO("{character}, should we save our cards?"),
        ASK_SUSPECT("Who do you suspect?"),
        ASK_SUSPECT_TO("{character}, who do you suspect?"),
        ASK_PLAY("Can somebody play {card}?"),
        ASK_PLAY_TO("{character}, can you play {card}?"),
        CAN_PASS("We can pass this"),
        SUSPECT("I suspect {character}"),
        SUSPECT_NOBODY("I suspect nobody"),
        GIVE_ORDER("I'll give {character} an Executive Order"),
        WONT_ADD("I won't add more"),
        WONT_PLAY("I won't play {card}"),
        WONT_GIVE_ORDER("I won't give an Executive Order");

        private final String  text;
        // the text as plain() leaves it, the placeholder a group
        private final Pattern pattern;

        Template(String text) {
            this.text = text;
            this.pattern = Pattern.compile(plain(text).replaceAll("\\{\\w+}", "(.+)"));
        }

        private String filled(String... values) {
            return Arrays.stream(values).reduce(text,
                    (filled, value) -> filled.replaceFirst("\\{\\w+}", Matcher.quoteReplacement(value)));
        }

        // a question is read by all its forms (QUESTIONS), and "Strategic Planning" on a roll is asked for as it stands
        private boolean question() {
            return text.endsWith("?") && this != ROLL;
        }
    }

    /**
     * The cards somebody may ask for: those played before a check, and "Strategic Planning".
     */
    public static final List<SkillCardType> CARDS = Arrays.stream(SkillCardType.values())
            .filter(card -> card.playableBeforeSkillCheck() || card == SkillCardType.STRATEGIC_PLANNING)
            .toList();

    /**
     * The locations a promise may name: those a human goes to for their action.
     */
    public static final List<Location> LOCATIONS = Arrays.stream(Location.values())
            .filter(location -> !location.isSpaceLocation() && !location.isCylonLocation()
                    && !location.isHazardousLocation())
            .toList();

    // the names their constants get wrong
    private static final Map<Character, String>     CHARACTER_NAMES = Map.ofEntries(
            Map.entry(Character.ANASTASIA_DEE_DUALLA, "Anastasia \"Dee\" Dualla"),
            Map.entry(Character.BRENDAN_HOTDOG_COSTANZA, "Brendan \"Hot Dog\" Costanza"),
            Map.entry(Character.CALLANDRA_CALLY_TYROL, "Callandra \"Cally\" Tyrol"),
            Map.entry(Character.DANNA_BIERS, "D'Anna Biers"),
            Map.entry(Character.GAIUS_BALTAR_ALT, "Gaius Baltar"),
            Map.entry(Character.KARA_STARBUCK_THRACE, "Kara \"Starbuck\" Thrace"),
            Map.entry(Character.KARL_HELO_AGATHON, "Karl \"Helo\" Agathon"),
            Map.entry(Character.KARL_HELO_AGATHON_ALT, "Karl \"Helo\" Agathon"),
            Map.entry(Character.LEE_APOLLO_ADAMA, "Lee \"Apollo\" Adama"),
            Map.entry(Character.LOUANNE_KAT_KATRAINE, "Louanne \"Kat\" Katraine"),
            Map.entry(Character.SHARON_ATHENA_AGATHON, "Sharon \"Athena\" Agathon"),
            Map.entry(Character.SHARON_BOOMER_VALERII, "Sharon \"Boomer\" Valerii"),
            Map.entry(Character.SHERMAN_DOC_COTTLE, "Sherman \"Doc\" Cottle"),
            Map.entry(Character.SIMON_ONEIL, "Simon O'Neil"),
            Map.entry(Character.TOM_ZAREK_ALT, "Tom Zarek"));
    // The usual words of the questions as plain() leaves them, "somebody" for "anyone"; {card} for one of the CARDS.
    private static final Map<About, List<String>>   QUESTIONS       = Map.of(
            About.ADD, List.of(
                    "(?:can|could|will) (?:you|somebody) add(?: (?:more|something|anything|any|some|a|cards?))*",
                    "(?:who|what|how much|how many cards) (?:can|could|will)(?: you| somebody)? add(?: (?:more|something|cards))*",
                    "(?:can|could) (?:you|somebody) help(?: us| me)?"),
            About.SAVE, List.of(
                    "(?:should|shall|do) we save(?: our| the)? cards",
                    "should we save(?: them)?",
                    "(?:can|could|do|should) we pass this(?: check| one)?"),
            About.SUSPECT, List.of(
                    "whom? do you suspect",
                    "whom? (?:do you think )?(?:is|are) (?:a |the )?cylons?",
                    "whos (?:a|the) cylon"),
            About.PLAY, List.of(
                    "(?:can|could|will) (?:you|somebody) play {card}",
                    "who (?:can|could|will) play {card}",
                    "who has {card}",
                    "(?:do|does) (?:you|somebody) have {card}"));
    private static final List<String>               ORDER_QUESTIONS = List.of(
            "(?:can|could|will) you give me an executive order",
            "(?:can|could|may) i (?:have|get) an executive order");
    private static final Map<Location, String>      LOCATION_NAMES  = Map.of(
            Location.ADMIRALS_QUARTERS, "Admiral's Quarters",
            Location.PRESIDENTS_OFFICE, "President's Office",
            Location.CAPTAINS_CABIN, "Captain's Cabin",
            Location.BREEDERS_CANYON, "Breeder's Canyon");
    private static final Set<String>                SMALL_WORDS     = Set.of("of", "the", "a", "an", "and", "or", "to",
            "in", "on", "at", "for", "with", "from", "by");
    private static final Set<String>                ACRONYMS        = Set.of("ftl", "cic", "hq");

    private static final List<String>               NUMBERS         = List.of("zero", "one", "two", "three", "four",
            "five", "six", "seven", "eight", "nine", "ten");
    // other words for the ones of the lines
    private static final Map<String, String>        SYNONYMS        = Map.ofEntries(
            Map.entry("i will", "ill"),
            Map.entry("i can add", "ill add"),
            Map.entry("i can play", "ill play"),
            Map.entry("i am", "im"),
            Map.entry("im adding", "im playing"),
            Map.entry("i am adding", "im playing"),
            Map.entry("can not", "cant"),
            Map.entry("cannot", "cant"),
            Map.entry("let us", "lets"),
            Map.entry("someone", "somebody"),
            Map.entry("anyone", "somebody"),
            Map.entry("anybody", "somebody"),
            Map.entry("medium", "mid"));
    // the longer ones first: one may begin with another
    private static final Pattern                    SYNONYM         = Pattern.compile(SYNONYMS.keySet().stream()
            .sorted(Comparator.comparingInt((String words) -> -words.length()).thenComparing(Comparator.naturalOrder()))
            .collect(Collectors.joining("|", "\\b(?:", ")\\b")));
    private static final Pattern                    SENTENCE        = Pattern.compile("[^.!?\\n]+[.!?]*");
    private static final Pattern                    PLEDGED         = Pattern.compile(
            "(\\d{1,2}|a|" + String.join("|", NUMBERS) + ") (high|mid|low)s?(?: cards?)?");

    private static final Map<Character, Set<String>>  CHARACTER_FORMS = new EnumMap<>(Character.class);
    private static final Map<String, SkillCardType>   CARD_FORMS      = CARDS.stream()
            .collect(Collectors.toMap(card -> plain(name(card)), card -> card));
    private static final Map<String, Location>        LOCATION_FORMS  = LOCATIONS.stream()
            .collect(Collectors.toMap(location -> plain(name(location)), location -> location));
    private static final List<Form>                   FORMS           = Stream.concat(
            Arrays.stream(About.values()).flatMap(about -> QUESTIONS.get(about).stream().map(form -> Form.of(about, form))),
            ORDER_QUESTIONS.stream().map(form -> Form.of(null, form))).toList();

    /**
     * One way to ask a question, with whom it is put to before or after it.
     *
     * @param about {@code null} for an "Executive Order" asked for
     */
    private record Form(About about, Pattern pattern) {

        private static Form of(About about, String form) {
            val card = "\"?(?<card>" + String.join("|", CARD_FORMS.keySet()) + ")\"?";
            return new Form(about, Pattern.compile("(?:(?<before>.+) )?" + form.replace("{card}", card)
                    + "(?: please)?(?: (?<after>.+))?"));
        }
    }

    static {
        Arrays.stream(Character.values()).forEach(character -> CHARACTER_FORMS.put(character, forms(character)));
    }

    private LineText() {
    }

    public static String write(Line line) {
        return switch (line) {
            case Pledge pledge -> Template.PLEDGE.filled(cards(pledge));
            case Playing(var cards) -> Template.PLAYING.filled(cards(cards));
            case Solo(var card) when card == null -> Template.SOLO.text();
            case Solo(var card) -> Template.SOLO_WITH.filled(name(card));
            case Offer(var card) -> Template.OFFER.filled(name(card));
            case Save(var reason) -> switch (reason) {
                case CANT_PASS -> Template.SAVE_CANT_PASS.text();
                case COSTS_LITTLE -> Template.SAVE_COSTS_LITTLE.text();
            };
            case OrderRequest(var promise) when promise == null -> Template.ORDER.text();
            case OrderRequest(Promise(var kind, var location)) -> switch (kind) {
                case ESCORT -> Template.ORDER_ESCORT.text();
                case ATTACK -> Template.ORDER_ATTACK.text();
                case PLAY_CARD -> Template.ORDER_PLAY_CARD.text();
                case USE_LOCATION -> Template.ORDER_USE_LOCATION.filled(name(location));
                case LEAVE_SICKBAY -> Template.ORDER_LEAVE_SICKBAY.text();
                case LEAVE_MEDICAL_CENTER -> Template.ORDER_LEAVE_MEDICAL_CENTER.text();
            };
            case RollRequest ignored -> Template.ROLL.text();
            case Claim(var character, var cylon) -> (cylon ? Template.CYLON : Template.HUMAN).filled(name(character));
            case Denial ignored -> Template.DENIAL.text();
            case Question(var about, var card, var to) when to == null -> switch (about) {
                case ADD -> Template.ASK_ADD.text();
                case SAVE -> Template.ASK_SAVE.text();
                case SUSPECT -> Template.ASK_SUSPECT.text();
                case PLAY -> Template.ASK_PLAY.filled(name(card));
            };
            case Question(var about, var card, var to) -> switch (about) {
                case ADD -> Template.ASK_ADD_TO.filled(name(to));
                case SAVE -> Template.ASK_SAVE_TO.filled(name(to));
                case SUSPECT -> Template.ASK_SUSPECT_TO.filled(name(to));
                case PLAY -> Template.ASK_PLAY_TO.filled(name(to), name(card));
            };
            case CanPass ignored -> Template.CAN_PASS.text();
            case Suspect(var character) when character == null -> Template.SUSPECT_NOBODY.text();
            case Suspect(var character) -> Template.SUSPECT.filled(name(character));
            case GiveOrder(var character) -> Template.GIVE_ORDER.filled(name(character));
            case Refusal(var asked, var card) -> switch (asked) {
                case ADD -> Template.WONT_ADD.text();
                case PLAY -> Template.WONT_PLAY.filled(name(card));
                case ORDER -> Template.WONT_GIVE_ORDER.text();
            };
        };
    }

    /**
     * The lines among the text's sentences, in their order.
     *
     * @param inGame the characters of the game: a name only one of them has names him
     */
    public static List<Line> read(String text, Collection<Character> inGame) {
        val lines = new ArrayList<Line>();
        val straight = text.replaceAll("[“”„«»]", "\"");
        val sentences = SENTENCE.matcher(straight);
        while (sentences.find()) {
            val before = straight.substring(0, sentences.start());
            // within a quotation that began before it, the sentence is somebody else's
            if (before.chars().filter(each -> each == '"').count() % 2 == 0) {
                sentence(sentences.group(), inGame).ifPresent(lines::add);
            }
        }
        return lines;
    }

    private static Optional<Line> sentence(String sentence, Collection<Character> inGame) {
        val question = sentence.stripTrailing().endsWith("?");
        val plain = plain(sentence);
        val asked = question(plain, inGame);
        if (asked.isPresent()) {
            return asked;
        }
        for (val template : Template.values()) {
            if (template.question() || question && template != Template.ROLL) {
                continue;
            }
            val matcher = template.pattern().matcher(plain);
            if (matcher.matches()) {
                val line = line(template, matcher.groupCount() == 0 ? null : matcher.group(1), inGame);
                if (line.isPresent()) {
                    return line;
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<Line> question(String plain, Collection<Character> inGame) {
        for (val form : FORMS) {
            val matcher = form.pattern().matcher(plain);
            if (!matcher.matches()) {
                continue;
            }
            val before = matcher.group("before");
            val after = matcher.group("after");
            val name = before == null ? after : before;
            val to = name == null ? null : character(name, inGame).orElse(null);
            // what else stands beside the question may turn it around
            if (name != null && to == null || before != null && after != null) {
                continue;
            }
            if (form.about() == null) {
                return Optional.of(new OrderRequest(null));
            }
            val card = form.about() == About.PLAY ? CARD_FORMS.get(matcher.group("card")) : null;
            return Optional.of(card == SkillCardType.STRATEGIC_PLANNING ? new RollRequest()
                    : new Question(form.about(), card, to));
        }
        return Optional.empty();
    }

    private static Optional<Line> line(Template template, String named, Collection<Character> inGame) {
        return switch (template) {
            case PLEDGE -> cards(named).map(cards -> cards);
            case PLAYING -> cards(named).map(Playing::new);
            case SOLO -> Optional.of(new Solo(null));
            case SOLO_WITH -> card(named).filter(SkillCardType::playableBeforeSkillCheck).map(Solo::new);
            case OFFER -> card(named).map(Offer::new);
            case SAVE_CANT_PASS -> Optional.of(new Save(Save.Reason.CANT_PASS));
            case SAVE_COSTS_LITTLE -> Optional.of(new Save(Save.Reason.COSTS_LITTLE));
            case ORDER -> Optional.of(new OrderRequest(null));
            case ORDER_ESCORT -> Optional.of(new OrderRequest(new Promise(Promise.Kind.ESCORT)));
            case ORDER_ATTACK -> Optional.of(new OrderRequest(new Promise(Promise.Kind.ATTACK)));
            case ORDER_PLAY_CARD -> Optional.of(new OrderRequest(new Promise(Promise.Kind.PLAY_CARD)));
            case ORDER_USE_LOCATION -> unquoted(named).map(LOCATION_FORMS::get)
                    .map(location -> new OrderRequest(new Promise(Promise.Kind.USE_LOCATION, location)));
            case ORDER_LEAVE_SICKBAY -> Optional.of(new OrderRequest(new Promise(Promise.Kind.LEAVE_SICKBAY)));
            case ORDER_LEAVE_MEDICAL_CENTER -> Optional.of(new OrderRequest(new Promise(Promise.Kind.LEAVE_MEDICAL_CENTER)));
            case ROLL -> Optional.of(new RollRequest());
            case CYLON -> character(named, inGame).map(character -> new Claim(character, true));
            case HUMAN -> character(named, inGame).map(character -> new Claim(character, false));
            case DENIAL -> Optional.of(new Denial());
            case CAN_PASS -> Optional.of(new CanPass());
            case SUSPECT -> character(named, inGame).map(Suspect::new);
            case SUSPECT_NOBODY -> Optional.of(new Suspect(null));
            case GIVE_ORDER -> character(named, inGame).map(GiveOrder::new);
            case WONT_ADD -> Optional.of(new Refusal(Refusal.Asked.ADD));
            case WONT_PLAY -> card(named).map(card -> new Refusal(Refusal.Asked.PLAY, card));
            case WONT_GIVE_ORDER -> Optional.of(new Refusal(Refusal.Asked.ORDER));
            // by their forms (question)
            case ASK_ADD, ASK_ADD_TO, ASK_SAVE, ASK_SAVE_TO, ASK_SUSPECT, ASK_SUSPECT_TO, ASK_PLAY, ASK_PLAY_TO ->
                    Optional.empty();
        };
    }

    // "1 high, 2 mid, 1 low", in any order, each once at most
    private static Optional<Pledge> cards(String named) {
        val counts = new EnumMap<Bracket, Integer>(Bracket.class);
        val rest = PLEDGED.matcher(named).replaceAll(found -> {
            val bracket = Bracket.valueOf(found.group(2).toUpperCase(Locale.ROOT));
            // twice the same is a slip nobody can count on
            return counts.put(bracket, count(found.group(1))) == null ? "" : "twice";
        });
        val cards = counts.values().stream().mapToInt(Integer::intValue).sum();
        return cards == 0 || !rest.replace("and", "").isBlank() ? Optional.empty()
                : Optional.of(new Pledge(counts.getOrDefault(Bracket.HIGH, 0), counts.getOrDefault(Bracket.MID, 0),
                        counts.getOrDefault(Bracket.LOW, 0)));
    }

    private static int count(String word) {
        return word.equals("a") ? 1 : NUMBERS.contains(word) ? NUMBERS.indexOf(word) : Integer.parseInt(word);
    }

    private static Optional<SkillCardType> card(String named) {
        return unquoted(named).map(CARD_FORMS::get);
    }

    private static Optional<Character> character(String named, Collection<Character> inGame) {
        val name = unquoted(named).orElse(null);
        val meant = inGame.stream().distinct().filter(character -> CHARACTER_FORMS.get(character).contains(name)).toList();
        return meant.size() == 1 ? Optional.of(meant.getFirst()) : Optional.empty();
    }

    // a name with or without its quotes, as long as they close
    private static Optional<String> unquoted(String named) {
        return named.chars().filter(each -> each == '"').count() % 2 != 0 ? Optional.empty()
                : Optional.of(named.replace("\"", ""));
    }

    // The words alone: no case, no punctuation but the quotes, one word for its synonyms.
    private static String plain(String text) {
        val words = text.toLowerCase(Locale.ROOT)
                .replaceAll("['’‘`´]", "")
                .replaceAll("[^\\p{L}\\p{N}\"{}]+", " ")
                .strip();
        return SYNONYM.matcher(words).replaceAll(found -> SYNONYMS.get(found.group()));
    }

    private static String cards(Pledge pledge) {
        return Stream.of(Bracket.HIGH, Bracket.MID, Bracket.LOW)
                .filter(bracket -> pledge.of(bracket) > 0)
                .map(bracket -> pledge.of(bracket) + " " + bracket.name().toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(", "));
    }

    public static String name(Character character) {
        return CHARACTER_NAMES.getOrDefault(character, words(character));
    }

    public static String name(SkillCardType card) {
        return words(card);
    }

    public static String name(Location location) {
        return LOCATION_NAMES.getOrDefault(location, words(location));
    }

    // PEGASUS_CIC: "Pegasus CIC"
    private static String words(Enum<?> constant) {
        val words = constant.name().toLowerCase(Locale.ROOT).split("_");
        val name = new ArrayList<String>();
        for (val word : words) {
            name.add(ACRONYMS.contains(word) ? word.toUpperCase(Locale.ROOT)
                    : !name.isEmpty() && SMALL_WORDS.contains(word) ? word
                    : word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1));
        }
        return String.join(" ", name);
    }

    // His whole name, the first with the last, and each name by itself, but not an initial.
    private static Set<String> forms(Character character) {
        val name = name(character);
        val parts = name.contains("\"") ? name.split(" ?\" ?") : name.split(" ");
        val forms = new HashSet<String>();
        forms.add(plain(name.replace("\"", "")));
        forms.add(plain(parts[0] + " " + parts[parts.length - 1]));
        for (val part : parts) {
            forms.add(plain(part));
            forms.add(plain(part).replace(" ", ""));
        }
        forms.removeIf(form -> form.length() < 2);
        return forms;
    }
}
