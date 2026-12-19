import { ArtImg, previewHandlers } from '../../art/Art';
import { titleArt, titleIcon, type ArtRef, type TitleName } from '../../art/images';
import { constantLabel } from '../../labels/describe';

export function TitleBadge({ title }: { title: TitleName }) {
  const art = titleArt(title);
  return <Badge className="title" art={art} icon={titleIcon(title)} label={art?.label ?? constantLabel('Title', title)} />;
}

// The whole badge shows the preview, not just its icon. An icon stands in for the art's image, which still previews.
export function Badge({ className, art, icon, label, round = false }: { className: string; art: ArtRef | null; icon?: string; label: string; round?: boolean }) {
  return (
    <span className={`badge ${className}`} data-motion={`badge:${label}`} {...(art ? previewHandlers(art) : {})}>
      {icon ? <img className="icon" src={icon} alt={label} draggable={false} /> : art && <ArtImg art={art} className={round ? 'round' : ''} preview={false} />}
      {label}
    </span>
  );
}
