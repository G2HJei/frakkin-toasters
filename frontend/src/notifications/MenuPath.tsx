import type { InstallPart } from '../labels/install';

export function InstallParts({ parts }: { parts: InstallPart[] }) {
  return parts.map((part, index) => (typeof part === 'string' ? <span key={index}>{part}</span> : <MenuPath key={index} steps={part} />));
}

// a way through menus, as one name
export function MenuPath({ steps }: { steps: string[] }) {
  return <strong className="menu-path">{steps.join(' › ')}</strong>;
}
