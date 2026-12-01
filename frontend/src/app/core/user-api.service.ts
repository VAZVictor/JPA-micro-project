import { Injectable } from '@angular/core';
import { httpResource } from '@angular/common/http';
import { API_BASE_URL } from './api.config';
import { UserDTO } from '../models/music.models';

@Injectable({ providedIn: 'root' })
export class UserApiService {
  readonly users = httpResource<UserDTO[]>(() => `${API_BASE_URL}/users`, { defaultValue: [] });
}
