import { useState } from 'react';

/** The provider's own mark, from its brand kit, in public/icons/. */
export function ProviderIcon({ provider }: { provider: string }) {
  const [loaded, setLoaded] = useState(false);
  return (
    <span className={loaded ? 'provider-icon' : 'provider-icon pending'} data-testid={`${provider}-icon`}>
      <img src={`/icons/${provider}.svg`} alt="" onLoad={() => setLoaded(true)} />
    </span>
  );
}
