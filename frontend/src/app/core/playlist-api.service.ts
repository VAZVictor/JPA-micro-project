import { Injectable, Signal } from '@angular/core';
import { httpResource } from '@angular/common/http';
import { API_BASE_URL } from './api.config';
import { PlaylistOverviewDTO } from '../models/music.models';

@Injectable({ providedIn: 'root' })
export class PlaylistApiService {
  forUser(userId: Signal<number | undefined>) {
    return httpResource<PlaylistOverviewDTO[]>(
      () => {
        const id = userId();
        return id === undefined ? undefined : { url: `${API_BASE_URL}/playlists`, params: { userId: id } };
      },
      { defaultValue: [] },
    );
  }
}
