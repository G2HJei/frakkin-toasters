import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { animateChanges, compare, GLIDE_DURATION, marksNow, type Told } from './motion';

// jsdom lays nothing out: an element says its box in data-box, "x y width height"
const boxOf = (element: Element) => {
  const [x, y, width, height] = (element.getAttribute('data-box') ?? '0 0 0 0').split(' ').map(Number);
  return { x, y, width, height } as DOMRect;
};

interface Played {
  element: Element;
  // where it starts and ends
  from: Keyframe;
  to: Keyframe;
  delay: number;
  finish(): void;
}

let played: Played[];

beforeEach(() => {
  played = [];
  Element.prototype.animate = function (this: Element, frames: Keyframe[], { delay = 0 }: KeyframeAnimationOptions) {
    let finish = () => {};
    const finished = new Promise<void>((resolve) => (finish = resolve));
    played.push({ element: this, from: frames[0], to: frames[frames.length - 1], delay, finish });
    return { finished } as unknown as Animation;
  } as unknown as Element['animate'];
  Element.prototype.getBoundingClientRect = function (this: Element) {
    return boxOf(this);
  };
  (SVGElement.prototype as SVGGraphicsElement).getBBox = function (this: Element) {
    return boxOf(this);
  };
});

afterEach(() => {
  vi.restoreAllMocks();
  document.body.innerHTML = '';
});

const board = (pieces: string) => `<svg class="board-svg" data-motion-in="board">${pieces}</svg>`;
const ship = (id: number, box: string, inside = '', home = 'RAIDER') =>
  `<g class="ship" data-motion="ship:${id}" data-home="${home}"><image data-art="ShipType/${home}" data-box="${box}"></image>${inside}</g>`;
const pile = (box: string) => `<g data-pile-of="RAIDER"><image data-box="${box}"></image></g>`;
const mat = (player: number, inside: string) => `<article data-motion-in="mat-${player}">${inside}</article>`;
const badge = (label: string) => `<span data-motion="badge:${label}" data-box="10 10 50 20">${label}</span>`;

const NOTHING: Told = { destroyed: new Set(), order: [], flown: [], landing: [], landed: 0 };

function change(from: string, to: string, told: Partial<Told> = {}): number {
  document.body.innerHTML = from;
  const before = marksNow(true);
  // the boards and the mats stay, as they do in the page, and all in them is made anew, which the keys don't mind
  const scopes = new Map([...document.body.children].map((scope) => [scope.getAttribute('data-motion-in'), scope]));
  const next = document.createElement('div');
  next.innerHTML = to;
  const shown = [...next.children].map((scope) => {
    const kept = scopes.get(scope.getAttribute('data-motion-in'));
    kept?.replaceChildren(...scope.children);
    return kept ?? scope;
  });
  document.body.replaceChildren(...shown);
  return animateChanges(compare(before), { ...NOTHING, ...told });
}

const copies = () => [...document.querySelectorAll('.leaving')];

describe('animateChanges', () => {
  it('leaves alone what stays, and glides a piece from where it was at the size it had', () => {
    expect(change(board(ship(1, '10 10 80 50') + ship(2, '200 0 80 50')), board(ship(1, '10 10 80 50') + ship(2, '400 100 40 25')))).toBe(GLIDE_DURATION);

    expect(played).toHaveLength(1);
    expect(played[0].element.getAttribute('data-motion')).toBe('ship:2');
    expect(played[0].from.transform).toBe('translate(-600px, -200px) scale(2, 2)');
    expect(played[0].to.transform).toBe('translate(0px, 0px) scale(1, 1)');
  });

  it('glides a ship out of its pile and back into it, and fades in and out what has none', () => {
    const viper = ship(2, '50 50 80 50', '', 'VIPER');
    change(board(pile('500 500 80 50') + viper), board(pile('500 500 80 50') + ship(1, '100 100 80 50')));

    const [raider, gone] = played;
    expect(raider.from.transform).toBe('translate(400px, 400px) scale(1, 1)');
    expect(gone.element).toBe(copies()[0]);
    expect([gone.from.opacity, gone.to.opacity]).toEqual([1, 0]);

    played = [];
    change(board(pile('500 500 80 50') + ship(1, '100 100 80 50')), board(pile('500 500 80 50')));
    expect(played[0].to.transform).toBe('translate(400px, 400px) scale(1, 1)');
  });

  it("glides a civilian ship out of New Caprica's stack it left, and into the one it joins, before the civilian pile", () => {
    const civilians = '<g data-pile-of="CIVILIAN"><image data-box="900 900 80 50"></image></g>';
    const stack = (size: number) => `<g data-pile-of="PREPARED_CIVILIAN_SHIPS" data-pile-holds="CIVILIAN" data-pile-size="${size}"><image data-box="300 300 80 50"></image></g>`;
    change(board(civilians + stack(2)), board(civilians + stack(1) + ship(7, '100 100 80 50', '', 'CIVILIAN')));

    expect(played[0].element.getAttribute('data-motion')).toBe('ship:7');
    expect(played[0].from.transform).toBe('translate(200px, 200px) scale(1, 1)');

    played = [];
    change(board(civilians + stack(1) + ship(7, '100 100 80 50', '', 'CIVILIAN')), board(civilians + stack(2)));
    expect(played[0].to.transform).toBe('translate(200px, 200px) scale(1, 1)');
  });

  it('bursts a destroyed ship where it was', () => {
    change(board(pile('500 500 80 50') + ship(1, '100 100 80 50')), board(pile('500 500 80 50')), { destroyed: new Set([1]) });

    expect(played).toHaveLength(1);
    expect(played[0].to).toMatchObject({ opacity: 0, transform: 'translate(-84px, -75px) scale(1.6, 1.6)' });
  });

  it('takes the last ship of a pile out of where the pile was', () => {
    change(board(pile('500 500 80 50')), board('<g data-pile-of="RAIDER"></g>' + ship(1, '100 100 80 50')));
    expect(played[0].from.transform).toBe('translate(400px, 400px) scale(1, 1)');
  });

  it('tells a number that changes as one gone and one come, and the same badge of two players apart', () => {
    change(mat(1, badge('Admiral') + badge('5 cards')) + mat(2, ''), mat(1, badge('4 cards')) + mat(2, badge('Admiral')));

    const came = played.filter(({ from }) => from.opacity === 0).map(({ element }) => element);
    expect(came.map((element) => [element.parentElement?.getAttribute('data-motion-in'), element.textContent])).toEqual([
      ['mat-1', '4 cards'],
      ['mat-2', 'Admiral'],
    ]);
  });

  it('counts alike cards of a hand', () => {
    const card = '<span data-motion="card:Repair" data-box="0 0 20 30"></span>';
    change(mat(1, card), mat(1, card + card));
    expect(played.map(({ element }) => [...element.parentElement!.children].indexOf(element))).toEqual([1]);
  });

  it('moves a mark inside another one with it, and only fades what comes and goes there', () => {
    const pilot = (name: string) => `<image data-motion="pilot:${name}" data-box="0 0 50 50"></image>`;
    change(board(ship(1, '10 10 80 50', pilot('APOLLO'))), board(ship(1, '10 10 80 50', pilot('STARBUCK'))));
    expect(played.map(({ from }) => from.opacity)).toEqual([0, 1]);
    // not into the ship, whose glide would take it along
    expect(copies()[0].parentElement?.getAttribute('data-motion-in')).toBe('board');

    played = [];
    change(board(''), board(ship(1, '10 10 80 50', pilot('APOLLO'))));
    expect(played).toHaveLength(1);
    played = [];
    change(board(ship(1, '10 10 80 50', pilot('APOLLO'))), board(''));
    expect(played).toHaveLength(1);
  });

  it('hides in a copy the card that flies off from it', () => {
    const hand = (cards: string) => mat(1, `<p>${cards}</p>`);
    const tile = '<span data-motion="card:Repair" data-box="0 0 20 30"><img data-art="SkillCard/REPAIR"></span>';
    document.body.innerHTML = hand(tile);
    const before = marksNow(true);
    const image = document.querySelector('img')!;
    document.querySelector('p')!.innerHTML = '';
    animateChanges(compare(before), { ...NOTHING, flown: [image] });
    expect(copies()[0].querySelector('img')?.style.visibility).toBe('hidden');
  });

  it('starts the pieces one after another in their order, the last of many soon enough', () => {
    const fleet = (count: number, at: number) => board(Array.from({ length: count }, (_, index) => ship(index + 1, `${at} ${index * 60} 80 50`)).join(''));
    const order = (count: number) => Array.from({ length: count }, (_, index) => `ship:${count - index}`);
    expect(change(fleet(3, 0), fleet(3, 500), { order: order(3) })).toBe(GLIDE_DURATION + 200);
    expect(played.map(({ delay }) => delay)).toEqual([200, 100, 0]);

    expect(change(fleet(24, 0), fleet(24, 500), { order: order(24) })).toBe(GLIDE_DURATION + 1200);
  });

  it('lets all else wait until the pieces and the cards have arrived, but for where a card lands', () => {
    const cards = '<span data-motion="card:Repair" data-box="10 60 20 30"><img></span>';
    const told = { landed: 3000, landing: [] as Element[] };
    document.body.innerHTML = board(ship(1, '0 0 80 50')) + mat(1, badge('5 cards'));
    const before = marksNow(true);
    document.querySelector('.board-svg')!.innerHTML = ship(1, '300 0 80 50');
    document.querySelector('article')!.innerHTML = badge('6 cards') + cards;
    told.landing = [document.querySelector('img')!];

    expect(animateChanges(compare(before), { ...NOTHING, ...told })).toBe(3000);
    expect(played.map(({ element, delay }) => [element.textContent || element.getAttribute('data-motion'), delay])).toEqual([
      ['ship:1', 0],
      ['6 cards', 3000],
      ['card:Repair', 0],
      ['5 cards', 3000],
    ]);
  });

  it('fades out at once what the rest of a panel closed up over', () => {
    const lower = (y: number) => `<span data-motion="badge:CAG" data-box="10 ${y} 50 20"></span>`;
    change(mat(1, badge('Admiral') + lower(40)), mat(1, lower(12)), { landed: 1800 });
    expect(played.map(({ delay }) => delay)).toEqual([0]);
  });

  it('leaves no copy behind, and none that the page could take for a piece', async () => {
    document.body.innerHTML = board(`<g id="area">${ship(1, '100 100 80 50')}</g>`);
    const before = marksNow(true);
    document.querySelector('.ship')!.remove();
    animateChanges(compare(before), { ...NOTHING, destroyed: new Set([1]) });

    const copy = copies()[0];
    expect(copy.parentElement?.id).toBe('area');
    expect([...copy.attributes, ...copy.querySelector('image')!.attributes].map(({ name }) => name).filter((name) => name.startsWith('data-'))).toEqual([]);
    played[0].finish();
    await Promise.resolve();
    await Promise.resolve();
    expect(copies()).toEqual([]);
  });

  it('shows nothing for what went with its whole mat, or what only a popover shows', () => {
    change(mat(1, badge('Cylon')) + board(''), `${board('')}<div class="hover-pop">${mat(2, badge('Cylon'))}</div>`);
    expect(played).toEqual([]);
  });
});
