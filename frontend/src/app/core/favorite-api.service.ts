import { HttpClient, httpResource } from '@angular/common/http';
import { Injectable, Signal, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { API_BASE_URL } from './api.config';
import { FavoriteDTO } from '../models/music.models';

@Injectable({ providedIn: 'root' })
export class FavoriteApiService {
  private readonly http = inject(HttpClient);

  forUser(userId: Signal<number | undefined>) {
    return httpResource<FavoriteDTO[]>(
      () => {
        const id = userId();
        return id === undefined ? undefined : `${API_BASE_URL}/users/${id}/favorites`;
      },
      { defaultValue: [] },
    );
  }

  add(userId: number, audioItemId: number): Promise<FavoriteDTO> {
    return firstValueFrom(
      this.http.post<FavoriteDTO>(`${API_BASE_URL}/users/${userId}/favorites`, { audioItemId }),
    );
  }

  remove(userId: number, audioItemId: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`${API_BASE_URL}/users/${userId}/favorites/${audioItemId}`));
  }
}
