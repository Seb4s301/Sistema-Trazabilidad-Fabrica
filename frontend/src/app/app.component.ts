import { Component, ChangeDetectionStrategy } from '@angular/core';

@Component({
  selector: 'app-root',
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `<router-outlet></router-outlet>`
})
export class AppComponent {
  title = 'erp-produccion-frontend';
}
