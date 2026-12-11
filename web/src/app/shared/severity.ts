import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { SEVERITY_LABEL } from '../core/format';
import { Severity } from '../core/models';

/** A severity as a pill. Colour and the word both carry it, so it reads without colour. */
@Component({
  selector: 'app-severity',
  template: `<span class="pill {{ severity() }}">{{ label() }}</span>`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SeverityPill {
  readonly severity = input.required<Severity>();
  protected readonly label = computed(() => SEVERITY_LABEL[this.severity()]);
}
