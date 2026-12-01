import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { PageHeading } from './components/page-heading/page-heading';
import { PlaylistCollection } from './components/playlist-collection/playlist-collection';
import { Sidebar } from './components/sidebar/sidebar';
import { TrackList } from './components/track-list/track-list';
import { FavoriteApiService } from './core/favorite-api.service';
import { PlaylistApiService } from './core/playlist-api.service';
import { TrackApiService } from './core/track-api.service';
import { UserApiService } from './core/user-api.service';
import { OverviewPage } from './pages/overview-page/overview-page';
import { Playlist, Track, View } from './models/music.models';

const TRACK_COLORS = ['lavender', 'peach', 'mint', 'butter', 'rose'];
const TRACK_SYMBOLS = ['✳', '☼', '◒', '◉', '✺'];
const PLAYLIST_COLORS = ['playlist-green', 'playlist-blue', 'playlist-orange'];
const PLAYLIST_SYMBOLS = ['◌', '☾', '☀'];

function formatDuration(totalSeconds: number): string {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}:${String(seconds).padStart(2, '0')}`;
}

@Component({
  imports: [PageHeading, PlaylistCollection, Sidebar, TrackList, OverviewPage],
  selector: 'app-root',
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  private readonly userApi = inject(UserApiService);
  private readonly trackApi = inject(TrackApiService);
  private readonly playlistApi = inject(PlaylistApiService);
  private readonly favoriteApi = inject(FavoriteApiService);

  protected readonly activeView = signal<View>('overview');
  protected readonly searchTerm = signal('');
  protected readonly selectedProfileId = signal<number | undefined>(undefined);
  protected readonly favoriteActionError = signal<string | null>(null);
  protected readonly pendingFavoriteIds = signal<ReadonlySet<number>>(new Set());

  protected readonly usersResource = this.userApi.users;
  private readonly tracksResource = this.trackApi.tracks;
  protected readonly users = computed(() => this.usersResource.hasValue() ? this.usersResource.value() : []);
  protected readonly selectedUserId = computed(
    () => this.selectedProfileId() ?? this.users()[0]?.id,
  );
  private readonly playlistsResource = this.playlistApi.forUser(this.selectedUserId);
  private readonly favoritesResource = this.favoriteApi.forUser(this.selectedUserId);
  protected readonly selectedUser = computed(() =>
    this.users().find((user) => user.id === this.selectedUserId()),
  );
  private readonly favorites = computed(() => {
    const userId = this.selectedUserId();
    const favorites = this.favoritesResource.hasValue() ? this.favoritesResource.value() : [];
    return favorites.filter((favorite) => favorite.userId === userId);
  });
  private readonly favoriteTrackIds = computed(() => new Set(this.favorites().map((favorite) => favorite.audioItemId)));

  protected readonly tracks = computed<Track[]>(() =>
    (this.tracksResource.hasValue() ? this.tracksResource.value() : []).map((track, index) => ({
      id: track.id,
      title: track.title,
      artist: track.artistName,
      album: track.albumTitle ?? 'Ohne Album',
      duration: formatDuration(track.durationSeconds),
      color: TRACK_COLORS[index % TRACK_COLORS.length],
      symbol: TRACK_SYMBOLS[index % TRACK_SYMBOLS.length],
      favorite: this.favoriteTrackIds().has(track.id),
    })),
  );
  protected readonly playlists = computed<Playlist[]>(() =>
    (this.playlistsResource.hasValue() ? this.playlistsResource.value() : []).map((playlist, index) => ({
      id: playlist.playlistId,
      name: playlist.name,
      description: `${playlist.username} · ${formatDuration(playlist.totalDurationSeconds)}`,
      trackCount: playlist.entryCount,
      color: PLAYLIST_COLORS[index % PLAYLIST_COLORS.length],
      symbol: PLAYLIST_SYMBOLS[index % PLAYLIST_SYMBOLS.length],
    })),
  );

  protected readonly filteredTracks = computed(() => {
    const term = this.searchTerm().trim().toLocaleLowerCase();
    if (!term) return this.tracks();

    return this.tracks().filter((track) =>
      `${track.title} ${track.artist} ${track.album}`.toLocaleLowerCase().includes(term),
    );
  });
  protected readonly filteredPlaylists = computed(() => {
    const term = this.searchTerm().trim().toLocaleLowerCase();
    if (!term) return this.playlists();

    return this.playlists().filter((playlist) =>
      `${playlist.name} ${playlist.description}`.toLocaleLowerCase().includes(term),
    );
  });

  protected readonly favoriteCount = computed(() => this.favorites().length);
  protected readonly isLoading = computed(() =>
    this.usersResource.isLoading()
    || this.tracksResource.isLoading()
    || (this.selectedUserId() !== undefined
      && (this.playlistsResource.isLoading() || this.favoritesResource.isLoading())),
  );
  protected readonly loadError = computed(() => {
    const failures = [
      { error: this.usersResource.error(), label: 'Profile' },
      { error: this.tracksResource.error(), label: 'Tracks' },
      { error: this.playlistsResource.error(), label: 'Playlists' },
      { error: this.favoritesResource.error(), label: 'Favoriten' },
    ];
    const failure = failures.find((candidate) => candidate.error != null);
    return failure ? this.describeError(failure.error, `${failure.label} konnten nicht geladen werden`) : null;
  });
  protected readonly connectionStatus = computed(() =>
    this.loadError() ? 'Verbindung fehlgeschlagen' : this.isLoading() ? 'Verbinde …' : 'SoundVault verbunden',
  );

  protected readonly viewLabel = computed(() => {
    switch (this.activeView()) {
      case 'tracks': return 'Tracks';
      case 'playlists': return 'Playlists';
      default: return 'Übersicht';
    }
  });
  protected readonly pageTitle = computed(() => {
    switch (this.activeView()) {
      case 'tracks': return 'Alle Tracks';
      case 'playlists': return 'Deine Playlists';
      default: return 'Deine Musik. Auf einen Blick.';
    }
  });
  protected readonly pageDescription = computed(() => {
    switch (this.activeView()) {
      case 'tracks': return 'Ein Platz für jeden Song, den du gerne hörst.';
      case 'playlists': return 'Musik für jede Stimmung und jeden Moment.';
      default: return 'Deine Sammlung, deine Playlists – alles an einem Ort.';
    }
  });

  protected setView(view: View): void {
    this.activeView.set(view);
  }

  protected updateSearch(term: string): void {
    this.searchTerm.set(term);
  }

  protected selectProfile(event: Event): void {
    const id = Number((event.target as HTMLSelectElement).value);
    if (this.users().some((user) => user.id === id)) {
      this.selectedProfileId.set(id);
      this.favoriteActionError.set(null);
    }
  }

  protected async toggleFavorite(audioItemId: number): Promise<void> {
    const userId = this.selectedUserId();
    if (userId === undefined || this.pendingFavoriteIds().has(audioItemId)) return;

    this.favoriteActionError.set(null);
    this.pendingFavoriteIds.update((current) => new Set(current).add(audioItemId));
    try {
      if (this.favoriteTrackIds().has(audioItemId)) {
        await this.favoriteApi.remove(userId, audioItemId);
      } else {
        await this.favoriteApi.add(userId, audioItemId);
      }
      if (this.selectedUserId() === userId) this.favoritesResource.reload();
    } catch (error) {
      this.favoriteActionError.set(this.describeError(error, 'Favorit konnte nicht geändert werden'));
    } finally {
      this.pendingFavoriteIds.update((current) => {
        const next = new Set(current);
        next.delete(audioItemId);
        return next;
      });
    }
  }

  private describeError(error: unknown, context: string): string {
    if (!(error instanceof HttpErrorResponse)) return `${context}: Ein unerwarteter Fehler ist aufgetreten.`;
    if (error.status === 0) return `${context}: SoundVault ist nicht erreichbar.`;
    if (error.status === 404) return `${context}: Der angeforderte Eintrag wurde nicht gefunden (404).`;
    if (error.status === 409) return `${context}: Dieser Favorit besteht bereits (409).`;
    return `${context}: SoundVault meldet HTTP ${error.status}.`;
  }
}
