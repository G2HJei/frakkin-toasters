import {createContext, type ReactNode, useContext, useRef, useState} from 'react';
import {ArtImg, ArtStrip, CardBack} from '../art/Art';
import {type ArtRef, CARD_ENUMS, characterArt, dieArt, placeArt, skillCardArt} from '../art/images';
import {choiceArt, unique} from '../art/refs';
import {actionArt, isMiracleArt, isNoOp, moveArt, partValueArt, sourceArt} from './answerArt';
import {ArtSlot, NextIcon} from './ArtSlot';
import {CARD_CHOICE_TITLES, componentValueLabel, constantLabel, skillCardLabel, typeLabel} from '../labels/describe';
import {CARD_LEFT_NOTES, TARGET_WORDS} from '../labels/overrides';
import {pauseTitles} from '../labels/pause';
import {partArt, Words} from '../art/Words';
import {sandboxUser, Table, type TableContext, useTable} from '../table/tableContext';
import {sortedPositions} from '../table/skillCards';
import {characterType, enumValues, lineOfSuccession, recordNamed, type TypeRef} from '../wire/schema';
import type {InputProjection, Pick, SkillCard} from '../wire/types';
import {
  type Answer,
  canonical,
  decisionAction,
  elementTarget,
  fillPick,
  groupMoves,
  type Move,
  type MoveGroup,
  moves,
  narrow,
  pickElements,
  type Target,
  varyingComponents
} from './answers';
import {
  answerDetail,
  answeredWhole,
  cardsOrAbility,
  groupTitle,
  moveDetail,
  moveParts,
  moveSentence,
  partHeading,
  partLabels,
  partName,
  sendLabel,
  shownComponents,
  strengthAsk
} from './moveLabels';
import {
  allows,
  distinct,
  fitting,
  boardPartGroup,
  isBoardPart,
  isList,
  optionGroups,
  type Part,
  type PartPicks,
  partsOf,
  partValue,
  picksByPart,
  pickedElements,
  settled,
  shared,
  sizes,
  totals
} from './parts';
import {useChosen, useSelection} from './selection';
import {useTellCardsForCheck} from './cardsForCheck';
import {hoverProps} from './boardAnswers';
import {inBoardOrder, shipsApart, shipsOf, withoutAlike} from './shipsApart';
import {answeringPlayer, handCopies, withCopies} from './handCards';
import {futurePassTitle, togglesToPass, useAutoPass} from './autoPass';
import {type FullCard, FullHand, type FullHandSection} from './FullHand';
import {type AnswerCard, GroupTitle, OneCardPicker, PassHold, PickCount, SaidAbove, TitleWords, useHoldsPass, usePassHeld} from './PickerParts';
import {placedList, placingChoice, placingOption, placingShape} from './placements';
import {PlaceWidget} from './PlaceWidget';
import {useSayCards} from '../table/chat/SayCards';

// the constraints that only say how many cards, which the picker's count says
const COUNTED = /^(DRAW_EXACTLY|MAY_DRAW|DISCARD_EXACTLY|DISCARD_DOWN_TO)_/;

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
    // what is picked on the board as the elements of a picker's part stays pressed in it, the rest narrows the answers
    const partGroup = boardPartGroup(all, picked);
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
    const {shape: open, sole} = openPick(table, picked, picking);
    const shapePlacing = open ? placingShape(open) : null;
    const constraints = input?.kind === 'Decide' ? (input.constraints ?? []).filter((constraint) => constraint !== null && !COUNTED.test(constraint)) : [];
    // the answers listed, or the pick open, name their ships apart
    const apart = shipsApart(table, shipsOf(open ? [open] : left));
    // a player's toggles only, as an observer is never asked
    const answersFor = sandboxUser(table) || table.game?.viewer?.kind === 'PlayerViewer';
    const toggles = answersFor ? togglesToPass(input, modes) : [];
    const future = toggles.length > 0 ? {toggles, checked: passForGood, setChecked: setPassForGood} : null;
    const solePasses = sole ? passesAmong(left, table) : [];
    const passes = solePasses.length > 0 ? solePasses.map((move, index) => <PassButton key={index} move={move} onMove={send}/>) : undefined;
    return (
        <Table.Provider value={apart}>
        <FuturePass.Provider value={future}>
        <SaidAbove.Provider value={pauseTitles(input, table)}>
        <PassHold>
        <div className="answers" role="group" aria-label="answers">
            {constraints.length > 0 &&
                <p className="constraint">{constraints.map((constraint) => constantLabel('EventConstraint', constraint)).join(', ')}</p>}
            {(picking || picked.length > 0) && <SelectionBar none={!picking && left.length === 0}/>}
            <BoardPicks.Provider value={true}>
            {open && shapePlacing ? (
                <>
                    <PlaceWidget key={`shape:${open.event?.kind}`} title={groupTitle(groupMoves([open])[0], table)} placing={shapePlacing}
                                 sendLabel={sendLabel(open.event?.kind)}
                                 onSend={(placed) => send(open, fillPick(open, placedList(shapePlacing, placed)))}/>
                    {passes}
                </>
            ) : open ? (
                <PickWidget move={open} onSend={(event) => send(open, event)} below={passes}/>
            ) : placing ? (
                <PlaceWidget key="choice" title={groupTitle(groupMoves(all)[0], table)} placing={placing} sendLabel={sendLabel(all[0]?.event?.kind)}
                             onSend={(placed) => {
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
        </PassHold>
        </SaidAbove.Provider>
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
 * A Pass, with "Auto-pass in the future" on the input's own: a box beside the button, not in it, so checking it never
 * sends the Pass.
 */
function PassRow({children}: { children: ReactNode }) {
    const future = useContext(FuturePass);
    const held = usePassHeld();
    if (!future) {
        return children;
    }
    return (
        <div className="pass-row">
            {children}
            <label className="auto-pass-future" title={futurePassTitle(future.toggles)}>
                <input type="checkbox" checked={future.checked} disabled={held} onChange={(event) => future.setChecked(event.target.checked)}/>
                <span>Auto-pass<br/>in the future</span>
            </label>
        </div>
    );
}

/** A Pass among the answers. Disabled, with its "Auto-pass in the future", while a picker beside it holds a pick. */
function PassButton({move, detail, onMove}: { move: Move; detail?: string; onMove(move: Move): void }) {
    const table = useTable();
    const sendPass = usePassSender(onMove);
    const held = usePassHeld();
    const label = detail ? `Pass: ${detail}` : 'Pass';
    return (
        <PassRow>
            <button type="button" className="option answer-row pass" aria-label={label} disabled={held}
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

const passesAmong = (left: Move[], table: TableContext) => groupMoves(left).flatMap((group) => passesOf(group, table));

/**
 * The shape whose picker is open: the one the player opened, or a decision's only thing to do but pass (`sole`), e.g. a
 * skill check's play of cards, a discard or cards to put back, whose picker opens at once. Not one of ships, which opens
 * with its answer.
 */
export function openPick(table: TableContext, picked: Target[], picking: Move | null): { shape: Move | null; sole: boolean } {
    const input = table.game?.input;
    if (picking || input?.kind !== 'Decide') {
        return {shape: picking, sole: false};
    }
    const left = withoutAlike(narrow(moves(input), picked), table);
    const passes = passesAmong(left, table);
    const plays = left.filter((move) => !passes.includes(move));
    const sole = plays.length === 1 && !!plays[0].pick && plays[0].pick.kind !== 'ShipPick';
    return {shape: sole ? plays[0] : null, sole};
}

function SelectionBar({none}: { none: boolean }) {
    return (
        <div className="selection-bar">
            {none && <span className="muted">Nothing fits these picks</span>}
            <button type="button" className="link" onClick={() => useSelection.getState().clear()}>
                Back to the answers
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
    const held = usePassHeld();
    const listed = [...new Set(left.map((move) => move.option as number))];
    const passes = (option: number) => left.some((move) => move.option === option && isNoOp(move));
    const options = [...listed.filter((option) => !passes(option)), ...listed.filter(passes)];
    const [open, setOpen] = useState<number | null>(null);
    const common = new Set(choiceArt(table.game?.input?.kind === 'Choose' ? (table.game.input.options ?? []) : []).map((ref) => ref.key));
    const products = productOptions(left);
    const choices = cardChoices(left, table, onMove);
    const fullGroups = optionGroups(left).filter((group) => !choices.some((choice) => choice.group.key === group.key)).flatMap((group) => {
        const cards = cardAnswers(group, varyingComponents(group), table, onMove);
        return cards ? [{title: groupTitle(group, table), cards}] : [];
    });
    return (
        <div className="options">
            {options.map((option) => {
                // options that are a product of their parts, e.g. every pair of damage tokens, are picked part by part
                const product = products.find((candidate) => candidate.options.has(option));
                const choice = product ? undefined : choices.find((candidate) => candidate.options.has(option));
                if (choice) {
                    return choice.first === option ? <CardChoice key={option} group={choice.group} cards={choice.cards}/> : null;
                }
                if (product && product.first === option && product.group.kind && options.length > product.options.size) {
                    const kind = product.group.kind;
                    return <GroupRow key={option} group={product.group}
                                     art={groupArt(product.group.moves.map((move) => moveArt(move, table)))}
                                     onOpen={() => pickKind(kind)}/>;
                }
                if (product) {
                    return product.first === option ? (
                        <div key={option} className="answer-group" data-kind={product.group.kind ?? undefined}>
                            <GroupTitle title={groupTitle(product.group, table)} kind={product.group.kind}/>
                            <PartsWidget group={product.group} parts={product.parts} onMove={onMove}/>
                        </div>
                    ) : null;
                }
                const own = left.filter((move) => move.option === option);
                const action = decisionAction(own[0]);
                if (own[0]?.submits && action) {
                    const expanded = narrowed || open === option;
                    const target = onlyTarget(own, action, table);
                    return (
                        <section key={option} className={`answer-section ${expanded ? 'open' : ''}`.trim()}>
                            <button type="button" className="option answer-row section-head" aria-expanded={expanded}
                                    aria-label={[typeLabel(action), target?.words].filter(Boolean).join(' ')} onClick={() => setOpen(expanded ? null : option)}>
                                <ArtSlot refs={actionArt(own[0])}/>
                                <span>
                                    <TitleWords title={typeLabel(action)} kind={action}/>
                                    {target && <span className="section-target"> {target.word} <ArtStrip refs={target.art}/> {target.name}</span>}
                                </span>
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
                const named = moveArt(move, table);
                const ownArt = named.filter((ref) => !common.has(ref.key));
                const art = ownArt.length > 0 ? ownArt : named.slice(0, 1);
                const pass = isNoOp(move);
                const button = (
                    <button key={option} type="button" className={`option answer-row${pass ? ' pass' : ''}`} disabled={pass && held}
                            aria-label={moveSentence(move, table)} onClick={() => (pass ? sendPass : onMove)(move)} {...hoverProps(move)}>
                        <ArtSlot refs={art} pass={pass}/>
                        <span><Words parts={moveParts(move, {...table, artOf: partArt})}/></span>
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

/** The player every answer of a decision is about ("Give a Skill Card to"). Null where the answers choose one. */
function onlyTarget(own: Move[], action: string, table: ReturnType<typeof useTable>) {
    const word = TARGET_WORDS[action];
    const targets = new Set(own.map((move) => move.event?.targetPlayerNumber));
    const [target] = targets;
    if (!word || targets.size !== 1 || typeof target !== 'number') {
        return null;
    }
    const portrait = characterArt(table.game?.players?.find((player) => player?.number === target)?.character);
    const name = table.playerName(target);
    return {word, name, words: `${word} ${name}`, art: portrait ? [portrait] : []};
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

// the default way to open a group: its kind is picked, so the board lights its targets
const pickKind = (kind: string) => useSelection.getState().pick({type: 'kind', kind});

export function Groups({moves: left, onMove, onRow = onMove, section, onOpen = pickKind, openInPlace = false}: {
    moves: Move[];
    onMove(move: Move): void;
    // an answer a single click picks, where it goes another way than one a picker's button sends
    onRow?(move: Move): void;
    section?: string;
    onOpen?(kind: string): void;
    // opens a group here instead, where the picks don't narrow the answers (the anytime panel)
    openInPlace?: boolean;
}) {
    const table = useTable();
    const [opened, setOpened] = useState<string | null>(null);
    const listed = groupMoves(left);
    const passing = listed.flatMap((group) => passesOf(group, table).map((move) => ({move, title: groupTitle(group, table)})));
    const kinds = listed
        .map((group) => {
            const passes = group.moves.filter((move) => passing.some((pass) => pass.move === move));
            return {group: {...group, moves: group.moves.filter((move) => !passes.includes(move))}, passes};
        })
        .filter(({group}) => group.moves.length > 0);
    const groups = kinds.flatMap(({group, passes}) => cardsOrAbility(group).map((part) => ({
        group: part,
        varying: passes.length > 0 ? varyingComponents({...part, moves: [...passes, ...part.moves]}) : undefined,
    })));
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
                <GroupView group={inPlace.group} varying={inPlace.varying} onMove={onMove} onRow={onRow}/>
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
                    onRow={onRow}
                    untitled={groups.length === 1 && groupTitle(group, table) === section}
                    onOpen={kinds.length > 1 ? () => open(group) : undefined}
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
 * no interrupt card. A draw's counts keep theirs, which they pick among, but where the player may draw nothing. A
 * product passes with its answer that names none of its parts (no interrupt card, beside two "Calculations"), which its
 * picks would send with nothing picked.
 */
function passesOf(group: MoveGroup, table: ReturnType<typeof useTable>): Move[] {
    if (group.kind === 'NoOpEvent') {
        return group.moves;
    }
    const varying = varyingComponents(group);
    const counts = countsComponent(group, varying);
    if (counts) {
        return group.moves.filter((move) => String(move.event?.drawLimit).startsWith('MAY_') && Object.keys(move.event?.[counts] ?? {}).length === 0);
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

function GroupView({group: listed, varying: before, onMove, onRow, untitled = false, onOpen}: {
    group: MoveGroup;
    varying?: string[];
    onMove(move: Move): void;
    onRow(move: Move): void;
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
    const shared = arts[0]?.filter((ref) => !isMiracleArt(ref) && arts.every((refs) => refs.some((candidate) => candidate.key === ref.key))) ?? [];
    const bare = arts.some((refs) => refs.every((ref) => shared.some((candidate) => candidate.key === ref.key)));
    const portrait = shared.filter((ref) => sourceArt(group.kind ?? '').some((source) => source.key === ref.key));
    const ownWithout = (moved: ArtRef[]) => arts.every((refs) => refs.some((ref) => !moved.some((candidate) => candidate.key === ref.key)));
    const varying = before ?? varyingComponents(group);
    const hand = handTiles(group, varying, table);
    const common = hand ? (arts[0]?.filter((ref) => arts.every((refs) => refs.some((candidate) => candidate.key === ref.key))) ?? []) : bare ? (ownWithout(portrait) ? portrait : []) : shared;
    const own = arts.map((refs) => refs.filter((ref) => !common.some((candidate) => candidate.key === ref.key)));
    const place = placeArt(recordNamed(group.kind ?? '')?.location);
    const titled = place && !common.some((ref) => ref.key === place.key) ? [place, ...common] : common;
    const through = (send: (move: Move) => void) => (move: Move) => (move.pick ? useSelection.getState().startPick(move) : send(move));
    const start = through(onRow);
    const finish = through(onMove);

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
    const grid = pools !== null && distinctArt(own);
    const labelOf = (move: Move) => (lone ?? answerDetail(move, varying, table)) || title;
    const choice = counts || product || pools || hand ? null : choiceCards(group, varying, table, finish);
    if (choice) {
        return <CardChoice group={group} cards={choice}/>;
    }
    const fullAnswers = cardAnswers(group, varying, table, start);
    return (
        <div className="answer-group" data-kind={group.kind ?? undefined}>
            {!untitled && <GroupTitle title={title} kind={group.kind} art={titled}/>}
            {counts ? (
                <CountsWidget group={group} component={counts} onMove={onMove}/>
            ) : product ? (
                <PartsWidget group={group} parts={parts} onMove={finish} onRow={start}/>
            ) : pools ? (
                <CharacterPools key={picksOf(group.moves)} moves={group.moves} pools={pools} arts={own} grid={grid} labelOf={labelOf} kind={group.kind} onMove={finish}/>
            ) : hand ? (
                <OneCardPicker key={picksOf(group.moves)} look="hand" title={title} heading={<TitleWords title={title} kind={group.kind}/>}
                               sendLabel={sendLabel(group.kind)} counted={countsCards(table.game?.input, group.kind)}
                               cards={hand.map(({move, card}) => ({
                                   move,
                                   art: skillCardArt(card),
                                   label: skillCardLabel(card),
                                   title: moveSentence(move, table),
                                   onClick: () => finish(move)
                               }))}/>
            ) : (
                <>
                    <div className="chips">
                        {group.moves.map((move, index) => {
                            const label = labelOf(move);
                            return (
                                <button key={index} type="button" className="chip answer-row" aria-label={label}
                                        title={moveSentence(move, table)} onClick={() => start(move)} {...hoverProps(move)}>
                                    <ArtSlot refs={own[index]}/>
                                    <span>{label}</span>
                                </button>
                            );
                        })}
                    </div>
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

// a picker's state belongs to the answers it lists: other ones, e.g. fewer once the board narrows them, start it anew
function picksOf(listed: Move[]): string {
    return listed.map((move) => canonical(move.event)).join();
}

// whether the decision asks for a number of cards, which its answers' picker then says
function countsCards(input: InputProjection | null | undefined, kind: string | null): boolean {
    return input?.kind === 'Decide' && input.action === kind && (input.constraints ?? []).some((constraint) => COUNTED.test(constraint ?? ''));
}

/**
 * The characters to choose by their pools, led by one that picks any of them at random: a click picks, and the button
 * under them sends it.
 */
function CharacterPools({moves: listed, pools, arts, grid, labelOf, kind, onMove}: {
    moves: Move[];
    pools: { pool: string; at: number[] }[];
    arts: ArtRef[][];
    grid: boolean;
    labelOf(move: Move): string;
    kind: string | null;
    onMove(move: Move): void;
}) {
    const table = useTable();
    const [picked, setPicked] = useState<number | null>(null);
    const chips = useRef<(HTMLButtonElement | null)[]>([]);
    const die = dieArt(RANDOM_DIE);
    const random = () => {
        const at = Math.floor(Math.random() * listed.length);
        setPicked(at);
        chips.current[at]?.scrollIntoView?.({block: 'nearest', behavior: 'smooth'});
    };
    return (
        <>
            <button type="button" className="option answer-row random-pick" aria-label="Random character"
                    title="Pick one of these characters at random" onClick={random}>
                {die && <ArtImg art={die} className="random-die" preview={false}/>}
                <span>Random character</span>
            </button>
            {pools.map(({pool, at}) => (
                <div key={pool} className="pool" role="group" aria-label={pool}>
                    <p className="pool-name">{pool}</p>
                    <div className={grid ? 'chips card-grid' : 'chips'}>
                        {at.map((index) => {
                            const move = listed[index];
                            const label = labelOf(move);
                            return (
                                <button key={index} type="button" ref={(chip) => { chips.current[index] = chip; }}
                                        className={[grid ? 'chip' : 'chip answer-row', picked === index ? 'picked' : ''].join(' ').trim()}
                                        aria-label={label} aria-pressed={picked === index} title={moveSentence(move, table)}
                                        onClick={() => setPicked(picked === index ? null : index)} {...hoverProps(move)}>
                                    {grid ? <ArtStrip refs={arts[index]}/> : <ArtSlot refs={arts[index]}/>}
                                    <span>{label}</span>
                                </button>
                            );
                        })}
                    </div>
                </div>
            ))}
            <div className="actions pools-actions">
                <button type="button" className="primary" disabled={picked === null} onClick={() => picked !== null && onMove(listed[picked])}>
                    {sendLabel(kind)}
                </button>
            </div>
        </>
    );
}

/**
 * Answers that each name a card of their own, e.g. the destination chosen or the Crisis Card "Caprica" resolves: a
 * click sends the card's answer. Null for anything else, and where a card has no image.
 */
function cardAnswers(group: MoveGroup, varying: string[], table: ReturnType<typeof useTable>, onMove: (move: Move) => void, least = 2): AnswerCard[] | null {
    const record = recordNamed(group.kind ?? '');
    const component = varying
        .map((name) => record?.components.find((candidate) => candidate.name === name))
        .find((candidate) => candidate && isCardLike(candidate.type)
            && new Set(group.moves.map((move) => canonical(move.event?.[candidate.name]))).size === group.moves.length);
    if (!component || group.moves.length < least) {
        return null;
    }
    const cards = group.moves.map((move) => {
        const {arts, label} = valueTile(move.event?.[component.name], component.type, table, component.name);
        return {move, art: arts[0] ?? null, label, title: moveSentence(move, table), onClick: () => onMove(move)};
    });
    return cards.every((card) => card.art) ? cards : null;
}

/**
 * Answers that differ only in cards, each naming one of its own, e.g. the Crisis Card "Religious Visions" resolves and
 * the one that goes to the bottom, also the only one of the cards drawn that may be picked. Null for anything else, as
 * `cardAnswers`.
 */
function choiceCards(group: MoveGroup, varying: string[], table: ReturnType<typeof useTable>, onMove: (move: Move) => void): AnswerCard[] | null {
    const record = recordNamed(group.kind ?? '');
    if (group.moves.length === 1 && cardsLeft(group, table).length > 0) {
        return cardAnswers(group, shownComponents(group.moves[0]), table, onMove, 1);
    }
    const cardsOnly = varying.every((name) => {
        const type = record?.components.find((candidate) => candidate.name === name)?.type;
        return !!type && (isCardLike(type) || ((type.t === 'list' || type.t === 'set') && typeof type.of === 'object' && !!type.of && isCardLike(type.of)));
    });
    return cardsOnly ? cardAnswers(group, varying, table, onMove) : null;
}

/**
 * The cards drawn that none of a choice's options picks, with the reason (`CARD_LEFT_NOTES`): the player saw them all.
 */
function cardsLeft(group: MoveGroup, table: ReturnType<typeof useTable>): FullCard[] {
    const note = CARD_LEFT_NOTES[group.kind ?? ''];
    const components = recordNamed(group.kind ?? '')?.components ?? [];
    const list = components.find(({type}) => isList(type) && typeof type.of === 'object' && !!type.of && isCardLike(type.of));
    if (!note || !list) {
        return [];
    }
    const type = list.type.of as TypeRef;
    const offered = new Set(group.moves.flatMap((move) => components.filter((component) => isCardLike(component.type)).map((component) => move.event?.[component.name])));
    const beside = group.moves[0].event?.[list.name];
    return [...new Set(Array.isArray(beside) ? beside : [])].filter((card) => !offered.has(card)).map((card) => {
        const {arts, label} = valueTile(card, type, table, list.name);
        return {art: arts[0] ?? null, label, title: note, disabled: true, onClick: () => undefined};
    });
}

interface ChoiceCards {
    group: MoveGroup;
    cards: AnswerCard[];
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

export function choiceCardKeys(input: InputProjection | null | undefined, table: ReturnType<typeof useTable>): Set<string> {
    const all = input?.kind === 'Choose' ? moves(input) : [];
    const chosen = cardChoices(withoutAlike(all, table), table, () => undefined)
        .flatMap(({group, cards}) => [...cards, ...cardsLeft(group, table)].map((card) => card.art));
    const picked = productOptions(all).flatMap(({group, parts}) => parts.filter((part) => isCardLike(part.type))
        .flatMap((part) => part.values.flatMap((value) => valueTile(value, part.type, table, part.key, group.kind).arts)));
    return new Set([...chosen, ...picked].flatMap((art) => (art ? [art.key] : [])));
}

/**
 * A choice among cards: one to pick and then send, under what is done with it (`CARD_CHOICE_TITLES`). The cards drawn
 * that he can't pick lie after them (`cardsLeft`).
 */
function CardChoice({group, cards}: { group: MoveGroup; cards: AnswerCard[] }) {
    const table = useTable();
    const title = CARD_CHOICE_TITLES[group.kind ?? ''] ?? groupTitle(group, table);
    return (
        <div className="answer-group card-choice" data-kind={group.kind ?? undefined}>
            <GroupTitle title={title}/>
            <OneCardPicker key={picksOf(group.moves)} look="choice" title={title} sendLabel={sendLabel(group.kind)} cards={cards} left={cardsLeft(group, table)}/>
        </div>
    );
}

/**
 * Answers that differ only in a card of the hand, e.g. the card "Politically Adroit" gives or the value of a Skill Card
 * played, or a list of one card each (an interrupt card): each copy the player holds picks the card's answer. Null for
 * anything else, and for cards some answers may take from the skill check instead.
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

const RANDOM_DIE = 8;

// the pools of character types, as the setup deals them out
const POOLS = ['MILITARY_LEADER', 'POLITICAL_LEADER', 'PILOT', 'SUPPORT', 'CYLON_LEADER'];
const CHARACTER_PICKS = new Set(['SelectCharacterEvent', 'BanCharacterEvent']);
// the title whose line of succession orders each pool: support leads none, and Cylon Leaders are in none
const POOL_TITLES: Record<string, string> = {MILITARY_LEADER: 'ADMIRAL', POLITICAL_LEADER: 'PRESIDENT', PILOT: 'CAG'};

/**
 * The characters to choose from at the start and after an execution, or to ban before, by the type their sheets print,
 * highest in the pool's line of succession first.
 */
function characterPools(group: MoveGroup, varying: string[]): { pool: string; at: number[] }[] | null {
    const component = recordNamed(group.kind ?? '')?.components.find((candidate) => candidate.name === varying[0]);
    if (!CHARACTER_PICKS.has(group.kind ?? '') || varying.length !== 1 || component?.type.t !== 'enum' || component.type.name !== 'Character') {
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
 * has is picked from the start, e.g. the one-color options of a skill set in the Receive Skills step. A click on a key
 * takes one more, and once it has the most an answer leaves it beside the other counts, it goes back to what every
 * answer has. A key no answer has isn't offered. Sent when the counts are one of the answers.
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
    useHoldsPass(canonical(counts) !== canonical(given));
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
                <button type="button" className="primary" disabled={!exact} onClick={() => exact && onMove(exact)}>
                    {typeLabel(group.kind ?? '')}
                </button>
                <button type="button" className="link" disabled={canonical(counts) === canonical(given)}
                        onClick={() => setCounts(given)}>
                    Clear
                </button>
                <span className={`pick-count ${exact ? 'count-ok' : 'count-off'}`}>{total} of {most}</span>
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
 * drawer: each value is open while an answer still fits the picks, and the answer the picks name in full is sent as the
 * engine listed it. A part that every answer left agrees on is implied; answers that differ only in a shape stay to
 * choose from.
 */
function PartsWidget({group, parts: listed, onMove, onRow = onMove}: { group: MoveGroup; parts: Part[]; onMove(move: Move): void; onRow?(move: Move): void }) {
    const table = useTable();
    // the hand's cards with every copy, which pick alike
    const player = answeringPlayer(group.moves[0], table.askedPlayer);
    const parts = listed.map((part) => (isSkillCard(part.type) ? {...part, values: withCopies(part.values, player, table.game)} : part));
    const [local, setPositions] = useState<Record<string, number[]>>({});
    // a part of several elements of the board holds the ones picked there, and a click here picks or lets go of one there
    // too; one of a single ship keeps its pick here, as a pick on the board would narrow the answers under it
    const synced = useContext(BoardPicks);
    const picked = useSelection((state) => state.picked);
    const onBoard = (part: Part) => synced && isBoardPart(part);
    const positions: Record<string, number[]> = Object.fromEntries(
        parts.map((part) => [part.key, onBoard(part) ? pickedElements(part, picked) : (local[part.key] ?? [])]),
    );
    const picks: PartPicks = Object.fromEntries(parts.map((part) => [part.key, (positions[part.key] ?? []).map((at) => part.values[at])]));
    const left = fitting(group.moves, parts, picks);
    const done = settled(group.moves, parts, picks);
    useChosen(done.length === 1 && Object.values(positions).some((own) => own.length > 0) ? done[0] : null);
    const toggle = (part: Part, at: number) => {
        const own = positions[part.key] ?? [];
        const next = own.includes(at) ? own.filter((candidate) => candidate !== at) : part.many ? [...own, at] : [at];
        if (!onBoard(part)) {
            setPositions({...local, [part.key]: next});
            return;
        }
        // the popover beside the last click on the board stays where it is
        const {unpick, pick, anchor} = useSelection.getState();
        own.filter((candidate) => !next.includes(candidate)).forEach((gone) => unpick(elementTarget(part.type, part.values[gone])!));
        next.filter((candidate) => !own.includes(candidate)).forEach((added) => pick(elementTarget(part.type, part.values[added])!, anchor));
    };
    const clear = () => {
        setPositions({});
        parts.filter(onBoard).forEach((part) => (positions[part.key] ?? []).forEach((at) => useSelection.getState().unpick(elementTarget(part.type, part.values[at])!)));
    };
    const title = groupTitle(group, table);
    const takes = totals(group.moves, parts);
    const count = parts.reduce((sum, part) => sum + (part.many ? (positions[part.key] ?? []).length : 0), 0);
    useHoldsPass(Object.values(positions).some((own) => own.length > 0));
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
    const heading = (part: Part) => {
        const said = partHeading(part, part.many ? sizes(left.length > 0 ? left : group.moves, part) : null, group.kind);
        return said && <>{said.words}{said.detail && <small className="detail">{said.detail}</small>}</>;
    };
    const cardSections: FullHandSection[] = parts.filter((part) => isCardLike(part.type)).map((part) => ({
        name: heading(part),
        cards: values(part).map(({at, ...state}) => {
            const {arts, label} = valueTile(part.values[at], part.type, table, part.key, group.kind);
            return {art: arts[0] ?? null, label, ...state, onClick: () => toggle(part, at)};
        }),
    })).filter((section) => section.cards.some((card) => card.art));
    const buttons = (before?: () => void) => (
        <>
            <button type="button" className="primary" disabled={done.length !== 1} onClick={() => {
                if (done.length === 1) {
                    before?.();
                    onMove(done[0]);
                }
            }}>
                {sendLabel(group.kind)}
            </button>
            <button type="button" className="link"
                    disabled={Object.values(positions).every((own) => own.length === 0)}
                    onClick={clear}>
                Clear
            </button>
            {parts.some((part) => part.many) && <PickCount picked={count} most={Math.max(...takes)} ok={count > 0 && takes.has(count)}/>}
        </>
    );
    return (
        <div className="parts-widget">
            {parts.map((part) => {
                const asTiles = isCardLike(part.type);
                const said = heading(part);
                return (
                    <div key={part.key} className="part" role="group" aria-label={partName(part, group.kind)}>
                        {said && <p className="part-name">{said}</p>}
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
                                    title={moveSentence(move, table)} onClick={() => onRow(move)} {...hoverProps(move)}>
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
    initial?: number[];
    sendLabel?: string;
    note?: ReactNode;
    actions?: ReactNode;
    below?: ReactNode;
    // the positions the server holds for the player, each marked on its tile with markLabel; only other picks are sent
    marked?: number[];
    markLabel?: string;
    // how the chat names the cards for a skill check: played now, or promised
    says?: 'PLAYING' | 'PLEDGE';
    // the panel's picker once more, beside the click on the board or a mat: `BARE` where its elements are picked there,
    // which leaves it the count and the buttons
    again?: 'WHOLE' | 'BARE';
}

export function PickWidget({move, onSend, initial = [], sendLabel: sends, note, actions, below, marked = [], markLabel, says = 'PLAYING', again}: PickWidgetProps) {
    const table = useTable();
    const pick = move.pick!;
    const elements = pickElements(pick);
    // the pending input's picker holds what is picked on the board and in the hand, and a click here picks there too
    const synced = useContext(BoardPicks);
    const filled = useSelection((state) => state.filled);
    const [own, setOwn] = useState<number[]>(initial);
    const picked = synced ? filled : own;
    const setPicked = synced ? useSelection.getState().setFilled : setOwn;
    const cards = pick.kind === 'SkillCardPick' ? (elements as SkillCard[]) : null;
    const order = cards ? sortedPositions(cards) : elements.map((_, position) => position);
    const strength = cards ? picked.reduce((sum, position) => sum + cards[position].value, 0) : 0;
    // told once, by the panel's picker
    const forCheck = cards && !again && move.event?.kind === 'PlayCardsIntoSkillCheckEvent' ? picked.map((position) => cards[position]) : null;
    useTellCardsForCheck(forCheck);
    const saying = useSayCards(forCheck ? says : null, forCheck ?? []);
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
    useHoldsPass(picked.length > 0);
    useChosen(synced && ok && picked.length > 0 ? {...move, event: fillPick(move, picked.map((position) => elements[position])), pick: null} : null);
    const ordered = 'ordered' in pick && pick.ordered;
    const group = groupMoves([move])[0];
    const title = groupTitle(group, table);
    const detail = moveDetail({...move, pick: null}, shownComponents(move).filter((name) => name !== pick.component), table);
    const ask = strengthAsk(pick);
    const buttons = (before?: () => void) => (
        <>
            <button type="button" className="primary" disabled={!ok} onClick={() => {
                before?.();
                // first, or the bots would hear it after the cards are in
                saying?.say();
                onSend(fillPick(move, picked.map((position) => elements[position])));
            }}>
                {sends ?? sendLabel(group.kind)}
            </button>
            <button type="button" className="link" disabled={picked.length === 0} onClick={() => setPicked([])}>
                Clear
            </button>
            {minStrength > 0 ? (
                <span className={`pick-count ${ok ? 'count-ok' : 'count-off'}`}>{picked.length} selected, strength {strength} of {minStrength}</span>
            ) : (
                <PickCount picked={picked.length} most={Math.min(pick.max, elements.length)} ok={picked.length >= pick.min && picked.length > 0}/>
            )}
            {actions}
        </>
    );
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
            <GroupTitle title={title} kind={group.kind} detail={detail === 'Pass' ? null : detail}/>
            {ask && <p className="constraint">{ask}</p>}
            {note}
            {again !== 'BARE' && <div className="picker">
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
            </div>}
            {saying?.box}
            <div className="actions">
                {buttons()}
                {again !== 'BARE' && fullCards.some((card) => card.art) && (
                    <FullHand title={title} heading={<TitleWords title={title} kind={group.kind}/>} detail={ask}
                              note={saying?.box} actions={buttons}
                              sections={[{cards: fullCards}]}/>
                )}
            </div>
            {below && <div className="pick-below">{below}</div>}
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
