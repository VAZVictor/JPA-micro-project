import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { API_BASE_URL } from './core/api.config';
import { App } from './app';

const users = [
  { id: 1, username: 'elena', email: 'elena@example.test', createdAt: '2026-11-01T10:00:00' },
  { id: 2, username: 'victor', email: 'victor@example.test', createdAt: '2026-11-01T10:00:00' },
];

const tracks = [
  {
    id: 21,
    title: 'Dreams',
    durationSeconds: 257,
    artistId: 7,
    artistName: 'Fleetwood Mac',
    albumId: 9,
    albumTitle: 'Rumours',
    trackNumber: 1,
    genres: ['Rock'],
  },
  {
    id: 22,
    title: 'Sunset Lover',
    durationSeconds: 237,
    artistId: 8,
    artistName: 'Petit Biscuit',
    albumId: null,
    albumTitle: null,
    trackNumber: null,
    genres: ['Electronic'],
  },
];

const playlistOverview = {
  playlistId: 31,
  name: 'Morgenroutine',
  username: 'elena',
  entryCount: 2,
  totalDurationSeconds: 494,
  lastAddedAt: '2026-11-05T09:00:00',
};

const elenaFavorite = {
  id: 41,
  userId: 1,
  audioItemId: 21,
  title: 'Dreams',
  artistName: 'Fleetwood Mac',
  createdAt: '2026-11-05T09:00:00',
};

const api = API_BASE_URL;

async function startApp() {
  const fixture = TestBed.createComponent(App);
  fixture.detectChanges();

  TestBed.inject(HttpTestingController).expectOne(`${api}/users`).flush(users);
  TestBed.inject(HttpTestingController).expectOne(`${api}/tracks`).flush(tracks);
  await new Promise((resolve) => setTimeout(resolve, 0));
  fixture.detectChanges();

  TestBed.inject(HttpTestingController)
    .expectOne(`${api}/playlists?userId=1`)
    .flush([playlistOverview]);
  TestBed.inject(HttpTestingController)
    .expectOne(`${api}/users/1/favorites`)
    .flush([elenaFavorite]);
  await fixture.whenStable();
  fixture.detectChanges();

  return fixture;
}

describe('App', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads tracks, playlists and favorites from the API', async () => {
    const fixture = await startApp();
    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.textContent).toContain('Dreams');
    expect(compiled.textContent).toContain('Morgenroutine');
    expect(compiled.textContent).toContain('Fleetwood Mac');
    expect(compiled.querySelector('select[aria-label="Profil"]')).not.toBeNull();
    expect(compiled.querySelector('.demo-badge')?.textContent).toContain('elena');
  });

  it('filters API tracks using the existing search', async () => {
    const fixture = await startApp();
    const compiled = fixture.nativeElement as HTMLElement;
    const search = compiled.querySelector<HTMLInputElement>('input[type="search"]');

    if (!search) throw new Error('Search input was not rendered');
    search.value = 'Sunset';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(compiled.textContent).toContain('Sunset Lover');
    expect(compiled.textContent).not.toContain('Dreams');
  });

  it('reloads personal data when the selected user changes', async () => {
    const fixture = await startApp();
    const compiled = fixture.nativeElement as HTMLElement;
    const profile = compiled.querySelector<HTMLSelectElement>('select[aria-label="Profil"]');

    if (!profile) throw new Error('Profile selector was not rendered');
    profile.value = '2';
    profile.dispatchEvent(new Event('change'));
    await new Promise((resolve) => setTimeout(resolve, 0));
    fixture.detectChanges();

    http.expectOne(`${api}/playlists?userId=2`)
      .flush([{ ...playlistOverview, playlistId: 32, name: 'Fokus', username: 'victor' }]);
    http.expectOne(`${api}/users/2/favorites`).flush([]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(compiled.textContent).toContain('Fokus');
    expect(compiled.textContent).not.toContain('Morgenroutine');
  });

  it('creates a favorite through the API and reloads the favorite list', async () => {
    const fixture = await startApp();
    const compiled = fixture.nativeElement as HTMLElement;
    const favoriteButton = compiled.querySelector<HTMLButtonElement>(
      'button[aria-label="Als Favorit markieren: Sunset Lover"]',
    );

    if (!favoriteButton) throw new Error('Favorite action was not rendered');
    favoriteButton.click();
    fixture.detectChanges();

    const createRequest = http.expectOne(`${api}/users/1/favorites`);
    expect(createRequest.request.method).toBe('POST');
    expect(createRequest.request.body).toEqual({ audioItemId: 22 });
    createRequest.flush({
      id: 42,
      userId: 1,
      audioItemId: 22,
      title: 'Sunset Lover',
      artistName: 'Petit Biscuit',
      createdAt: '2026-11-06T09:00:00',
    });

    await new Promise((resolve) => setTimeout(resolve, 0));
    fixture.detectChanges();
    http.expectOne(`${api}/users/1/favorites`).flush([elenaFavorite, {
      id: 42,
      userId: 1,
      audioItemId: 22,
      title: 'Sunset Lover',
      artistName: 'Petit Biscuit',
      createdAt: '2026-11-06T09:00:00',
    }]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(compiled.querySelector('button[aria-label="Favorit entfernen: Sunset Lover"]')).not.toBeNull();
  });

  it('removes a favorite through the API and refreshes the list', async () => {
    const fixture = await startApp();
    const compiled = fixture.nativeElement as HTMLElement;
    const favoriteButton = compiled.querySelector<HTMLButtonElement>(
      'button[aria-label="Favorit entfernen: Dreams"]',
    );

    if (!favoriteButton) throw new Error('Favorite removal action was not rendered');
    favoriteButton.click();
    fixture.detectChanges();

    const removeRequest = http.expectOne(`${api}/users/1/favorites/21`);
    expect(removeRequest.request.method).toBe('DELETE');
    removeRequest.flush(null, { status: 204, statusText: 'No Content' });

    await new Promise((resolve) => setTimeout(resolve, 0));
    fixture.detectChanges();
    http.expectOne(`${api}/users/1/favorites`).flush([]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(compiled.querySelector('button[aria-label="Als Favorit markieren: Dreams"]')).not.toBeNull();
  });

  it('shows an API error when loading the catalogue fails', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    http.expectOne(`${api}/users`).flush('Unavailable', { status: 503, statusText: 'Service Unavailable' });
    http.expectOne(`${api}/tracks`).flush(tracks);
    await new Promise((resolve) => setTimeout(resolve, 0));
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent)
      .toContain('SoundVault');
  });
});
