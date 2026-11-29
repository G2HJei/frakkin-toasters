// The cards offered in secret, by the field that is empty when their player plays none: that answer is the pass, and
// only he sees it.
const DECLINED_CARD: Record<string, string> = {
  PoliticalProwessEvent: 'politicalProwessCard',
  ChangeOfPlansEvent: 'changeOfPlansCard',
  DeclareEmergencyEvent: 'declareEmergencyCard',
};

export function isDecline(kind: string | null | undefined, event: Record<string, unknown> | null | undefined): boolean {
  const card = DECLINED_CARD[kind ?? ''];
  return card !== undefined && event !== null && event !== undefined && event[card] === null;
}
