export const publicNavigation = [
  { href: '/', en: 'Home', me: 'Početna', icon: 'M3 10.5 12 3l9 7.5V21h-6v-7H9v7H3z' },
  { href: '/jobs', en: 'All jobs', me: 'Svi poslovi', icon: 'M3 7h18v13H3z M8 7V4h8v3 M3 12h18 M10 12v2h4v-2' },
  { href: '/fast-application', en: 'Quick apply', me: 'Brza prijava', icon: 'M13 2 5 14h6l-1 8 9-13h-7z' },
  { href: '/create-cv', en: 'Build a CV', me: 'Napravi CV', icon: 'M6 3h9l4 4v14H6z M14 3v5h5 M9 12h7 M9 16h7' },
  { href: '/about', en: 'About', me: 'O nama', icon: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z M12 11v6 M12 7v1' },
] as const;

export function currentPath(pathname: string) {
  return pathname.replace(/\/+$/, '') || '/';
}

export function isPublicPage(pathname: string) {
  const path = currentPath(pathname);
  return publicNavigation.some((item) => item.href === path) || path === '/confirm-application';
}
