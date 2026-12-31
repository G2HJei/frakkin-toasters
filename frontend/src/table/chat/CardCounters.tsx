import { useTip } from '../Tip';
import { TALK, type Pledged } from './lines';

const KINDS = ['high', 'mid', 'low'] as const;
// more than a hand holds
const MOST = 10;

export function CardCounters({ label, counts, onChange }: { label: string; counts: Pledged; onChange(counts: Pledged): void }) {
  return (
    <span className="quick-counters" role="group" aria-label={label}>
      {KINDS.map((kind) => (
        <span key={kind} className="quick-counter" role="group" aria-label={`${kind} cards`}>
          <button type="button" aria-label={`one ${kind} card less`} disabled={counts[kind] === 0} onClick={() => onChange({ ...counts, [kind]: counts[kind] - 1 })}>
            −
          </button>
          <Count kind={kind} count={counts[kind]} />
          <button type="button" aria-label={`one ${kind} card more`} disabled={counts[kind] === MOST} onClick={() => onChange({ ...counts, [kind]: counts[kind] + 1 })}>
            +
          </button>
        </span>
      ))}
    </span>
  );
}

function Count({ kind, count }: { kind: (typeof KINDS)[number]; count: number }) {
  const { anchor, tip } = useTip<HTMLSpanElement>(BRACKET_TIPS[kind], { onTap: true });
  return (
    <>
      <span {...anchor}>
        <b>{count}</b> {kind}
      </span>
      {tip}
    </>
  );
}

const BRACKET_TIPS: Record<(typeof KINDS)[number], string> = {
  high: `strength ${TALK.brackets.HIGH} or 6`,
  mid: `strength ${TALK.brackets.MID} or ${TALK.brackets.HIGH - 1}`,
  low: `strength 0 to ${TALK.brackets.MID - 1}`,
};
