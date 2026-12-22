import { Injectable, signal } from '@angular/core';

export interface ConfirmRequest {
  title: string;
  message: string;
  confirmLabel: string;
  danger?: boolean;
  resolve: (ok: boolean) => void;
}

@Injectable({ providedIn: 'root' })
export class ConfirmStore {

  readonly current = signal<ConfirmRequest | null>(null);

  ask(title: string, message: string, confirmLabel: string, danger = false): Promise<boolean> {
    return new Promise(resolve => {
      this.current.set({ title, message, confirmLabel, danger, resolve });
    });
  }

  answer(ok: boolean) {
    const req = this.current();
    this.current.set(null);
    req?.resolve(ok);
  }
}
