import {type ReactNode, useEffect, useRef, useState} from 'react';
import {Link, NavLink, Outlet, useLocation, useNavigate, useNavigationType} from 'react-router';
import {useQueryClient} from '@tanstack/react-query';
import {setTabUser, tabUser} from '../api/devTab';
import {type Me, useLogins, useLogout, useMe} from '../api/queries';
import {useReloadOnNewBuild} from '../live/newBuild';

export const REPOSITORY_URL = 'https://github.com/G2HJei/frakkin-toasters';
// the footer's contact, and the play page's "Join Discord"
export const DISCORD_URL = 'https://discord.gg/Uen76Q3rN';
const FIRST_YEAR = 2026;
const PAGES = [
    {path: '/play', name: 'Play'},
    {path: '/users', name: 'Users'},
    {path: '/statistics', name: 'Statistics'},
    {path: '/roadmap', name: 'Roadmap'},
    {path: '/about', name: 'About'},
];

/** The website's pages: the header, the page and the footer. The table has none of them, a game's room has both. */
export function SiteFrame({children}: { children: ReactNode }) {
    return (
        <div className="site">
            <SiteHeader/>
            <div className="site-main">{children}</div>
            <SiteFooter/>
        </div>
    );
}

export function Site() {
    useReloadOnNewBuild();
    return (
        <SiteFrame>
            <ScrollToTop/>
            <Outlet/>
        </SiteFrame>
    );
}

// The router keeps the window scrolled where the last page was: a page a link opens starts at its top instead, and so
// does the next page of a list (`?page=`). Back and forward are the browser's to restore, and a page opened at an anchor
// scrolls to it itself (the About page).
function ScrollToTop() {
    const {pathname, hash, search} = useLocation();
    const page = new URLSearchParams(search).get('page');
    const navigation = useNavigationType();
    useEffect(() => {
        if (navigation !== 'POP' && !hash) {
            window.scrollTo(0, 0);
        }
    }, [pathname, hash, page, navigation]);
    return null;
}

export function SiteHeader() {
    const me = useMe();
    return (
        <header className="site-header">
            <div className="site-header-inner">
                <Link to="/" className="brand">
                    <img src="/logo.svg" alt=""/>
                    <span>Frakkin Toasters</span>
                </Link>
                {/* the window's width shows one of the two */}
                <nav className="site-nav" aria-label="site">
                    <PageLinks/>
                </nav>
                <SiteMenu/>
                <span className="spacer"/>
                {me.data && <UserMenu me={me.data}/>}
                {me.data === null && (
                    <Link className="button primary" to="/login">
                        Log in
                    </Link>
                )}
            </div>
        </header>
    );
}

function PageLinks({onClick}: { onClick?: () => void }) {
    return PAGES.map(({path, name}) => (
        <NavLink key={path} to={path} onClick={onClick}>
            {name}
        </NavLink>
    ));
}

function SiteMenu() {
    const {open, setOpen, root} = useHeaderMenu();
    return (
        <div className="site-menu" ref={root}>
            <button type="button" className="link site-menu-button" aria-label="Menu" aria-expanded={open}
                    aria-controls="site-menu" onClick={() => setOpen(!open)}>
                <svg viewBox="0 0 18 14" aria-hidden="true">
                    <path d={open ? 'M3 1l12 12M15 1L3 13' : 'M0 1h18M0 7h18M0 13h18'}/>
                </svg>
            </button>
            {/* in the page while closed too, to slide out */}
            <nav id="site-menu" className="header-menu-list" aria-label="site" hidden={!open}>
                <PageLinks onClick={() => setOpen(false)}/>
            </nav>
        </div>
    );
}

/** A menu that a button in the header opens: a press or the focus outside `root`, or Escape, closes it. */
function useHeaderMenu() {
    const [open, setOpen] = useState(false);
    const root = useRef<HTMLDivElement>(null);

    useEffect(() => {
        if (!open) {
            return;
        }
        const away = (event: PointerEvent | FocusEvent) => {
            if (!root.current?.contains(event.target as Node)) {
                setOpen(false);
            }
        };
        const escape = (event: KeyboardEvent) => {
            if (event.key === 'Escape') {
                setOpen(false);
            }
        };
        document.addEventListener('pointerdown', away);
        document.addEventListener('focusin', away);
        document.addEventListener('keydown', escape);
        return () => {
            document.removeEventListener('pointerdown', away);
            document.removeEventListener('focusin', away);
            document.removeEventListener('keydown', escape);
        };
    }, [open]);
    return {open, setOpen, root};
}

function UserMenu({me}: { me: Me }) {
    const {open, setOpen, root} = useHeaderMenu();
    const logout = useLogout();
    const client = useQueryClient();
    const logins = useLogins();
    const navigate = useNavigate();
    const ownUser = tabUser() !== null;

    return (
        <div className="user-menu" ref={root}>
            <button type="button" className="link user-menu-button" aria-expanded={open} aria-controls="user-menu"
                    onClick={() => setOpen(!open)}>
                <span className="user-menu-name">{me.name}</span>
                {ownUser && <span className="user-menu-tab">this tab</span>}
                <svg className="chevron" viewBox="0 0 10 6" aria-hidden="true">
                    <path d="M1 1l4 4 4-4"/>
                </svg>
            </button>
            {open && (
                <div id="user-menu" className="header-menu-list">
                    <Link to={`/users/${me.id}`} onClick={() => setOpen(false)}>
                        Profile
                    </Link>
                    <Link to="/settings" onClick={() => setOpen(false)}>
                        Settings
                    </Link>
                    {/* the dev profile: this tab as another user, the browser's other tabs as they are */}
                    {logins.data?.devLogin && (
                        <button
                            type="button"
                            className="link"
                            onClick={() => {
                                setOpen(false);
                                const name = window.prompt('Log this tab in as')?.trim();
                                if (name) {
                                    setTabUser(name);
                                    void client.invalidateQueries();
                                }
                            }}
                        >
                            Another user in this tab
                        </button>
                    )}
                    {/* a tab with a user of its own logs only itself out */}
                    <button
                        type="button"
                        className="link"
                        onClick={() => {
                            setOpen(false);
                            if (ownUser) {
                                setTabUser(null);
                                void client.invalidateQueries();
                            } else {
                                // home first, which needs no login, or the page would send the logged out user to the login
                                void navigate('/');
                                logout.mutate();
                            }
                        }}
                    >
                        Log out
                    </button>
                </div>
            )}
        </div>
    );
}

export function SiteFooter() {
    const year = new Date().getFullYear();
    const items = [
        <span key="copyright">© {year > FIRST_YEAR ? `${FIRST_YEAR} – ${year}` : FIRST_YEAR}</span>,
        <Link key="about" to="/about">
            About
        </Link>,
        <a key="github" href={REPOSITORY_URL} target="_blank" rel="noreferrer">
            GitHub
        </a>,
        <a key="contact" href={DISCORD_URL} target="_blank" rel="noreferrer">
            Contact
        </a>,
    ];
    return (
        <footer className="site-footer">
            {items.flatMap((item, index) =>
                index === 0
                    ? [item]
                    : [
                        <span key={`separator-${index}`} className="separator" aria-hidden="true">
                –
              </span>,
                        item,
                    ],
            )}
        </footer>
    );
}
