import { Component, computed, inject, signal, HostListener } from '@angular/core';
import { RouterLink } from '@angular/router';
import { I18nService } from '../../core/i18n.service';
import { AuthStore } from '../../core/auth.store';
import { MarkComponent } from '../../ui/mark';
import { LangPickerComponent } from '../../ui/flags';
import {  } from 'lucide-angular';
import { IconsModule } from '../../ui/icons.module';
import { toIso } from '../../ui/calendar';

/**
 * Landing: one protagonist — the elevation of one rack street where a
 * pallet received at the dock travels by directed putaway to the suggested
 * position. Static version under prefers-reduced-motion.
 */
@Component({
  selector: 'rk-landing',
  standalone: true,
  imports: [RouterLink, MarkComponent, LangPickerComponent, IconsModule],
  template: `
    <header class="l-top">
      <div class="l-brand">
        <rk-mark [size]="26" />
        <span class="l-name">Rakvel</span>
      </div>
      <div class="l-top-right">
        <rk-lang-picker [current]="i18n.lang()" (choose)="i18n.set($event)" />
        <a routerLink="/login" class="l-signin">{{ i18n.t('auth.login') }}</a>
      </div>
    </header>

    <!-- ==================== HERO: the rack street protagonist ==================== -->
    <section class="hero">
      <div class="hero-copy">
        <p class="l-tagline">{{ i18n.t('land.tagline') }}</p>
        <h1>{{ i18n.t('land.headline') }}</h1>
        <p class="l-sub">{{ i18n.t('land.sub') }}</p>
        <div class="l-cta-row">
          <a routerLink="/login" class="btn btn-primary btn-lg">{{ i18n.t('land.cta') }}</a>
          <span class="tiny muted">{{ i18n.t('land.ctaSub') }}</span>
        </div>
      </div>

      <!-- the protagonist: rack elevation with animated putaway -->
      <figure class="rack-stage" [attr.aria-label]="i18n.t('land.proofStatic')">
        <div class="rack-frame">
          <!-- dock strip -->
          <div class="dock-strip">
            <span class="dock-label mono">{{ i18n.t('land.proofDock') }} D1</span>
            <span class="dock-pallet" [class.gone]="stage() > 0" aria-hidden="true"></span>
          </div>
          <!-- rack street: two uprights, three beams, positions -->
          <div class="rack-street">
            <div class="upright"></div>
            <div class="levels">
              @for (level of levels; track level.i) {
                <div class="level" [style.animation-delay]="level.delay">
                  <span class="level-tag mono">{{ level.code }}</span>
                  <div class="positions">
                    @for (pos of level.positions; track pos.id) {
                      <div class="pos" [class.filled]="pos.filled" [class.target]="pos.id === targetId()"
                        [class.drop]="pos.id === targetId() && stage() === 3">
                        <span class="mono tiny pos-code">{{ pos.id }}</span>
                      </div>
                    }
                  </div>
                  <div class="beam"></div>
                </div>
              }
            </div>
            <div class="upright"></div>
          </div>
          <!-- traveling pallet -->
          @if (stage() >= 1 && stage() <= 2) {
            <div class="travel-pallet" [class.to-rack]="stage() === 2" aria-hidden="true"></div>
          }
        </div>
        <figcaption class="rack-caption">
          <div class="rack-status mono">
            @switch (stage()) {
              @case (0) { <span>{{ i18n.t('land.proofDock') }} → {{ i18n.t('land.proofSuggest') }}:</span> }
              @case (1) { <span class="mono highlight">{{ suggestedId() }}</span> }
              @case (2) { <span>→</span> }
              @case (3) { <span>{{ i18n.t('land.proofDone') }} <strong class="highlight">{{ suggestedId() }}</strong></span> }
            }
          </div>
          <p class="tiny muted">{{ i18n.t('land.proofSub') }}</p>
        </figcaption>
      </figure>
    </section>

    <!-- ==================== FLOW SEGMENTS ==================== -->
    <section class="l-section">
      <h2>{{ i18n.t('land.flowTitle') }}</h2>
      <p class="muted">{{ i18n.t('land.flowSub') }}</p>
      <div class="flow-strip">
        @for (flow of flows; track flow.key) {
          <article class="flow-card label-card">
            <div class="label-body">
              <lucide-icon [name]="flow.icon" size="20" class="flow-icon" aria-hidden="true"/>
              <h3>{{ i18n.t('land.flow.' + flow.key) }}</h3>
              <p class="tiny muted">{{ i18n.t('land.flow.' + flow.key + 'Desc') }}</p>
            </div>
          </article>
          @if (!$last) { <span class="flow-chev" aria-hidden="true">›</span> }
        }
      </div>
    </section>

    <!-- ==================== BILLING MEMORY ==================== -->
    <section class="l-section bill-section">
      <div>
        <h2>{{ i18n.t('land.billTitle') }}</h2>
        <p class="muted">{{ i18n.t('land.billSub') }}</p>
      </div>
      <div class="bill-memo card" role="table">
        <div class="bill-line"><span>{{ i18n.t('land.billLine1') }}</span><span class="mono">R$ 50,00</span></div>
        <div class="bill-line"><span>{{ i18n.t('land.billLine2') }}</span><span class="mono">R$ 210,00</span></div>
        <div class="bill-line"><span>{{ i18n.t('land.billLine3') }}</span><span class="mono">R$ 14,40</span></div>
        <div class="bill-line dim"><span>{{ i18n.t('land.billLine4') }}</span><span class="mono">—</span></div>
        <div class="bill-line total"><span>{{ i18n.t('common.total') }}</span><span class="mono">R$ 274,40</span></div>
        <p class="tiny muted" style="margin:8px 0 0">{{ i18n.t('land.billNote') }}</p>
      </div>
    </section>

    <!-- ==================== API / WEBHOOKS ==================== -->
    <section class="l-section api-section">
      <lucide-icon name="webhook" size="26" class="api-icon" aria-hidden="true"/>
      <div>
        <h2>{{ i18n.t('land.apiTitle') }}</h2>
        <p class="muted">{{ i18n.t('land.apiSub') }}</p>
      </div>
      <code class="mono api-snippet" aria-hidden="true">X-Rakvel-Signature: sha256=3f2a…c41</code>
    </section>

    <!-- ==================== FAQ ==================== -->
    <section class="l-section">
      <h2>{{ i18n.t('land.faqTitle') }}</h2>
      @for (faq of faqs; track faq.q) {
        <details class="faq" (toggle)="onFaq(faq.q)" [open]="openFaq() === faq.q">
          <summary>{{ i18n.t(faq.q) }} <span aria-hidden="true">{{ openFaq() === faq.q ? '−' : '+' }}</span></summary>
          <p class="muted">{{ i18n.t(faq.a) }}</p>
        </details>
      }
    </section>

    <!-- ==================== FINAL CTA ==================== -->
    <section class="l-final">
      <a routerLink="/login" class="btn btn-primary btn-lg">{{ i18n.t('land.cta') }}</a>
    </section>

    <footer class="l-footer">
      <rk-mark [size]="20" />
      <span class="tiny muted">{{ i18n.t('land.footer') }}</span>
    </footer>
  `,
  styles: [`
    .l-top {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 14px 28px;
      max-width: 1200px;
      margin: 0 auto;
      width: 100%;
    }
    .l-brand { display: flex; align-items: center; gap: 9px; }
    .l-name { font-weight: 700; font-size: 17px; letter-spacing: -0.01em; }
    .l-top-right { display: flex; align-items: center; gap: 14px; }
    .l-signin { font-size: 13.5px; font-weight: 600; }

    .hero {
      display: grid;
      grid-template-columns: minmax(300px, 460px) 1fr;
      gap: 48px;
      align-items: center;
      max-width: 1200px;
      margin: 0 auto;
      padding: 40px 28px 72px;
      width: 100%;
    }
    .l-tagline {
      color: var(--beam);
      font-weight: 600;
      font-size: 13px;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      margin: 0 0 12px;
    }
    .hero-copy h1 {
      font-size: clamp(28px, 4vw, 40px);
      line-height: 1.12;
      letter-spacing: -0.02em;
    }
    .l-sub { color: var(--ink-2); font-size: 15.5px; line-height: 1.55; margin: 16px 0 24px; }
    .l-cta-row { display: flex; align-items: center; gap: 14px; flex-wrap: wrap; }

    /* ---------- rack protagonist ---------- */
    .rack-stage { margin: 0; }
    .rack-frame {
      background: var(--surface-hi);
      border: 1px solid var(--line);
      border-radius: var(--r-2);
      padding: 18px 18px 8px;
      position: relative;
    }
    .dock-strip {
      display: flex;
      align-items: center;
      justify-content: space-between;
      background: var(--ground);
      border: 1px dashed var(--line);
      border-radius: var(--r-1);
      padding: 10px 12px;
      margin-bottom: 18px;
      min-height: 40px;
    }
    .dock-label { font-size: 11.5px; color: var(--ink-2); }
    .dock-pallet {
      width: 44px;
      height: 16px;
      background: var(--beam);
      border-radius: 2px;
      transition: opacity var(--t-slow) var(--ease), transform var(--t-slow) var(--ease);
    }
    .dock-pallet.gone { opacity: 0; transform: translateX(30px); }

    .rack-street { display: flex; gap: 0; }
    .upright { width: 14px; background: var(--steel); border-radius: 3px 3px 0 0; }
    .levels { flex: 1; display: flex; flex-direction: column; gap: 8px; padding: 0 10px; }
    .level { position: relative; height: 58px; }
    .level .beam {
      position: absolute;
      left: 0;
      right: 0;
      bottom: 0;
      height: 5px;
      background: var(--beam);
      border-radius: 2px;
    }
    .level-tag {
      position: absolute;
      top: 2px;
      left: 4px;
      font-size: 9px;
      background: var(--tag);
      padding: 1px 5px;
      border-radius: 2px;
      color: var(--ink);
      font-weight: 600;
    }
    .positions {
      position: absolute;
      bottom: 5px;
      left: 4px;
      right: 4px;
      display: flex;
      gap: 6px;
    }
    .pos {
      flex: 1;
      height: 30px;
      background: var(--surface);
      border: 1px solid var(--line-soft);
      border-radius: 2px;
      display: flex;
      align-items: center;
      justify-content: center;
      transition: background var(--t-slow) var(--ease), border-color var(--t-slow) var(--ease);
    }
    .pos-code { font-size: 8px; color: var(--ink-3); }
    .pos.filled { background: var(--steel-soft); }
    .pos.filled .pos-code { color: var(--steel); }
    .pos.target {
      border-color: var(--beam);
      background: var(--beam-soft);
    }
    .pos.drop { background: var(--beam); }
    .pos.drop .pos-code { color: #fff; }

    .travel-pallet {
      position: absolute;
      width: 40px;
      height: 14px;
      background: var(--beam);
      border-radius: 2px;
      left: 26px;
      bottom: 54px;
      transition: transform 700ms var(--ease), bottom 700ms var(--ease), opacity 300ms var(--ease);
    }
    .travel-pallet.to-rack {
      transform: translateX(var(--tx, 180px));
      bottom: var(--by, 150px);
    }
    .rack-caption { margin-top: 12px; }
    .rack-status { font-size: 12px; color: var(--ink-2); min-height: 18px; }
    .highlight { color: var(--beam); font-weight: 700; }

    /* cascade: levels reveal on load */
    .level { opacity: 0; transform: translateY(6px); animation: level-in 400ms var(--ease) forwards; }
    @keyframes level-in { to { opacity: 1; transform: none; } }

    /* ---------- sections ---------- */
    .l-section { max-width: 1200px; margin: 0 auto; padding: 48px 28px; width: 100%; }
    .l-section h2 { font-size: 22px; margin-bottom: 6px; }

    .flow-strip { display: flex; align-items: stretch; gap: 10px; margin-top: 20px; flex-wrap: wrap; }
    .flow-card { flex: 1; min-width: 220px; }
    .flow-icon { color: var(--steel); margin-bottom: 8px; }
    .flow-card h3 { font-size: 15px; margin: 4px 0 6px; }
    .flow-chev {
      align-self: center;
      color: var(--ink-3);
      font-size: 22px;
      padding: 0 2px;
    }

    .bill-section { display: grid; grid-template-columns: 1fr 1fr; gap: 40px; align-items: center; }
    .bill-memo { padding: 18px 20px; }
    .bill-line {
      display: flex;
      justify-content: space-between;
      gap: 16px;
      padding: 9px 0;
      border-bottom: 1px solid var(--line-soft);
      font-size: 13.5px;
    }
    .bill-line.dim { color: var(--ink-3); }
    .bill-line.total { border-bottom: none; font-weight: 700; border-top: 2px solid var(--ink); }

    .api-section {
      display: flex;
      align-items: flex-start;
      gap: 18px;
      background: var(--steel);
      color: #F6F5F2;
      border-radius: var(--r-3);
      margin: 0 auto;
      max-width: 1144px;
      width: calc(100% - 56px);
      padding: 32px;
    }
    .api-section h2 { color: #FFFFFF; }
    .api-section .muted { color: rgba(246,245,242,0.75); }
    .api-icon { color: var(--tag); flex: none; }
    .api-snippet {
      margin-left: auto;
      background: rgba(0,0,0,0.25);
      color: #F2C230;
      padding: 10px 14px;
      border-radius: var(--r-1);
      font-size: 12px;
      white-space: nowrap;
    }

    .faq { border-bottom: 1px solid var(--line-soft); padding: 4px 0; }
    .faq summary {
      cursor: pointer;
      font-weight: 600;
      font-size: 14px;
      padding: 12px 0;
      list-style: none;
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    .faq summary::-webkit-details-marker { display: none; }
    .faq p { margin: 0 0 14px; }

    .l-final { text-align: center; padding: 40px 0 56px; }
    .l-footer {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 10px;
      padding: 22px;
      border-top: 1px solid var(--line);
      background: var(--surface);
    }

    @media (max-width: 960px) {
      .hero { grid-template-columns: 1fr; gap: 32px; }
      .bill-section { grid-template-columns: 1fr; }
      .api-section { flex-direction: column; }
      .api-snippet { margin-left: 0; white-space: normal; overflow-wrap: anywhere; }
    }

    @media (prefers-reduced-motion: reduce) {
      .level { opacity: 1; transform: none; animation: none; }
      .dock-pallet, .travel-pallet, .pos { transition: none; }
    }
  `],
})
export class LandingComponent {

  flows = [
    { key: 'inbound', icon: 'forklift' },
    { key: 'storage', icon: 'boxes' },
    { key: 'outbound', icon: 'truck' },
    { key: 'billing', icon: 'calculator' },
  ];

  faqs = [
    { q: 'land.faq1q', a: 'land.faq1a' },
    { q: 'land.faq2q', a: 'land.faq2a' },
    { q: 'land.faq3q', a: 'land.faq3a' },
    { q: 'land.faq4q', a: 'land.faq4a' },
  ];

  i18n = inject(I18nService);
  auth = inject(AuthStore);

  openFaq = signal<string>('');

  /** Putaway demo stage: 0 dock → 1 suggestion → 2 travel → 3 stored. */
  stage = signal(0);
  suggestedId = signal('SP1-R03-P02-N2-A');

  levels = [
    { i: 3, delay: '250ms', code: 'N3',
      positions: [
        { id: 'N3-A', filled: false }, { id: 'N3-B', filled: true },
        { id: 'N3-C', filled: false }, { id: 'N3-D', filled: false }] },
    { i: 2, delay: '180ms', code: 'N2',
      positions: [
        { id: 'N2-A', filled: true }, { id: 'N2-B', filled: false },
        { id: 'N2-C', filled: false }, { id: 'N2-D', filled: true }] },
    { i: 1, delay: '110ms', code: 'N1',
      positions: [
        { id: 'N1-A', filled: false }, { id: 'N1-B', filled: true },
        { id: 'N1-C', filled: true }, { id: 'N1-D', filled: false }] },
  ];

  targetId = computed(() => this.suggestedId().slice(-4));

  constructor() {
    // Animated sequence: dock → suggestion → travel → stored (static in reduced motion).
    setTimeout(() => this.stage.set(1), 900);
    setTimeout(() => this.stage.set(2), 1700);
    setTimeout(() => this.stage.set(3), 2500);
  }

  @HostListener('window:keydown', ['$event'])
  onKey(e: KeyboardEvent) {
    if (e.key === 'Enter') {
      // Replay the putaway demo when the stage card has focus via keyboard.
      const active = document.activeElement;
      if (active && active.closest('.rack-stage')) {
        this.replay();
      }
    }
  }

  onFaq(q: string) {
    this.openFaq.set(q);
  }

  replay() {
    this.stage.set(0);
    setTimeout(() => this.stage.set(1), 700);
    setTimeout(() => this.stage.set(2), 1400);
    setTimeout(() => this.stage.set(3), 2200);
  }
}
