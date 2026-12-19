export const language = () => localStorage.getItem('language') === 'sr' ? 'sr' : 'en';

export function translate(english: string, serbian: string) {
  return language() === 'sr' ? serbian : english;
}
