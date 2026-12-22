import { Injectable, signal } from '@angular/core';

export interface Toast {
  id: number;
  kind: 'ok' | 'error' | 'info';
  message: string;
}

let seq = 1;

@Injectable({ providedIn: 'root' })
export class ToastStore {

  readonly toasts = signal<Toast[]>([]);

  ok(message: string) {
    this.push({ kind: 'ok', message });
  }

  error(message: string) {
    this.push({ kind: 'error', message });
  }

  info(message: string) {
    this.push({ kind: 'info', message });
  }

  dismiss(id: number) {
    this.toasts.update(list => list.filter(t => t.id !== id));
  }

  private push(t: { kind: Toast['kind']; message: string }) {
    const toast: Toast = { id: seq++, ...t };
    this.toasts.update(list => [...list.slice(-3), toast]);
    setTimeout(() => this.dismiss(toast.id), 5200);
  }
}
