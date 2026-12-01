import { Component, computed, input, output } from '@angular/core';
import { View } from '../../models/music.models';

@Component({
  selector: 'app-sidebar',
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.css',
})
export class Sidebar {
  readonly activeView = input.required<View>();
  readonly profileName = input('Kein Profil');
  readonly connectionStatus = input('Verbinde …');
  readonly profileInitials = computed(() => this.profileName().slice(0, 2).toUpperCase() || 'SV');
  readonly viewChange = output<View>();
}
