export type View = 'overview' | 'tracks' | 'playlists';

// API DTOs mirror the Java records returned by the backend.
export interface UserDTO {
  id: number;
  username: string;
  email: string | null;
  createdAt: string;
}

export interface TrackDTO {
  id: number;
  title: string;
  durationSeconds: number;
  artistId: number;
  artistName: string;
  albumId: number | null;
  albumTitle: string | null;
  trackNumber: number | null;
  genres: string[];
}

export interface PlaylistOverviewDTO {
  playlistId: number;
  name: string;
  username: string;
  entryCount: number;
  totalDurationSeconds: number;
  lastAddedAt: string | null;
}

export interface FavoriteDTO {
  id: number;
  userId: number;
  audioItemId: number;
  title: string;
  artistName: string;
  createdAt: string;
}

// Small presentation models used by the existing Angular components.
export interface Track {
  id: number;
  title: string;
  artist: string;
  album: string;
  duration: string;
  color: string;
  symbol: string;
  favorite: boolean;
}

export interface Playlist {
  id: number;
  name: string;
  description: string;
  trackCount: number;
  color: string;
  symbol: string;
}
