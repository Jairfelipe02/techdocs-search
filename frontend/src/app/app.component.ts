import { ChangeDetectionStrategy, Component, OnDestroy, effect, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from './core/services/auth.service';
import { RealtimeService } from './core/services/realtime.service';
import { ToastService } from './core/services/toast.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AppComponent implements OnDestroy {
  private readonly realtime = inject(RealtimeService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly toast = inject(ToastService);
  protected readonly connected = this.realtime.connected;
  protected readonly authenticated = this.auth.authenticated;

  /** Las notificaciones en tiempo real solo se abren con una sesión válida. */
  private readonly realtimeSync = effect(() => {
    if (this.authenticated()) {
      this.realtime.connect();
    } else {
      this.realtime.disconnect();
    }
  });

  ngOnDestroy(): void {
    this.realtime.disconnect();
  }

  protected logout(): void {
    this.auth.logout().subscribe({
      complete: () => void this.router.navigate(['/login']),
      error: () => void this.router.navigate(['/login']),
    });
  }
}
