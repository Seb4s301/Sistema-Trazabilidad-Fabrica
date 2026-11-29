import { Component } from '@angular/core';
import { AuthService } from '../../core/auth.service';

@Component({
    selector: 'app-sidebar',
    templateUrl: './sidebar.component.html',
    styleUrls: ['./sidebar.component.scss'],
    standalone: false
})
export class SidebarComponent {


  constructor(public authService: AuthService) {}

  logout(): void {
    this.authService.logout();
  }
}
