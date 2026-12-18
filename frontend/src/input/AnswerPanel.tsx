import {createContext, type ReactNode, useContext, useState} from 'react';
import {ArtImg, ArtStrip, CardBack} from '../art/Art';
import {type ArtRef, CARD_ENUMS, dieArt, skillCardArt} from '../art/images';
import {choiceArt, unique} from '../art/refs';
import {actionArt, isNoOp, moveArt, partValueArt, sourceArt, staysOnEachAnswer} from './answerArt';
import {ArtSlot, NextIcon} from './ArtSlot';
import {cardChoiceWords, componentValueLabel, constantLabel, optionEventParts, skillCardLabel, typeLabel} from '../labels/describe';
import {CHECK_STAGE_WORDS} from '../labels/overrides';
import {partArt, Words} from '../art/Words';
import {sandboxUser, Table, useTable} from '../table/tableContext';
import {sortedPositions} from '../table/skillCards';
import {characterType, enumValues, lineOfSuccession, recordNamed, type TypeRef} from '../wire/schema';
import type {InputProjection, Pick, SkillCard} from '../wire/types';
import {
  type Answer,
  canonical,
  decisionAction,
  fillPick,
  groupMoves,
  type Move,
  type MoveGroup,
  moves,
  narrow,
  pickElements,
  varyingComponents
} from './answers';
import {
  answerDetail,
  answeredWhole,
  groupTitle,
  moveDetail,
  moveSentence,
  partHint,
  partLabels,
  partName,
  pickHint,
  pickName,
  shownComponents
} from './moveLabels';
import {
  allows,
  distinct,
  fitting,
  isList,
  isShipPart,
  optionGroups,
  type Part,
  type PartPicks,
  partsOf,
  partValue,
  picksByPart,
  settled,
  shared,
  shipPartGroup,
  sizes
} from './parts';
import {useSelection} from './selection';
import {hoverProps} from './boardAnswers';
import {inBoardOrder, shipsApart, shipsOf, withoutAlike} from './shipsApart';
import {answeringPlayer, handCopies, withCopies} from './handCards';
import {futurePassTitle, togglesToPass, useAutoPass} from './autoPass';
import {type FullCard, FullHand, type FullHandSection} from './FullHand';
import {placedList, placingChoice, placingOption, placingShape} from './placements';
import {PlaceWidget} from './PlaceWidget';

export interface AnswerPanelProps {
    onMove(move: Move, event: Answer | null): void;
}

export function AnswerPanel({onMove}: AnswerPanelProps) {
    const table = useTable();
    const input = table.game?.input;
    const picked = useSelection((state) => state.picked);
    const picking = useSelection((state) => state.picking);
    const modes = useAutoPass((state) => state.modes);
    // the panel is new with each game, and the box unchecked with it
    const [passForGood, setPassForGood] = useState(false);
    const all = moves(input);
    // ships picked on the board as the elements of a picker's part stay pressed in it, the rest narrows the answers
    const partGroup = shipPartGroup(all, picked);
    // answers that read alike (the same about two raiders of an area) show once
    const left = inBoardOrder(withoutAlike(partGroup ? partGroup.moves : narrow(all, picked), table), table);
    if (all.length === 0) {
        return null;
    }
    const send = (move: Move, event: Answer | null = move.event) => {
        useSelection.getState().clear();
        onMove(move, event);
    };
    // cards put back on a deck are placed on the cards, then sent as the option that places them so; from all the options,
    // as the ones that read alike differ in order
    const placing = input?.kind === 'Choose' && !picking ? placingChoice(all) : null;
    const shapePlacing = picking ? placingShape(picking) : null;
    const constraints = input?.kind === 'Decide' ? (input.constraints ?? []).filter((constraint) => constraint !== null) : [];
    // the answers listed, or the pick open, name their ships apart
    const apart = shipsApart(table, shipsOf(picking ? [picking] : left));
    // a player's toggles only, as an observer is never asked
    const answersFor = sandboxUser(table) || table.game?.viewer?.kind === 'PlayerViewer';
    const toggles = answersFor ? togglesToPass(input, modes) : [];
    const future = toggles.length > 0 ? {toggles, checked: passForGood, setChecked: setPassForGood} : null;
    const checkPlay = input?.kind === 'Decide' && !picking ? checkPlayOf(left, table) : null;
    return (
        <Table.Provider value={apart}>
        <FuturePass.Provider value={future}>
        <div className="answers" role="group" aria-label="answers">
            {constraints.length > 0 &&
                <p className="constraint">{constraints.map((constraint) => constantLabel('EventConstraint', constraint)).join(', ')}</p>}
            {picking ? (
                <div className="selection-bar">
                    <button type="button" className="link" onClick={() => useSelection.getState().startPick(null)}>
                        Back to the answers
                    </button>
                </div>
            ) : (
                picked.length > 0 && <SelectionBar count={withoutAlike(narrow(all, picked), table).length}/>
            )}
            <BoardPicks.Provider value={true}>
            {picking && shapePlacing ? (
                <PlaceWidget key={`shape:${picking.event?.kind}`} title={groupTitle(groupMoves([picking])[0], table)} placing={shapePlacing}
                             onSend={(placed) => send(picking, fillPick(picking, placedList(shapePlacing, placed)))}/>
            ) : picking ? (
                <PickWidget move={picking} onSend={(event) => send(picking, event)}/>
            ) : checkPlay ? (
                <PickWidget move={checkPlay.shape} onSend={(event) => send(checkPlay.shape, event)}
                            below={checkPlay.passes.length > 0 ? (anyPicked) => checkPlay.passes.map((move, index) =>
                                <PassButton key={index} move={move} disabled={anyPicked} onMove={send}/>) : undefined}/>
            ) : placing ? (
                <PlaceWidget key="choice" title={groupTitle(groupMoves(all)[0], table)} placing={placing} onSend={(placed) => {
                    const option = placingOption(all, placing, placed);
                    if (option) {
                        send(option);
                    }
                }}/>
            ) : input?.kind === 'Choose' ? (
                <ChoiceAnswers moves={left} narrowed={picked.length > 0} onMove={send}/>
            ) : (
                <Groups moves={left} onMove={send}/>
            )}
            </BoardPicks.Provider>
        </div>
        </FuturePass.Provider>
        </Table.Provider>
    );
}

interface FuturePassBox {
    // the toggles that would pass the input for its player from now on (togglesToPass)
    toggles: string[];
    checked: boolean;
    setChecked(checked: boolean): void;
}

/**
 * "Auto-pass in the future" on the input's own Pass: none in the anytime panel, the board's popover and an option's
 * section, whose passes the toggles don't answer.
 */
const FuturePass = createContext<FuturePassBox | null>(null);

/**
 * Sends a Pass, and then, where "Auto-pass in the future" is checked, sets its toggles to "Pass": after it, as the
 * server passes at once for a change that passes the input, and the click is the user's.
 */
function usePassSender(onMove: (move: Move) => void): (move: Move) => void {
    const future = useContext(FuturePass);
    return (move) => {
        onMove(move);
        if (future?.checked) {
            useAutoPass.getState().setAll(future.toggles, 'PASS');
        }
    };
}

/**
 * A Pass, with "Auto-pass in the future" inside its frame on the input's own: a box beside the button, not in it, so
 * checking it never sends the Pass.
 */
function PassRow({children, disabled = false}: { children: ReactNode; disabled?: boolean }) {
    const future = useContext(FuturePass);
    if (!future) {
        return children;
    }
    return (
        <div className="pass-row">
            {children}
            <label className="auto-pass-future" title={futurePassTitle(future.toggles)}>
                <input type="checkbox" checked={future.checked} disabled={disabled} onChange={(event) => future.setChecked(event.target.checked)}/>
                <span>Auto-pass<br/>in the future</span>
            </label>
        </div>
    );
}

/**
 * A Pass among the answers, with what it passes beside it where the answers have several. Disabled, with its
 * "Auto-pass in the future", while the picker above it holds cards to play.
 */
function PassButton({move, detail, disabled = false, onMove}: { move: Move; detail?: string; disabled?: boolean; onMove(move: Move): void }) {
    const table = useTable();
    const sendPass = usePassSender(onMove);
    const label = detail ? `Pass: ${detail}` : 'Pass';
    return (
        <PassRow disabled={disabled}>
            <button type="button" className="option answer-row pass" aria-label={label} disabled={disabled}
                    title={moveSentence(move, table)} onClick={() => sendPass(move)}>
                <ArtSlot refs={[]} pass/>
                <span>
                    Pass
                    {detail && <small className="detail">{detail}</small>}
                </span>
            </button>
        </PassRow>
    );
}

/**
 * A skill check's play of cards, before it or into it: its picker, which the panel opens at once, and its pass, which
 * lies under the picker, so a player who looked at what he could play passes without going back first. Null for
 * anything else.
 */
function checkPlayOf(left: Move[], table: ReturnType<typeof useTable>): { shape: Move; passes: Move[] } | null {
    const groups = groupMoves(left);
    if (groups.length !== 1 || !CHECK_STAGE_WORDS[groups[0].kind ?? '']) {
        return null;
    }
    const passes = passesOf(groups[0], table);
    const plays = groups[0].moves.filter((move) => !passes.includes(move));
    return plays.length === 1 && plays[0].pick ? {shape: plays[0], passes} : null;
}

function SelectionBar({count}: { count: number }) {
    return (
        <div className="selection-bar">
            <span
                className="muted">{count === 0 ? 'Nothing fits these picks' : `${count} answer${count === 1 ? '' : 's'} left`}</span>
            <button type="button" className="link" onClick={() => useSelection.getState().back()}>
                Back
            </button>
            <button type="button" className="link" onClick={() => useSelection.getState().clear()}>
                Clear
            </button>
        </div>
    );
}

function ChoiceAnswers({moves: left, narrowed, onMove}: {
    moves: Move[];
    narrowed: boolean;
    onMove(move: Move): void
}) {
    const table = useTable();
    const sendPass = usePassSender(onMove);
    // the Pass comes last
    const listed = [...new Set(left.map((move) => move.option as number))];
    const passes = (option: number) => left.some((move) => move.option === option && isNoOp(move));
    const options = [...listed.filter((option) => !passes(option)), ...listed.filter(passes)];
    const [open, setOpen] = useState<number | null>(null);
    // what every option names shows once above them (the Destination Cards drawn), not on each
    const common = new Set(choiceArt(table.game?.input?.kind === 'Choose' ? (table.game.input.options ?? []) : []).map((ref) => ref.key));
    const products = productOptions(left);
    // options that differ only in cards lie as those cards, where the first of them is
    const choices = cardChoices(left, table, onMove);
    // the other options that each name a card of their own, full size, under their group's name where there are several
    const fullGroups = optionGroups(left).filter((group) => !choices.some((choice) => choice.group.key === group.key)).flatMap((group) => {
        const cards = cardAnswers(group, varyingComponents(group), table, onMove);
        return cards ? [{title: groupTitle(group, table), cards}] : [];
    });
    return (
        <div className="options">
            {options.map((option) => {
                // options that are a product of their parts, e.g. every pair of damage tokens, are picked part by part where
                // the first of them is
                const product = products.find((candidate) => candidate.options.has(option));
                const choice = product ? undefined : choices.find((candidate) => candidate.options.has(option));
                if (choice) {
                    return choice.first === option ? <CardChoice key={option} group={choice.group} cards={choice.cards}/> : null;
                }
                if (product && product.first === option && product.group.kind && options.length > product.options.size) {
                    // among other options it is a row that opens it
                    const kind = product.group.kind;
                    return <GroupRow key={option} group={product.group}
                                     art={groupArt(product.group.moves.map((move) => moveArt(move, table)))}
                                     onOpen={() => pickKind(kind)}/>;
                }
                if (product) {
                    return product.first === option ? (
                        <div key={option} className="answer-group" data-kind={product.group.kind ?? undefined}>
                            <div className="group-title">
                                <span>{groupTitle(product.group, table)}</span>
                            </div>
                            <PartsWidget group={product.group} parts={product.parts} onMove={onMove}/>
                        </div>
                    ) : null;
                }
                const own = left.filter((move) => move.option === option);
                const action = decisionAction(own[0]);
                if (own[0]?.submits && action) {
                    const expanded = narrowed || open === option;
                    return (
                        <section key={option} className={`answer-section ${expanded ? 'open' : ''}`.trim()}>
                            <button type="button" className="option answer-row section-head" aria-expanded={expanded}
                                    aria-label={typeLabel(action)} onClick={() => setOpen(expanded ? null : option)}>
                                <ArtSlot refs={actionArt(own[0])}/>
                                <span><TitleWords title={typeLabel(action)} kind={action}/></span>
                            </button>
                            {expanded && (
                                <FuturePass.Provider value={null}>
                                    <Groups moves={own} onMove={onMove} section={typeLabel(action)}/>
                                </FuturePass.Provider>
                            )}
                        </section>
                    );
                }
                const move = own[0];
                // an option that names only what shows above keeps the first of it, e.g. the card it gives away
                const named = moveArt(move, table);
                const ownArt = named.filter((ref) => !common.has(ref.key));
                const art = ownArt.length > 0 ? ownArt : named.slice(0, 1);
                const pass = isNoOp(move);
                const button = (
                    <button key={option} type="button" className={`option answer-row${pass ? ' pass' : ''}`}
                            aria-label={moveSentence(move, table)} onClick={() => (pass ? sendPass : onMove)(move)} {...hoverProps(move)}>
                        <ArtSlot refs={art} pass={pass}/>
                        <span>{move.event ? <Words parts={optionEventParts(move.event, {
                            ...table,
                            artOf: partArt
                        })}/> : moveSentence(move, table)}</span>
                    </button>
                );
                return pass ? <PassRow key={option}>{button}</PassRow> : button;
            })}
            {fullGroups.length > 0 && (
                <div className="actions">
                    <FullHand title={fullGroups.length === 1 ? fullGroups[0].title : 'The cards'} sends
                              sections={fullGroups.map(({title, cards}) => ({name: fullGroups.length > 1 ? title : undefined, cards}))}/>
                </div>
            )}
        </div>
    );
}

interface ProductOptions {
    group: MoveGroup;
    parts: Part[];
    options: Set<number>;
    first: number;
}

function productOptions(left: Move[]): ProductOptions[] {
    return optionGroups(left).flatMap((group): ProductOptions[] => {
        const parts = partsOf(group);
        const shown = distinct(group.moves, parts);
        if (answeredWhole(group.kind) || !picksByPart(shown, parts)) {
            return [];
        }
        const options = new Set(group.moves.map((move) => move.option as number));
        return [{group: {...group, moves: shown}, parts, options, first: Math.min(...options)}];
    });
}

// the default way to open a group: its kind is picked, so the panel shows only it and the board lights its targets
const pickKind = (kind: string) => useSelection.getState().pick({type: 'kind', kind});

export function Groups({moves: left, onMove, section, onOpen = pickKind, openInPlace = false}: {
    moves: Move[];
    onMove(move: Move): void;
    section?: string;
    onOpen?(kind: string): void;
    // opens a group here instead, where the picks don't narrow the answers (the anytime panel)
    openInPlace?: boolean;
}) {
    const table = useTable();
    const [opened, setOpened] = useState<string | null>(null);
    const listed = groupMoves(left);
    const passing = listed.flatMap((group) => passesOf(group, table).map((move) => ({move, title: groupTitle(group, table)})));
    // a group keeps what told its answers apart from its pass, e.g. the card of an interrupt card's play
    const groups = listed
        .map((group) => {
            const kept = group.moves.filter((move) => !passing.some((pass) => pass.move === move));
            return {group: {...group, moves: kept}, varying: kept.length < group.moves.length ? varyingComponents(group) : undefined};
        })
        .filter(({group}) => group.moves.length > 0);
    const named = new Set(passing.map((pass) => pass.title)).size > 1;
    const inPlace = openInPlace ? groups.find(({group}) => group.key === opened) : undefined;
    if (inPlace) {
        return (
            <div className="answer-groups">
                <div className="selection-bar">
                    <button type="button" className="link" onClick={() => setOpened(null)}>
                        Back to the answers
                    </button>
                </div>
                <GroupView group={inPlace.group} varying={inPlace.varying} onMove={onMove}/>
            </div>
        );
    }
    const open = (group: MoveGroup) => (openInPlace ? setOpened(group.key) : group.kind && onOpen(group.kind));
    return (
        <div className="answer-groups">
            {groups.map(({group, varying}) => (
                <GroupView
                    key={group.key}
                    group={group}
                    varying={varying}
                    onMove={onMove}
                    untitled={groups.length === 1 && groupTitle(group, table) === section}
                    onOpen={groups.length > 1 ? () => open(group) : undefined}
                />
            ))}
            {passing.map(({move, title}, index) => (
                <PassButton key={`pass:${index}`} move={move} detail={named && title !== 'Pass' ? title : undefined} onMove={onMove}/>
            ))}
        </div>
    );
}

/**
 * The answers of a group that pass: a `NoOpEvent`, or one that names none of what its group's other answers name, e.g.
 * no interrupt card. A draw's counts keep theirs, which they pick among. A product passes with its answer that names none
 * of its parts (no interrupt card, where several go together), which its picks would send with nothing picked.
 */
function passesOf(group: MoveGroup, table: ReturnType<typeof useTable>): Move[] {
    if (group.kind === 'NoOpEvent') {
        return group.moves;
    }
    const varying = varyingComponents(group);
    if (countsComponent(group, varying)) {
        return [];
    }
    const parts = partsOf(group);
    if (!answeredWhole(group.kind) && picksByPart(distinct(group.moves, parts), parts)) {
        return group.moves.filter((move) => parts.every((part) => {
            const value = partValue(move, part);
            return part.many ? (value as unknown[]).length === 0 : value === null;
        }));
    }
    if (group.moves.length === 1) {
        return moveDetail(group.moves[0], shownComponents(group.moves[0]), table) === 'Pass' ? group.moves : [];
    }
    return group.moves.filter((move) => moveDetail(move, varying, table) === 'Pass');
}

function GroupView({group: listed, varying: before, onMove, untitled = false, onOpen}: {
    group: MoveGroup;
    varying?: string[];
    onMove(move: Move): void;
    untitled?: boolean;
    onOpen?(): void;
}) {
    const table = useTable();
    // a pair of cards in either order is one answer
    const parts = partsOf(listed);
    const group = {...listed, moves: distinct(listed.moves, parts)};
    const product = !answeredWhole(group.kind) && picksByPart(group.moves, parts);
    const title = groupTitle(group, table);
    const arts = group.moves.map((move) => moveArt(move, table));
    // what every answer shows goes with the group's name, but the miracle token and a move's step stay on each button,
    // and all of it stays where an answer would be left without an image (e.g. the card of "Calculations" beside each
    // change of the roll)
    const shared = arts[0]?.filter((ref) => !staysOnEachAnswer(ref) && arts.every((refs) => refs.some((candidate) => candidate.key === ref.key))) ?? [];
    const bare = arts.some((refs) => refs.every((ref) => shared.some((candidate) => candidate.key === ref.key)));
    // the portrait of the ability every answer uses goes with its name even so, where each answer keeps an image of its
    // own without it ("Primacy"'s answers each show the ships they place, the basestar every one of them)
    const portrait = shared.filter((ref) => sourceArt(group.kind ?? '').some((source) => source.key === ref.key));
    const ownWithout = (moved: ArtRef[]) => arts.every((refs) => refs.some((ref) => !moved.some((candidate) => candidate.key === ref.key)));
    const varying = before ?? varyingComponents(group);
    const hand = handTiles(group, varying, table);
    // a hand's tile shows only its card, so all the rest every answer shows goes with the group's name
    const common = hand ? (arts[0]?.filter((ref) => arts.every((refs) => refs.some((candidate) => candidate.key === ref.key))) ?? []) : bare ? (ownWithout(portrait) ? portrait : []) : shared;
    const own = arts.map((refs) => refs.filter((ref) => !common.some((candidate) => candidate.key === ref.key)));
    const start = (move: Move) => (move.pick ? useSelection.getState().startPick(move) : onMove(move));

    // a lone answer that does nothing, e.g. no cards into a skill check, says so under the group's name; one whose pass
    // went last says what told them apart
    const lone = group.moves.length === 1 ? moveDetail(group.moves[0], before ?? shownComponents(group.moves[0]), table) : null;
    if (group.moves.length === 1 && lone !== 'Pass') {
        const move = group.moves[0];
        const shown = lone || null;
        return (
            <button
                type="button"
                className="option answer answer-row"
                data-kind={group.kind ?? undefined}
                aria-label={shown ? `${title}: ${shown}` : title}
                title={moveSentence(move, table)}
                onClick={() => start(move)}
                {...hoverProps(move)}
            >
                <ArtSlot refs={arts[0] ?? []}/>
                <span>
                    <TitleWords title={title} kind={group.kind}/>
                    {shown && <small className="detail">{shown}</small>}
                </span>
            </button>
        );
    }
    if (onOpen) {
        return <GroupRow group={group} art={groupArt(arts)} onOpen={onOpen}/>;
    }
    const counts = countsComponent(group, varying);
    const pools = characterPools(group, varying);
    // the characters to choose stand as large as their portraits, side by side; every other answer is a row
    const grid = pools !== null && distinctArt(own);
    const randomDie = pools ? dieArt(RANDOM_DIE) : null;
    const chip = (move: Move, index: number) => {
        const label = (lone ?? answerDetail(move, varying, table)) || title;
        return (
            <button key={index} type="button" className={grid ? 'chip' : 'chip answer-row'} aria-label={label}
                    title={moveSentence(move, table)} onClick={() => start(move)} {...hoverProps(move)}>
                {grid ? <ArtStrip refs={own[index]}/> : <ArtSlot refs={own[index]}/>}
                <span>{label}</span>
            </button>
        );
    };
    const chipsClass = grid ? 'chips card-grid' : 'chips';
    const choice = counts || product || pools || hand ? null : choiceCards(group, varying, table, start);
    if (choice) {
        return <CardChoice group={group} cards={choice}/>;
    }
    const fullAnswers = cardAnswers(group, varying, table, start);
    return (
        <div className="answer-group" data-kind={group.kind ?? undefined}>
            {!untitled && (
                <div className="group-title">
                    <ArtStrip refs={common}/>
                    <span><TitleWords title={title} kind={group.kind}/></span>
                </div>
            )}
            {counts ? (
                <CountsWidget group={group} component={counts} onMove={onMove}/>
            ) : product ? (
                <PartsWidget group={group} parts={parts} onMove={start}/>
            ) : pools ? (
                <>
                    <button type="button" className="option answer-row random-pick" aria-label="Random character"
                            title="Choose one of these characters at random"
                            onClick={() => start(group.moves[Math.floor(Math.random() * group.moves.length)])}>
                        {randomDie && <ArtImg art={randomDie} className="random-die" preview={false}/>}
                        <span>Random character</span>
                    </button>
                    {pools.map(({pool, at}) => (
                        <div key={pool} className="pool" role="group" aria-label={pool}>
                            <p className="pool-name">{pool}</p>
                            <div className={chipsClass}>{at.map((index) => chip(group.moves[index], index))}</div>
                        </div>
                    ))}
                </>
            ) : hand ? (
                <>
                    <div className="picker hand-cards">
                        {hand.map(({move, card}, index) => {
                            const art = skillCardArt(card);
                            const label = skillCardLabel(card);
                            return (
                                <button key={index} type="button" className="tile card-pick hand-card" aria-label={label}
                                        title={moveSentence(move, table)} onClick={() => start(move)} {...hoverProps(move)}>
                                    {art && <ArtImg art={art}/>}
                                    <span className="pick-label">{label}</span>
                                </button>
                            );
                        })}
                    </div>
                    <div className="actions">
                        <FullHand title={title} heading={<TitleWords title={title} kind={group.kind}/>} sends sections={[{
                            cards: hand.map(({move, card}) => ({
                                art: skillCardArt(card),
                                label: skillCardLabel(card),
                                title: moveSentence(move, table),
                                onClick: () => start(move)
                            }))
                        }]}/>
                    </div>
                </>
            ) : (
                <>
                    <div className={chipsClass}>{group.moves.map(chip)}</div>
                    {fullAnswers && (
                        <div className="actions">
                            <FullHand title={title} heading={<TitleWords title={title} kind={group.kind}/>} sends sections={[{cards: fullAnswers}]}/>
                        </div>
                    )}
                </>
            )}
        </div>
    );
}

/**
 * Answers that each name a card of their own, e.g. the destination chosen or the Crisis Card "Caprica" resolves, as the
 * full size view shows them: a click sends the card's answer. Null for anything else, and where a card has no image.
 */
function cardAnswers(group: MoveGroup, varying: string[], table: ReturnType<typeof useTable>, onMove: (move: Move) => void): FullCard[] | null {
    const record = recordNamed(group.kind ?? '');
    const component = varying
        .map((name) => record?.components.find((candidate) => candidate.name === name))
        .find((candidate) => candidate && isCardLike(candidate.type)
            && new Set(group.moves.map((move) => canonical(move.event?.[candidate.name]))).size === group.moves.length);
    if (!component || group.moves.length < 2) {
        return null;
    }
    const cards = group.moves.map((move) => {
        const {arts, label} = valueTile(move.event?.[component.name], component.type, table, component.name);
        return {art: arts[0] ?? null, label, title: moveSentence(move, table), onClick: () => onMove(move)};
    });
    return cards.every((card) => card.art) ? cards : null;
}

/**
 * Answers that differ only in cards, each naming one of its own, e.g. the Crisis Card "Religious Visions" resolves and
 * the one that goes to the bottom: they lie as those cards (`CardChoice`). Null for anything else, as `cardAnswers`.
 */
function choiceCards(group: MoveGroup, varying: string[], table: ReturnType<typeof useTable>, onMove: (move: Move) => void): FullCard[] | null {
    const record = recordNamed(group.kind ?? '');
    const cardsOnly = varying.every((name) => {
        const type = record?.components.find((candidate) => candidate.name === name)?.type;
        return !!type && (isCardLike(type) || ((type.t === 'list' || type.t === 'set') && typeof type.of === 'object' && !!type.of && isCardLike(type.of)));
    });
    return cardsOnly ? cardAnswers(group, varying, table, onMove) : null;
}

interface ChoiceCards {
    group: MoveGroup;
    cards: FullCard[];
    options: Set<number>;
    first: number;
}

function cardChoices(left: Move[], table: ReturnType<typeof useTable>, onMove: (move: Move) => void): ChoiceCards[] {
    return optionGroups(left).flatMap((group): ChoiceCards[] => {
        const cards = choiceCards(group, varyingComponents(group), table, onMove);
        const options = new Set(group.moves.map((move) => move.option as number));
        return cards ? [{group, cards, options, first: Math.min(...options)}] : [];
    });
}

/**
 * The images of the cards a choice's options lie as, which the input panel then doesn't show again above them (e.g. the
 * Destination Cards drawn).
 */
export function choiceCardKeys(input: InputProjection | null | undefined, table: ReturnType<typeof useTable>): Set<string> {
    const all = input?.kind === 'Choose' ? moves(input) : [];
    return new Set(cardChoices(all, table, () => undefined).flatMap(({cards}) => cards.flatMap((card) => (card.art ? [card.art.key] : []))));
}

/**
 * A choice among cards: the cards as tiles across the panel, a click sending its answer, under what the click does and
 * what happens to the others (`cardChoiceWords`, the group's name for a kind without them), and full size.
 */
function CardChoice({group, cards}: { group: MoveGroup; cards: FullCard[] }) {
    const table = useTable();
    const first = group.moves[0]?.event;
    const words = first ? cardChoiceWords(first, {...table, artOf: partArt}) : null;
    const title = words?.pick ?? groupTitle(group, table);
    const rest = words && words.rest.length > 0 ? <Words parts={words.rest}/> : undefined;
    return (
        <div className="answer-group card-choice" data-kind={group.kind ?? undefined}>
            <div className="group-title">
                <span>{title}</span>
            </div>
            {rest && <p className="choice-rest">{rest}</p>}
            <div className="choice-cards">
                {cards.map((card, index) => (
                    <button key={index} type="button" className="tile card-pick choice-card" aria-label={card.label}
                            title={card.title} onClick={card.onClick}>
                        {card.art && <ArtImg art={card.art}/>}
                        <span className="pick-label">{card.label}</span>
                    </button>
                ))}
            </div>
            <div className="actions">
                <FullHand title={title} detail={rest} sends sections={[{cards}]}/>
            </div>
        </div>
    );
}

/**
 * Answers that differ only in a card of the hand, e.g. the card "Politically Adroit" gives or the value of a Skill Card
 * played, or a list of one card each (an interrupt card): the hand as tiles, sorted as it lies, each copy a tile of its
 * own that sends the card's answer. Null for anything else, and for cards some answers may take from the skill check
 * instead.
 */
function handTiles(group: MoveGroup, varying: string[], table: ReturnType<typeof useTable>): { move: Move; card: SkillCard }[] | null {
    const component = recordNamed(group.kind ?? '')?.components.find((candidate) => candidate.name === varying[0]);
    const element = component && isList(component.type) ? component.type.of : null;
    const list = !!element && typeof element === 'object' && isSkillCard(element);
    if (varying.length !== 1 || !component || !(isSkillCard(component.type) || list) || group.moves.some((move) => move.pick)) {
        return null;
    }
    const cards = group.moves.map((move) => {
        const value = move.event?.[varying[0]];
        return (list ? (Array.isArray(value) && value.length === 1 ? value[0] : null) : value) as SkillCard | null | undefined;
    });
    const held = cards.filter((card): card is SkillCard => !!card);
    const copies = held.length === cards.length ? handCopies(held, answeringPlayer(group.moves[0], table.askedPlayer), table.game) : null;
    if (!copies) {
        return null;
    }
    const tiles = group.moves.flatMap((move, at) => Array.from({length: copies(held[at])}, () => ({move, card: held[at]})));
    return sortedPositions(tiles.map(({card}) => card)).map((at) => tiles[at]);
}

/**
 * A group's name, where a skill check's play of cards shows the word that tells the two apart in bold and in its color,
 * "before" blue and "into" amber, so a player sees at once which cards he plays.
 */
function TitleWords({title, kind}: { title: string; kind: string | null | undefined }) {
    const word = CHECK_STAGE_WORDS[kind ?? ''];
    const at = word ? title.indexOf(` ${word} `) : -1;
    if (at < 0) {
        return <>{title}</>;
    }
    // one span: in a flex parent (a row with a detail, a picker's title) the three pieces would be items spread apart
    return (
        <span>
            {title.slice(0, at + 1)}
            <strong className={`check-stage check-stage-${word}`}>{word}</strong>
            {title.slice(at + 1 + word.length)}
        </span>
    );
}

function GroupRow({group, art, onOpen}: { group: MoveGroup; art: ArtRef[]; onOpen(): void }) {
    const table = useTable();
    const title = groupTitle(group, table);
    return (
        <button type="button" className="option answer-row group-row" data-kind={group.kind ?? undefined}
                aria-label={title} title={`Open its ${group.moves.length} answers`} onClick={onOpen}>
            <ArtSlot refs={art}/>
            <span><TitleWords title={title} kind={group.kind}/></span>
            <NextIcon/>
        </button>
    );
}

function groupArt(arts: ArtRef[][]): ArtRef[] {
    const everyOne = arts[0]?.filter((ref) => arts.every((refs) => refs.some((candidate) => candidate.key === ref.key))) ?? [];
    return everyOne.length > 0 ? everyOne : unique(arts.flatMap((refs) => refs.slice(0, 1))).slice(0, 3);
}

// the face of the die on the answer that picks a character at random
const RANDOM_DIE = 8;

// the pools of character types, as the setup deals them out
const POOLS = ['MILITARY_LEADER', 'POLITICAL_LEADER', 'PILOT', 'SUPPORT', 'CYLON_LEADER'];
// the title whose line of succession orders each pool: support leads none, and Cylon Leaders are in none
const POOL_TITLES: Record<string, string> = {MILITARY_LEADER: 'ADMIRAL', POLITICAL_LEADER: 'PRESIDENT', PILOT: 'CAG'};

/**
 * The characters to choose from at the start and after an execution, by the type their sheets print: the pool's name
 * and the positions of its moves, highest in the pool's line of succession first. A choice among the players'
 * characters, e.g. the new President, is rows.
 */
function characterPools(group: MoveGroup, varying: string[]): { pool: string; at: number[] }[] | null {
    const component = recordNamed(group.kind ?? '')?.components.find((candidate) => candidate.name === varying[0]);
    if (group.kind !== 'SelectCharacterEvent' || varying.length !== 1 || component?.type.t !== 'enum' || component.type.name !== 'Character') {
        return null;
    }
    const characters = group.moves.map((move) => (move.event?.[varying[0]] as string | null) ?? '');
    const types = characters.map((character) => characterType(character) ?? '');
    // a type outside the pools comes last rather than going missing
    return [...new Set([...POOLS, ...types])]
        .map((type) => {
            const line = lineOfSuccession(POOL_TITLES[type] ?? '');
            // the sort is stable: whoever the line misses keeps the order of the answers, after it
            const rank = (at: number) => (line.includes(characters[at]) ? line.indexOf(characters[at]) : line.length);
            return {
                pool: type ? constantLabel('CharacterType', type) : 'Other',
                at: types.flatMap((candidate, at) => (candidate === type ? [at] : [])).sort((one, other) => rank(one) - rank(other))
            };
        })
        .filter(({at}) => at.length > 0);
}

function distinctArt(own: ArtRef[][]): boolean {
    return own.length > 2 && own.every((refs) => refs.length > 0) && new Set(own.map((refs) => refs.map((ref) => ref.key).join())).size === own.length;
}

function countsComponent(group: MoveGroup, varying: string[]): string | null {
    if (varying.length !== 1 || group.moves.some((move) => move.pick)) {
        return null;
    }
    const component = recordNamed(group.kind ?? '')?.components.find((candidate) => candidate.name === varying[0]);
    return component?.type.t === 'map' && component.type.key?.t === 'enum' ? varying[0] : null;
}

/**
 * A count per key, e.g. the Skill Cards of each color to draw, held to what some answer still allows. What every answer
 * has is picked from the start, e.g. the one-color options of a skill set in the Receive Skills step, and a key every
 * answer has as many of is fixed and comes first, so what is left to pick are the keys that share a count, e.g. a
 * "1xL/E" option. A click on a key takes one more, and once it has the most an answer leaves it beside the other
 * counts, it goes back to what every answer has. A key no answer has isn't offered, and one the other counts leave no
 * room for is disabled in its place. Sent when the counts are one of the answers.
 */
function CountsWidget({group, component, onMove}: { group: MoveGroup; component: string; onMove(move: Move): void }) {
    const record = recordNamed(group.kind ?? '');
    const keyEnum = record?.components.find((candidate) => candidate.name === component)?.type.key?.name ?? '';
    const answers = group.moves.map((move) => (move.event?.[component] ?? {}) as Record<string, number>);
    const offered = enumValues(keyEnum).filter((key) => answers.some((answer) => (answer[key] ?? 0) > 0));
    const least = (key: string) => Math.min(...answers.map((answer) => answer[key] ?? 0));
    const fixed = (key: string) => least(key) === Math.max(...answers.map((answer) => answer[key] ?? 0));
    const keys = [...offered.filter(fixed), ...offered.filter((key) => !fixed(key))];
    const given = Object.fromEntries(offered.filter((key) => least(key) > 0).map((key) => [key, least(key)]));
    const [counts, setCounts] = useState<Record<string, number>>(given);
    const room = (key: string) =>
        Math.max(0, ...answers.filter((answer) => Object.entries(counts).every(([other, count]) => other === key || count <= (answer[other] ?? 0))).map((answer) => answer[key] ?? 0));
    const exact = group.moves.find((move) => canonical(move.event?.[component] ?? {}) === canonical(counts));
    const total = Object.values(counts).reduce((sum, count) => sum + count, 0);
    const most = Math.max(...answers.map((answer) => Object.values(answer).reduce((sum, count) => sum + count, 0)));
    const cycle = (key: string) => {
        const count = counts[key] ?? 0;
        const next = {...counts};
        if (count < room(key)) {
            next[key] = count + 1;
        } else if (least(key) > 0) {
            next[key] = least(key);
        } else {
            delete next[key];
        }
        setCounts(next);
    };
    return (
        <div className="counts-widget">
            <div className="count-keys">
                {keys.map((key) => {
                    const count = counts[key] ?? 0;
                    const limit = room(key);
                    const floor = least(key);
                    const name = constantLabel(keyEnum, key);
                    // at what every answer has, and the other counts leave it no more
                    const closed = count <= floor && limit <= floor;
                    const hint = fixed(key)
                        ? `${name}: ${floor} in every answer`
                        : closed
                            ? `${name}: no room ${count > 0 ? 'for more ' : ''}beside the others`
                            : count < limit
                                ? `${name}: take ${count + 1}`
                                : `${name}: back to ${floor > 0 ? floor : 'none'}`;
                    return (
                        <button
                            key={key}
                            type="button"
                            className={`tile card-pick count-key ${count > 0 ? 'picked' : ''} ${fixed(key) ? 'fixed' : ''}`.trim()}
                            data-key={key}
                            // the next click puts it back to what every answer has
                            data-full={(!closed && count >= limit) || undefined}
                            aria-label={name}
                            aria-pressed={count > 0}
                            disabled={closed}
                            title={hint}
                            onClick={() => cycle(key)}
                        >
                            {keyEnum === 'SkillCardColor' ?
                                <CardBack color={key} count={count} size="sm" label={hint}/> :
                                <b className="count-value">{count}</b>}
                            <span className="count-name">{name}</span>
                            {/* how many it holds of the most it can take, what every answer has apart */}
                            <span className="pips" aria-hidden="true">
                {Array.from({length: limit}, (_, at) => (
                    <i key={at} className={at < floor ? 'pip on given' : at < count ? 'pip on' : 'pip'}/>
                ))}
              </span>
                        </button>
                    );
                })}
            </div>
            <div className="actions">
        <span className={exact ? 'count-ok' : 'count-off'}>
          {total} of {most}
        </span>
                <button type="button" className="primary" disabled={!exact} onClick={() => exact && onMove(exact)}>
                    {typeLabel(group.kind ?? '')}
                </button>
                <button type="button" className="link" disabled={canonical(counts) === canonical(given)}
                        onClick={() => setCounts(given)}>
                    Clear
                </button>
            </div>
        </div>
    );
}

/**
 * Whether the pickers here are the pending input's, whose ships the board picks too: the panel and its popover. The
 * anytime panel's pickers keep their own picks.
 */
export const BoardPicks = createContext(false);

/**
 * A group whose answers are a product of their parts, e.g. two cards of the hand or a target, a destination and a
 * drawer: a row per part, each value open while an answer still fits the picks, and the answer the picks name in full
 * sent as the engine listed it. A part that every answer left agrees on shows its value as implied; answers that differ
 * only in a shape stay to choose from.
 */
function PartsWidget({group, parts: listed, onMove}: { group: MoveGroup; parts: Part[]; onMove(move: Move): void }) {
    const table = useTable();
    // the hand's cards with every copy, which pick alike
    const player = answeringPlayer(group.moves[0], table.askedPlayer);
    const parts = listed.map((part) => (isSkillCard(part.type) ? {...part, values: withCopies(part.values, player, table.game)} : part));
    const [local, setPositions] = useState<Record<string, number[]>>({});
    // a part of several ships holds the ships picked on the board, and a click here picks or lets go of one there too;
    // one of a single ship keeps its pick here, as a pick on the board would narrow the answers under it
    const synced = useContext(BoardPicks);
    const picked = useSelection((state) => state.picked);
    const onBoard = (part: Part) => synced && part.many && isShipPart(part);
    const boardShips = picked.flatMap((target) => (target.type === 'ship' ? [target.id] : []));
    const positions: Record<string, number[]> = Object.fromEntries(
        parts.map((part) => [part.key, onBoard(part) ? part.values.flatMap((value, at) => (boardShips.includes(value as number) ? [at] : [])) : (local[part.key] ?? [])]),
    );
    const picks: PartPicks = Object.fromEntries(parts.map((part) => [part.key, (positions[part.key] ?? []).map((at) => part.values[at])]));
    const left = fitting(group.moves, parts, picks);
    const done = settled(group.moves, parts, picks);
    const toggle = (part: Part, at: number) => {
        const own = positions[part.key] ?? [];
        const next = own.includes(at) ? own.filter((candidate) => candidate !== at) : part.many ? [...own, at] : [at];
        if (!onBoard(part)) {
            setPositions({...local, [part.key]: next});
            return;
        }
        const selection = useSelection.getState();
        own.filter((candidate) => !next.includes(candidate)).forEach((gone) => selection.unpick({type: 'ship', id: part.values[gone] as number}));
        next.filter((candidate) => !own.includes(candidate)).forEach((added) => selection.pick({type: 'ship', id: part.values[added] as number}));
    };
    const clear = () => {
        setPositions({});
        parts.filter(onBoard).forEach((part) => (positions[part.key] ?? []).forEach((at) => useSelection.getState().unpick({type: 'ship', id: part.values[at] as number})));
    };
    const title = groupTitle(group, table);
    // a part's values as they lie, each pressed, implied or closed by the picks
    const values = (part: Part) => {
        const own = positions[part.key] ?? [];
        const implied = own.length === 0 ? impliedPositions(part, shared(left, part)) : [];
        const order = isSkillCard(part.type) ? cardOrder(part.values) : part.values.map((_, at) => at);
        return order.map((at) => ({
            at,
            pressed: own.includes(at),
            implied: implied.includes(at),
            disabled: !own.includes(at) && !allows(group.moves, parts, picks, part, part.values[at]),
        }));
    };
    const heading = (part: Part) => (
        <>
            {partName(part, group.kind)}
            {part.many && <small className="detail">{partHint(part, sizes(left.length > 0 ? left : group.moves, part))}</small>}
        </>
    );
    // the cards of the parts, full size
    const cardSections: FullHandSection[] = parts.filter((part) => isCardLike(part.type)).map((part) => ({
        name: heading(part),
        cards: values(part).map(({at, ...state}) => {
            const {arts, label} = valueTile(part.values[at], part.type, table, part.key, group.kind);
            return {art: arts[0] ?? null, label, ...state, onClick: () => toggle(part, at)};
        }),
    })).filter((section) => section.cards.some((card) => card.art));
    // a send from the full size view closes it first
    const buttons = (before?: () => void) => (
        <>
            <button type="button" className="primary" disabled={done.length !== 1} onClick={() => {
                if (done.length === 1) {
                    before?.();
                    onMove(done[0]);
                }
            }}>
                {title}
            </button>
            <button type="button" className="link"
                    disabled={Object.values(positions).every((own) => own.length === 0)}
                    onClick={clear}>
                Clear
            </button>
        </>
    );
    return (
        <div className="parts-widget">
            {parts.map((part) => {
                // cards and tokens lie as tiles, one without an image too; anything else is a row
                const asTiles = isCardLike(part.type);
                return (
                    <div key={part.key} className="part" role="group" aria-label={partName(part, group.kind)}>
                        <p className="part-name">{heading(part)}</p>
                        <div className={asTiles ? 'picker' : 'chips'}>
                            {values(part).map(({at, pressed, implied, disabled}) => {
                                const {arts, label} = valueTile(part.values[at], part.type, table, part.key, group.kind);
                                return (
                                    <button
                                        key={at}
                                        type="button"
                                        className={[asTiles ? 'tile card-pick' : 'chip answer-row', 'part-value', pressed ? 'picked' : '', implied ? 'implied' : ''].filter((name) => name).join(' ')}
                                        aria-pressed={pressed}
                                        aria-label={label}
                                        disabled={disabled}
                                        onClick={() => toggle(part, at)}
                                    >
                                        {asTiles ? arts[0] && <ArtImg art={arts[0]}/> :
                                            <ArtSlot refs={arts} pass={part.values[at] === null}/>}
                                        <span className={asTiles ? 'pick-label' : undefined}>{label}</span>
                                    </button>
                                );
                            })}
                        </div>
                    </div>
                );
            })}
            {done.length > 1 && (
                // the picks name these in full: they differ in what a shape picks next
                <div className="chips part-moves">
                    {done.map((move, index) => {
                        const label = moveDetail(move, varyingComponents({...group, moves: done}), table) || title;
                        return (
                            <button key={index} type="button" className="chip answer-row" aria-label={label}
                                    title={moveSentence(move, table)} onClick={() => onMove(move)} {...hoverProps(move)}>
                                <ArtSlot refs={moveArt(move, table)}/>
                                <span>{label}</span>
                            </button>
                        );
                    })}
                </div>
            )}
            <div className="actions">
                {buttons()}
                {cardSections.length > 0 && <FullHand title={title} sections={cardSections} actions={buttons}/>}
            </div>
        </div>
    );
}

function impliedPositions(part: Part, found: { value: unknown } | null): number[] {
    if (!found) {
        return [];
    }
    if (!part.many) {
        // every copy of a card is the value
        return part.values.flatMap((value, at) => (canonical(value) === canonical(found.value) ? [at] : []));
    }
    const wanted = part.many ? (found.value as unknown[]) : [found.value];
    const taken: number[] = [];
    for (const element of wanted) {
        const at = part.values.findIndex((value, position) => !taken.includes(position) && canonical(value) === canonical(element));
        if (at >= 0) {
            taken.push(at);
        }
    }
    return taken;
}

// the cards sorted as a hand lies, none first
function cardOrder(values: unknown[]): number[] {
    const at = values.map((_, position) => position);
    const cards = at.filter((position) => values[position] !== null);
    const sorted = sortedPositions(cards.map((position) => values[position] as SkillCard)).map((index) => cards[index]);
    return [...at.filter((position) => values[position] === null), ...sorted];
}

function isSkillCard(type: TypeRef): boolean {
    return type.t === 'ref' && type.name === 'SkillCard';
}

export interface PickWidgetProps {
    move: Move;
    onSend(event: Answer | null): void;
    // the positions picked from the start
    initial?: number[];
    sendLabel?: string;
    // between the pick's status and its elements
    note?: ReactNode;
    // after Send and Clear
    actions?: ReactNode;
    // under the row of Send, Clear and Full size, by whether anything is picked, e.g. a skill check's Pass
    below?: (anyPicked: boolean) => ReactNode;
    // the positions the server holds for the player, each marked on its tile with markLabel; Send takes other picks only
    marked?: number[];
    markLabel?: string;
}

export function PickWidget({move, onSend, initial = [], sendLabel = 'Send', note, actions, below, marked = [], markLabel}: PickWidgetProps) {
    const table = useTable();
    const pick = move.pick!;
    const elements = pickElements(pick);
    // the pending input's picker of ships holds the ships picked on the board, and a click here picks them there too
    const synced = useContext(BoardPicks) && pick.kind === 'ShipPick';
    const boardShips = useSelection((state) => state.pickedShips);
    const [own, setOwn] = useState<number[]>(initial);
    const picked = synced ? boardShips.map((id) => elements.indexOf(id)).filter((position) => position >= 0) : own;
    const setPicked = synced
        ? (positions: number[]) => useSelection.getState().setPickedShips(positions.map((position) => elements[position] as number))
        : setOwn;
    const cards = pick.kind === 'SkillCardPick' ? (elements as SkillCard[]) : null;
    const order = cards ? sortedPositions(cards) : elements.map((_, position) => position);
    const strength = cards ? picked.reduce((sum, position) => sum + cards[position].value, 0) : 0;
    const minStrength = pick.kind === 'SkillCardPick' ? pick.minStrength : 0;
    const unchanged = marked.length > 0 && marked.length === picked.length && marked.every((position) => picked.includes(position));
    const ok = picked.length >= pick.min && picked.length <= pick.max && strength >= minStrength && !unchanged;
    const toggle = (position: number) => {
        if (picked.includes(position)) {
            setPicked(picked.filter((candidate) => candidate !== position));
        } else if (picked.length < pick.max) {
            setPicked([...picked, position]);
        }
    };
    const ordered = 'ordered' in pick && pick.ordered;
    const group = groupMoves([move])[0];
    const title = groupTitle(group, table);
    const status = (
        <>
            {pickName(pick)}: {pickHint(pick)}
            <span className={ok ? 'count-ok' : 'count-off'}>
                {' · '}
                {picked.length} picked
                {minStrength > 0 && `, strength ${strength} of ${minStrength}`}
            </span>
        </>
    );
    // a send from the full size view closes it first
    const buttons = (before?: () => void) => (
        <>
            <button type="button" className="primary" disabled={!ok} onClick={() => {
                before?.();
                onSend(fillPick(move, picked.map((position) => elements[position])));
            }}>
                {sendLabel}
            </button>
            <button type="button" className="link" disabled={picked.length === 0} onClick={() => setPicked([])}>
                Clear
            </button>
            {actions}
        </>
    );
    // the cards to pick, full size; ships are on the board
    const fullCards = pick.kind === 'ShipPick' ? [] : order.map((position) => {
        const {arts, label} = valueTile(elements[position], pickType(pick), table, pick.component ?? '');
        const mark = marked.includes(position) ? markLabel : undefined;
        return {
            art: arts[0] ?? null,
            label: mark ? `${label} · ${mark}` : label,
            pressed: picked.includes(position),
            order: ordered && picked.includes(position) ? picked.indexOf(position) + 1 : undefined,
            onClick: () => toggle(position),
        };
    });
    return (
        <div className="pick-widget">
            <p className="group-title">
                <TitleWords title={title} kind={group.kind}/>
                {(() => {
                    const detail = moveDetail({
                        ...move,
                        pick: null
                    }, shownComponents(move).filter((name) => name !== pick.component), table);
                    return detail && detail !== 'Pass' ? <small className="detail">{detail}</small> : null;
                })()}
            </p>
            <p className="constraint">{status}</p>
            {note}
            <div className="picker">
                {order.map((position) => {
                    const element = elements[position];
                    const at = picked.indexOf(position);
                    const {arts: [art], label} = valueTile(element, pickType(pick), table, pick.component ?? '');
                    const mark = marked.includes(position) ? markLabel : undefined;
                    return (
                        <button
                            key={position}
                            type="button"
                            className={['tile', 'card-pick', at >= 0 ? 'picked' : '', mark ? 'marked' : ''].join(' ').trim()}
                            aria-pressed={at >= 0}
                            aria-label={mark ? `${label}: ${mark}` : label}
                            onClick={() => toggle(position)}
                        >
                            {art && <ArtImg art={art}/>}
                            <span className="pick-label">{label}</span>
                            {ordered && at >= 0 && <b className="order">{at + 1}</b>}
                            {mark && <b className="pick-mark">{mark}</b>}
                        </button>
                    );
                })}
            </div>
            <div className="actions">
                {buttons()}
                {fullCards.some((card) => card.art) && (
                    <FullHand title={title} heading={<TitleWords title={title} kind={group.kind}/>} detail={status} actions={buttons}
                              sections={[{cards: fullCards}]}/>
                )}
            </div>
            {below && <div className="pick-below">{below(picked.length > 0)}</div>}
        </div>
    );
}

function pickType(pick: Pick): TypeRef {
    switch (pick.kind) {
        case 'SkillCardPick':
            return {t: 'ref', name: 'SkillCard', nullable: false};
        case 'QuorumCardPick':
            return {t: 'enum', name: 'QuorumCard', nullable: false};
        case 'CrisisCardPick':
            return {t: 'enum', name: 'CrisisCard', nullable: false};
        case 'ShipPick':
            return {t: 'int', role: 'ship', nullable: false};
    }
}

function isCardLike(type: TypeRef): boolean {
    return isSkillCard(type) || (type.t === 'enum' && ((CARD_ENUMS as readonly string[]).includes(type.name ?? '') || /Damage$/.test(type.name ?? '')));
}

function valueTile(value: unknown, type: TypeRef, table: ReturnType<typeof useTable>, name: string, kind?: string | null): {
    arts: ArtRef[];
    label: string
} {
    if (value === null || value === undefined) {
        return {arts: [], label: partLabels(kind, name)?.none ?? 'none'};
    }
    if (isSkillCard(type)) {
        const art = skillCardArt(value as SkillCard);
        return {arts: art ? [art] : [], label: skillCardLabel(value as SkillCard)};
    }
    const arts = partValueArt(value, name, type, table);
    if (type.t === 'enum' && typeof value === 'string') {
        return {arts, label: partLabels(kind, name)?.values?.[value] ?? constantLabel(type.name ?? '', value)};
    }
    return {arts, label: componentValueLabel(name, value, type, table)};
}
