import { Injectable } from '@angular/core';
import { httpResource } from '@angular/common/http';
import { API_BASE_URL } from './api.config';
import { TrackDTO } from '../models/music.models';

@Injectable({ providedIn: 'root' })
export class TrackApiService {
  readonly tracks = httpResource<TrackDTO[]>(() => `${API_BASE_URL}/tracks`, { defaultValue: [] });
}
