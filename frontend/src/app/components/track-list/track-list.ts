import { Component, input, output } from '@angular/core';
import { Track } from '../../models/music.models';

@Component({
  selector: 'app-track-list',
  templateUrl: './track-list.html',
  styleUrl: './track-list.css',
})
export class TrackList {
  readonly tracks = input.required<Track[]>();
  readonly pendingFavoriteIds = input<ReadonlySet<number>>(new Set());
  readonly favoriteToggle = output<number>();
}
