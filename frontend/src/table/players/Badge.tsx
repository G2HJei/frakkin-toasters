import { ArtImg, previewHandlers, TargetHint } from '../../art/Art';
import { titleArt, titleIcon, type ArtRef, type TitleName } from '../../art/images';
import { usePiece } from '../../input/boardAnswers';
import type { Piece } from '../../input/pieces';
import { constantLabel } from '../../labels/describe';

export function TitleBadge({ title }: { title: TitleName }) {
  const art = titleArt(title);
  return <Badge className="title" art={art} icon={titleIcon(title)} label={art?.label ?? constantLabel('Title', title)} piece={`title:${title}`} />;
}

export function Badge({ className, art, icon, label, round = false, piece = null }: {
  className: string;
  art: ArtRef | null;
  icon?: string;
  label: string;
  round?: boolean;
  // what the answers call it, where it starts some
  piece?: Piece | null;
}) {
  const { lit, picked, hint, handlers } = usePiece(piece);
  return (
    <span
      className={['badge', className, lit ? 'target' : '', picked ? 'picked' : ''].join(' ').trim()}
      data-motion={`badge:${label}`}
      data-title={piece?.startsWith('title:') ? piece.slice('title:'.length) : undefined}
      {...(art && !lit ? previewHandlers(art) : {})}
      {...handlers}
    >
      {hint && <TargetHint text={hint} html />}
      {icon ? <img className="icon" src={icon} alt={label} draggable={false} /> : art && <ArtImg art={art} className={round ? 'round' : ''} preview={false} />}
      {label}
    </span>
  );
}
