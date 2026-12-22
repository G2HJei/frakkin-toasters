// The game clock's words: how long a game has run, as hours, minutes and seconds, with the days in front once it has
// run for one ("2 days, 3:04:05": a game played over days), and when something happened.

const SECOND = 1000;
const MINUTE = 60;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

export function clockHeading(ended: boolean): string {
  return ended ? 'Game lasted' : 'Game time';
}

export function gameTime(milliseconds: number): string {
  const { days, hours, minutes, seconds } = parts(milliseconds);
  const clock = `${hours}:${twoDigits(minutes)}:${twoDigits(seconds)}`;
  return days > 0 ? `${days} ${days === 1 ? 'day' : 'days'}, ${clock}` : clock;
}

// the same for a <time> element's machine-readable duration
export function isoDuration(milliseconds: number): string {
  const { days, hours, minutes, seconds } = parts(milliseconds);
  return `P${days > 0 ? `${days}D` : ''}T${hours}H${minutes}M${seconds}S`;
}

// what each player of a live game has for the whole of it ("30 minutes", "2 hours")
export function playerTime(minutes: number): string {
  const [count, unit] = minutes < MINUTE ? [minutes, 'minute'] : [minutes / MINUTE, 'hour'];
  return `${count} ${unit}${count === 1 ? '' : 's'}`;
}

// how long someone takes to respond, in its two largest units ("1 day 4 hours", "12 minutes")
export function responseTime(milliseconds: number): string {
  return (
    largestUnits(milliseconds)
      .map(([count, unit]) => `${count} ${unit}${count === 1 ? '' : 's'}`)
      .join(' ') || 'less than a minute'
  );
}

// the two largest units of a time, without an empty one: none under a minute
export function largestUnits(milliseconds: number): [number, string][] {
  const { days, hours, minutes } = parts(milliseconds);
  const units: [number, string][] = days > 0 ? [[days, 'day'], [hours, 'hour']] : [[hours, 'hour'], [minutes, 'minute']];
  return units.filter(([count]) => count > 0);
}

// how long ago something happened, in its largest whole unit ("3 hours ago"), for the games' lists
export function timeAgo(milliseconds: number): string {
  const { days, hours, minutes } = parts(milliseconds);
  const [count, unit] = days > 0 ? [days, 'day'] : hours > 0 ? [hours, 'hour'] : [minutes, 'minute'];
  return count === 0 ? 'just now' : `${count} ${unit}${count === 1 ? '' : 's'} ago`;
}

// the time of day in the viewer's own zone, as hours and minutes ("13:45"), for the log's steps
export function timeOfDay(iso: string): string {
  const date = new Date(iso);
  return `${twoDigits(date.getHours())}:${twoDigits(date.getMinutes())}`;
}

// the same with its date, for a hover: a game can last for days
export function dateAndTime(iso: string): string {
  return new Date(iso).toLocaleString();
}

function parts(milliseconds: number) {
  const total = Math.max(0, Math.floor(milliseconds / SECOND));
  return {
    days: Math.floor(total / DAY),
    hours: Math.floor((total % DAY) / HOUR),
    minutes: Math.floor((total % HOUR) / MINUTE),
    seconds: total % MINUTE,
  };
}

function twoDigits(value: number): string {
  return String(value).padStart(2, '0');
}
