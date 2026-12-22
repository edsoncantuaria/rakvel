import { TestBed } from '@angular/core/testing';
import { CalendarComponent, toIso } from './calendar';
import { I18nService } from '../core/i18n.service';

describe('rk-calendar', () => {
  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({ imports: [CalendarComponent] }).compileComponents();
  });

  afterEach(() => localStorage.clear());

  it('formats local dates as yyyy-MM-dd', () => {
    expect(toIso(new Date(2026, 0, 5))).toBe('2026-01-05');
    expect(toIso(new Date(2026, 11, 31))).toBe('2026-12-31');
  });

  it('renders 42 cells and moves months across year boundaries', () => {
    const fixture = TestBed.createComponent(CalendarComponent);
    const component = fixture.componentInstance;
    fixture.componentRef.setInput('value', '2026-01-15');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.cal-day').length).toBe(42);
    const before = component.view();
    component.move(-1);
    expect(component.view().month).toBe(before.month === 0 ? 11 : before.month - 1);
    if (before.month === 0) expect(component.view().year).toBe(before.year - 1);
    component.move(1);
    expect(component.view()).toEqual(before);
  });

  it('picks a single date and clears the second bound', () => {
    const fixture = TestBed.createComponent(CalendarComponent);
    const component = fixture.componentInstance;
    let picked = '';
    component.pick.subscribe(v => (picked = v));
    component.onPick('2026-03-10');
    expect(component.value()).toBe('2026-03-10');
    expect(component.value2()).toBe('');
    expect(picked).toBe('2026-03-10');
  });

  it('picks a range in either chronological order', () => {
    const fixture = TestBed.createComponent(CalendarComponent);
    const component = fixture.componentInstance;
    fixture.componentRef.setInput('range', true);
    let picked = '';
    component.pick.subscribe(v => (picked = v));
    component.onPick('2026-05-10');
    expect(component.value()).toBe('2026-05-10');
    expect(component.value2()).toBe('');
    component.onPick('2026-05-20');
    expect(component.value()).toBe('2026-05-10');
    expect(component.value2()).toBe('2026-05-20');
    expect(picked).toBe('2026-05-20');
    component.onPick('2026-06-01');
    expect(component.value()).toBe('2026-06-01');
    expect(component.value2()).toBe('');
    component.onPick('2026-05-25');
    expect(component.value()).toBe('2026-05-25');
    expect(component.value2()).toBe('2026-06-01');
    expect(component.inRange('2026-05-28')).toBe(true);
    expect(component.inRange('2026-07-01')).toBe(false);
  });

  it('localizes month and weekday labels when the language changes', () => {
    const fixture = TestBed.createComponent(CalendarComponent);
    const component = fixture.componentInstance;
    const i18n = TestBed.inject(I18nService);
    i18n.set('en');
    fixture.detectChanges();
    const english = component.monthLabel();
    i18n.set('pt');
    fixture.detectChanges();
    expect(component.monthLabel()).not.toBe(english);
    expect(component.dowLabels().length).toBe(7);
  });
});
