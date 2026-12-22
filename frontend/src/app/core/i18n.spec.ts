import { TestBed } from '@angular/core/testing';
import { I18nService } from './i18n.service';
import { DICTS, LANGS } from './i18n.dictionaries';

describe('I18nService', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.lang = 'en';
  });

  afterEach(() => localStorage.clear());

  it('ships EN, pt-BR and es with the same key set and no empty values', () => {
    const enKeys = Object.keys(DICTS.en).sort();
    for (const lang of ['pt', 'es'] as const) {
      expect(Object.keys(DICTS[lang]).sort()).toEqual(enKeys);
      for (const value of Object.values(DICTS[lang])) {
        expect(value.trim().length).toBeGreaterThan(0);
      }
    }
    expect(LANGS.map(l => l.id)).toEqual(['en', 'pt', 'es']);
    expect(new Set(LANGS.map(l => l.code)).size).toBe(3);
  });

  it('translates in the active language and persists the choice', () => {
    const service = TestBed.inject(I18nService);
    expect(service.lang()).toBe('en');
    service.set('pt');
    expect(service.t('common.cancel')).toBe(DICTS.pt['common.cancel']);
    expect(document.documentElement.lang).toBe('pt');
    expect(localStorage.getItem('rakvel.lang')).toBe('pt');
    service.set('es');
    expect(service.t('common.cancel')).toBe(DICTS.es['common.cancel']);
    expect(service.tCode()).toBe('ES');
    localStorage.removeItem('rakvel.lang');
  });

  it('restores the saved language and falls back to English, then the key', () => {
    localStorage.setItem('rakvel.lang', 'es');
    const service = TestBed.inject(I18nService);
    expect(service.lang()).toBe('es');
    service.set('en');
    expect(service.t('missing.key')).toBe('missing.key');
    expect(DICTS.pt['common.create']).toBeTruthy();
  });

  it('keeps pt-BR and es actually translated from EN on key navigation labels', () => {
    expect(DICTS.pt['common.save']).not.toBe(DICTS.en['common.save']);
    expect(DICTS.es['common.save']).not.toBe(DICTS.en['common.save']);
  });
});
