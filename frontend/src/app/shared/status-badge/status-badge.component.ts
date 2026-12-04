import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { DocumentStatus } from '../../core/models/document.models';

const LABELS: Record<DocumentStatus, string> = {
  PROCESANDO: 'Procesando…',
  INDEXADO: 'Indexado',
  ERROR: 'Error',
};

@Component({
  selector: 'app-status-badge',
  templateUrl: './status-badge.component.html',
  styleUrl: './status-badge.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StatusBadgeComponent {
  readonly status = input.required<DocumentStatus>();
  protected readonly label = computed(() => LABELS[this.status()]);
}
