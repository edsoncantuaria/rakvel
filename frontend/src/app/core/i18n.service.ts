import { Injectable, signal, computed } from '@angular/core';
import { DICTS, LANGS, Lang } from './i18n.dictionaries';

@Injectable({ providedIn: 'root' })
export class I18nService {

  readonly lang = signal<Lang>(this.initial());
  readonly dir = computed(() => 'ltr');

  constructor() {
    document.documentElement.lang = this.lang();
  }

  set(lang: Lang) {
    this.lang.set(lang);
    localStorage.setItem('rakvel.lang', lang);
    document.documentElement.lang = lang;
  }

  /** Translate a key in the current language, falling back to EN. */
  t(key: string): string {
    const dict = DICTS[this.lang()];
    const value = dict[key] ?? DICTS.en[key] ?? key;
    return value;
  }

  tCode(): string {
    return LANGS.find(l => l.id === this.lang())?.code ?? 'EN';
  }

  private initial(): Lang {
    const saved = localStorage.getItem('rakvel.lang') as Lang | null;
    if (saved && DICTS[saved]) return saved;
    const browser = navigator.language.toLowerCase();
    if (browser.startsWith('pt')) return 'pt';
    if (browser.startsWith('es')) return 'es';
    return 'en';
  }
}
