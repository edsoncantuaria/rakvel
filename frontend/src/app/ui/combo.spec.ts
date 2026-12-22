import { TestBed } from '@angular/core/testing';
import { ComboComponent } from './combo';

describe('rk-combo', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [ComboComponent] }).compileComponents();
  });

  function create() {
    const fixture = TestBed.createComponent(ComboComponent);
    const component = fixture.componentInstance;
    fixture.componentRef.setInput('options', [
      { value: '1', label: 'Alpha', detail: 'First' },
      { value: '2', label: 'Beta', detail: 'Second' },
      { value: '3', label: 'Gamma', detail: 'Third' },
    ]);
    fixture.componentRef.setInput('placeholder', 'Pick one');
    fixture.detectChanges();
    return { fixture, component };
  }

  it('opens the listbox on click and shows a searchable list', () => {
    const { fixture, component } = create();
    const box: HTMLButtonElement = fixture.nativeElement.querySelector('.combo-box');
    expect(box.getAttribute('aria-expanded')).toBe('false');
    box.click();
    fixture.detectChanges();
    expect(box.getAttribute('aria-expanded')).toBe('true');
    expect(fixture.nativeElement.querySelectorAll('.combo-item').length).toBe(3);
    expect(fixture.nativeElement.querySelector('[role="listbox"]')).toBeTruthy();
  });

  it('filters options by label, detail or value', () => {
    const { fixture, component } = create();
    component.open.set(true);
    component.onQuery({ target: { value: 'second' } } as unknown as Event);
    fixture.detectChanges();
    expect(component.filtered().map(o => o.value)).toEqual(['2']);
    component.onQuery({ target: { value: '3' } } as unknown as Event);
    expect(component.filtered().map(o => o.value)).toEqual(['3']);
    component.onQuery({ target: { value: 'zzz' } } as unknown as Event);
    fixture.detectChanges();
    expect(component.filtered()).toEqual([]);
    expect(fixture.nativeElement.querySelector('.combo-empty')).toBeTruthy();
  });

  it('selects an option, emits change and closes', () => {
    const { fixture, component } = create();
    let picked = '';
    let changed = '';
    component.change.subscribe(v => (picked = v));
    component.registerOnChange(v => (changed = v));
    component.open.set(true);
    fixture.detectChanges();
    const items = fixture.nativeElement.querySelectorAll('.combo-item');
    items[1].click();
    fixture.detectChanges();
    expect(component.value()).toBe('2');
    expect(picked).toBe('2');
    expect(changed).toBe('2');
    expect(component.open()).toBe(false);
    expect(component.currentLabel()).toBe('Beta');
  });

  it('supports keyboard navigation, enter selection and escape', () => {
    const { fixture, component } = create();
    component.open.set(true);
    fixture.detectChanges();
    const key = (k: string) => component.onKey(new KeyboardEvent('keydown', { key: k }));
    key('ArrowDown');
    expect(component.active()).toBe(1);
    key('ArrowUp');
    expect(component.active()).toBe(0);
    key('Enter');
    fixture.detectChanges();
    expect(component.value()).toBe('1');
    expect(component.open()).toBe(false);
    component.open.set(true);
    key('Escape');
    expect(component.open()).toBe(false);
  });

  it('renders the placeholder when empty and the label after writeValue', () => {
    const { fixture, component } = create();
    expect(fixture.nativeElement.querySelector('.combo-box').textContent).toContain('Pick one');
    component.writeValue('3');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.combo-box').textContent).toContain('Gamma');
  });
});
