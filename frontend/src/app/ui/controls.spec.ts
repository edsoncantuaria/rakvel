import { ComponentFixture, TestBed } from '@angular/core/testing';
import { NumberFieldComponent, SwitchComponent, CheckComponent, RadioComponent } from './controls';

describe('Custom controls', () => {
  describe('rk-number', () => {
    let fixture: ComponentFixture<NumberFieldComponent>;
    let component: NumberFieldComponent;

    beforeEach(async () => {
      await TestBed.configureTestingModule({ imports: [NumberFieldComponent] }).compileComponents();
      fixture = TestBed.createComponent(NumberFieldComponent);
      component = fixture.componentInstance;
      fixture.componentRef.setInput('min', 0);
      fixture.componentRef.setInput('max', 100);
      fixture.componentRef.setInput('stepValue', 5);
      fixture.componentRef.setInput('decimals', 2);
      fixture.detectChanges();
      await fixture.whenStable();
    });

    it('starts formatted with the configured decimals', () => {
      expect(component.value()).toBe(0);
      expect(fixture.nativeElement.querySelector('input').value).toBe('0.00');
    });

    it('steps up and down within min/max bounds', () => {
      component.step(1);
      fixture.detectChanges();
      expect(component.value()).toBe(5);
      component.step(1);
      component.step(1);
      expect(component.value()).toBe(15);
      for (let i = 0; i < 40; i++) component.step(1);
      expect(component.value()).toBe(100);
      for (let i = 0; i < 40; i++) component.step(-1);
      expect(component.value()).toBe(0);
    });

    it('parses comma decimals while typing and clamps out-of-range values', () => {
      const input: HTMLInputElement = fixture.nativeElement.querySelector('input');
      input.dispatchEvent(new Event('focus'));
      input.value = '12,5';
      input.dispatchEvent(new Event('input'));
      expect(component.value()).toBe(12.5);
      expect(input.value).toBe('12,5');
      input.dispatchEvent(new Event('blur'));
      fixture.detectChanges();
      expect(input.value).toBe('12.50');
      input.value = '999';
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
      expect(component.value()).toBe(100);
    });

    it('formats the value on blur and notifies ControlValueAccessor callbacks', () => {
      let changed = 0;
      let touched = 0;
      component.registerOnChange(() => changed++);
      component.registerOnTouched(() => touched++);
      component.writeValue(7);
      fixture.detectChanges();
      expect(component.display()).toBe('7.00');
      component.step(1);
      expect(changed).toBeGreaterThan(0);
      expect(touched).toBeGreaterThan(0);
    });

    it('starts empty/minimum on invalid input', () => {
      const input: HTMLInputElement = fixture.nativeElement.querySelector('input');
      input.dispatchEvent(new Event('focus'));
      input.value = 'abc';
      input.dispatchEvent(new Event('input'));
      expect(component.value()).toBe(0);
    });

    it('disables the step buttons at the limits and exposes the aria label', () => {
      fixture.componentRef.setInput('aria', 'quantity');
      fixture.detectChanges();
      const input: HTMLInputElement = fixture.nativeElement.querySelector('input');
      expect(input.getAttribute('aria-label')).toBe('quantity');
      const buttons: HTMLButtonElement[] = Array.from(fixture.nativeElement.querySelectorAll('button'));
      expect(buttons[0].disabled).toBe(true);
      expect(buttons[1].disabled).toBe(false);
    });
  });

  describe('rk-switch and rk-check', () => {
    it('switch toggles aria-checked and emits through CVA', async () => {
      await TestBed.configureTestingModule({ imports: [SwitchComponent] }).compileComponents();
      const fixture = TestBed.createComponent(SwitchComponent);
      const component = fixture.componentInstance;
      let value = false;
      component.registerOnChange(v => (value = v));
      fixture.detectChanges();
      const button: HTMLButtonElement = fixture.nativeElement.querySelector('button');
      expect(button.getAttribute('role')).toBe('switch');
      expect(button.getAttribute('aria-checked')).toBe('false');
      button.click();
      fixture.detectChanges();
      expect(component.value()).toBe(true);
      expect(value).toBe(true);
      expect(button.getAttribute('aria-checked')).toBe('true');
      fixture.componentRef.setInput('aria', 'Active');
      fixture.detectChanges();
      expect(button.getAttribute('aria-label')).toBe('Active');
    });

    it('switch ignores clicks while disabled', async () => {
      await TestBed.configureTestingModule({ imports: [SwitchComponent] }).compileComponents();
      const fixture = TestBed.createComponent(SwitchComponent);
      const component = fixture.componentInstance;
      component.setDisabledState(true);
      fixture.detectChanges();
      (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
      expect(component.value()).toBe(false);
    });

    it('checkbox toggles and supports writeValue coercion', async () => {
      await TestBed.configureTestingModule({ imports: [CheckComponent] }).compileComponents();
      const fixture = TestBed.createComponent(CheckComponent);
      const component = fixture.componentInstance;
      component.writeValue(true);
      fixture.detectChanges();
      const button: HTMLButtonElement = fixture.nativeElement.querySelector('button');
      expect(button.getAttribute('role')).toBe('checkbox');
      expect(button.getAttribute('aria-checked')).toBe('true');
      expect(button.querySelector('svg')).toBeTruthy();
      button.click();
      fixture.detectChanges();
      expect(component.value()).toBe(false);
      expect(button.querySelector('svg')).toBeFalsy();
    });
  });

  describe('rk-radio', () => {
    it('emits picked only when not disabled', async () => {
      await TestBed.configureTestingModule({ imports: [RadioComponent] }).compileComponents();
      const fixture = TestBed.createComponent(RadioComponent);
      const component = fixture.componentInstance;
      let picks = 0;
      component.picked.subscribe(() => picks++);
      fixture.componentRef.setInput('aria', 'HIGH');
      fixture.componentRef.setInput('checked', true);
      fixture.detectChanges();
      const button: HTMLButtonElement = fixture.nativeElement.querySelector('button');
      expect(button.getAttribute('role')).toBe('radio');
      expect(button.getAttribute('aria-checked')).toBe('true');
      expect(button.getAttribute('aria-label')).toBe('HIGH');
      button.click();
      expect(picks).toBe(1);
      fixture.componentRef.setInput('disabled', true);
      fixture.detectChanges();
      button.click();
      expect(picks).toBe(1);
    });
  });
});
