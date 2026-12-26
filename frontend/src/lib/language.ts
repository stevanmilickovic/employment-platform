export function language(): 'en' | 'me' {
  const selected = localStorage.getItem('language');
  if (selected === 'sr') {
    localStorage.setItem('language', 'me');
    return 'me';
  }
  return selected === 'en' ? 'en' : 'me';
}

export function translate(english: string, montenegrin: string) {
  return language() === 'me' ? montenegrin : english;
}
