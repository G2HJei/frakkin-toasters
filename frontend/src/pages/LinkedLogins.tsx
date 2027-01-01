import { useSearchParams } from 'react-router';
import { useLinkedLogins, useLinkLogin, useLogins } from '../api/queries';
import { linkError, PROVIDER_NAMES } from '../labels/logins';
import { ProviderIcon } from './ProviderIcon';

/**
 * The server's login providers: the ones that log the user in, and the others to link, which do so from then on whatever
 * their email. Linking goes to the provider and comes back here.
 */
export function LinkedLogins() {
  const providers = useLogins().data?.providers ?? [];
  const linked = useLinkedLogins();
  const link = useLinkLogin();
  const [params] = useSearchParams();
  const error = (linked.error ?? link.error)?.message ?? linkError(params.get('error'));

  if (providers.length === 0) {
    return null;
  }
  return (
    <section id="logins" className="panel form-panel linked-logins" aria-labelledby="logins-title">
      <h2 id="logins-title" className="label">
        Logins
      </h2>
      <p className="muted">Link an account to log in with it, even if its email address is another one.</p>
      {linked.data &&
        providers.map((provider) => {
          const name = PROVIDER_NAMES[provider] ?? provider;
          return (
            <div key={provider} className="linked-login" role="group" aria-label={name}>
              <ProviderIcon provider={provider} />
              <span className="linked-login-name">{name}</span>
              {linked.data.includes(provider) ? (
                <span className="muted">Linked</span>
              ) : (
                <button type="button" disabled={link.isPending} onClick={() => link.mutate(provider)}>
                  Link {name}
                </button>
              )}
            </div>
          );
        })}
      {error && <p className="error">{error}</p>}
    </section>
  );
}
