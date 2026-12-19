import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';

// zoom gives fractional scroll offsets, so the end is a few pixels wide
const SLACK = 8;

/**
 * Keeps a scrolling element at its end while what it shows grows, until the user scrolls up. Scrolling back down to
 * the end, or `toBottom`, follows again. `unseen` says that `content` changed since the user scrolled up. `scrollRef`
 * goes on the element that scrolls, `contentRef` on the one inside it that grows, and `content` changes with every new
 * entry.
 */
export function useFollowBottom(content: unknown) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const contentRef = useRef<HTMLDivElement>(null);
  // the observers read the ref, the button the state
  const followingRef = useRef(true);
  const [following, setFollowing] = useState(true);
  const [unseen, setUnseen] = useState(false);
  // where the last scroll left the element, the user's or ours, and how high the content and the element were then
  const lastTop = useRef(0);
  const lastSize = useRef('');

  const follow = useCallback((value: boolean) => {
    followingRef.current = value;
    setFollowing(value);
    if (value) setUnseen(false);
  }, []);

  const toEnd = useCallback(() => {
    const element = scrollRef.current;
    if (!element) return;
    element.scrollTop = element.scrollHeight;
    lastTop.current = element.scrollTop;
    lastSize.current = sizeOf(element);
  }, []);

  const toBottom = useCallback(() => {
    follow(true);
    toEnd();
  }, [follow, toEnd]);

  // What the user opens or closes keeps its place on the screen, and the end is followed only if it is still in view:
  // call it before the change, and what it returns once the change is laid out.
  const keep = useCallback(
    (element: HTMLElement | null) => {
      const scroller = scrollRef.current;
      if (!scroller || !element) return () => {};
      const before = element.getBoundingClientRect().top;
      return () => {
        scroller.scrollTop += element.getBoundingClientRect().top - before;
        lastTop.current = scroller.scrollTop;
        follow(scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight <= SLACK);
      };
    },
    [follow],
  );

  const onScroll = useCallback(() => {
    const element = scrollRef.current;
    if (!element) return;
    const top = element.scrollTop;
    const size = sizeOf(element);
    // the event comes a frame after its scroll, and the end may have moved since (an image loaded, the panels above
    // grew): only a scroll up is the user leaving the end, and not one that comes with another size, which is the
    // browser's (a skill check's lines folded, and the log was shorter for a moment)
    if (element.scrollHeight - top - element.clientHeight <= SLACK) follow(true);
    else if (followingRef.current && size !== lastSize.current) return toEnd();
    else if (top < lastTop.current) follow(false);
    lastTop.current = top;
    lastSize.current = size;
  }, [follow, toEnd]);

  useLayoutEffect(() => {
    if (!followingRef.current) setUnseen(true);
  }, [content]);

  // at every render, before its scroll event: the panels above go and come again as the table shows a line, and the
  // moment the log has their room takes its scroll back to the start, which would read as the user's
  useLayoutEffect(() => {
    if (followingRef.current) toEnd();
  });

  // the height changes without a new entry too: images load, a turn opens or closes, the panels above grow
  useEffect(() => {
    const element = scrollRef.current;
    if (!element || typeof ResizeObserver === 'undefined') return;
    const observer = new ResizeObserver(() => {
      if (followingRef.current) toEnd();
    });
    observer.observe(element);
    if (contentRef.current) observer.observe(contentRef.current);
    return () => observer.disconnect();
  }, [toEnd]);

  return { scrollRef, contentRef, following, unseen, onScroll, toBottom, keep };
}

function sizeOf(element: HTMLElement): string {
  return `${element.scrollHeight} ${element.clientHeight}`;
}
