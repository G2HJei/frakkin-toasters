import type { ReactNode } from 'react';
import type { Layout } from '../layout';

// the screen is 64 by 36, or a phone's; what runs past its bottom is cut off there, as it scrolls
const PICTURES: Record<Layout, ReactNode> = {
  wide: (
    <>
      <Panel x={3} width={9} />
      <Panel x={14} width={9} />
      <Board x={25} width={26} />
      <Panel x={53} width={8} />
    </>
  ),
  sides: (
    <>
      <Panel x={3} width={14} height={13} />
      <Panel x={3} y={18} width={14} height={15} />
      <Board x={19} width={26} />
      <Panel x={47} width={14} />
    </>
  ),
  'zoom-board': (
    <>
      <Panel x={3} width={9} height={13} />
      <Panel x={3} y={18} width={9} height={15} />
      <Board x={14} width={36} height={33} />
      <Panel x={52} width={9} />
      <path className="layout-more" d="M28 26.5l4 4 4-4" />
    </>
  ),
  mobile: (
    <>
      <Board x={24} width={16} />
      <rect className="layout-switch" x="33.5" y="26.5" width="5" height="5" />
    </>
  ),
  stacked: (
    <>
      <Board x={3} width={58} height={19} />
      <Panel x={3} y={24} width={18} height={12} />
      <Panel x={23} y={24} width={18} height={12} />
      <Panel x={43} y={24} width={18} height={12} />
    </>
  ),
};

/**
 * Where a layout puts the board, in the tile's color, and the panels around it. Auto's is the layout it picks now, on a
 * dashed screen.
 */
export function LayoutPicture({ layout, auto }: { layout: Layout; auto: boolean }) {
  const phone = layout === 'mobile';
  return (
    <svg className="layout-picture" viewBox="0 0 64 36" aria-hidden="true">
      {PICTURES[layout]}
      <rect className={auto ? 'layout-screen auto' : 'layout-screen'} x={phone ? 21.5 : 0.5} y="0.5" width={phone ? 21 : 63} height="35" rx="1.5" />
    </svg>
  );
}

interface BoxProps {
  x: number;
  y?: number;
  width: number;
  height?: number;
}

function Panel({ x, y = 3, width, height = 30 }: BoxProps) {
  return <rect className="layout-panel" x={x} y={y} width={width} height={height} />;
}

function Board({ x, y = 3, width, height = 30 }: BoxProps) {
  return <rect className="layout-board" x={x} y={y} width={width} height={height} />;
}
