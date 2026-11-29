package at.htl.workloads.artist;

import at.htl.error.InvalidRequestException;
import at.htl.model.artist.CreateArtistRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArtistServiceImplTest {

    @Mock
    ArtistRepository artistRepository;

    private ArtistServiceImpl artistService;

    @BeforeEach
    void setUp() {
        artistService = new ArtistServiceImpl(artistRepository, new ArtistMapper());
    }

    @Test
    void createArtistPersistsArtistAndReturnsDto() {
        doAnswer(invocation -> {
            Artist artist = invocation.getArgument(0);
            artist.setId(42L);
            return null;
        }).when(artistRepository).add(any(Artist.class));

        var result = artistService.createArtist(new CreateArtistRequest("Artist", "Austria"));

        var captor = ArgumentCaptor.forClass(Artist.class);
        verify(artistRepository).add(captor.capture());
        assertEquals("Artist", captor.getValue().getName());
        assertEquals("Austria", captor.getValue().getCountry());
        assertEquals(42L, result.id());
        assertEquals("Artist", result.name());
        assertEquals("Austria", result.country());
    }

    @Test
    void createArtistRejectsNullRequestWithoutWriting() {
        assertInvalidArtistRequest(null);
    }

    @Test
    void createArtistRejectsMissingNameWithoutWriting() {
        assertInvalidArtistRequest(new CreateArtistRequest(null, "Austria"));
    }

    @Test
    void createArtistRejectsBlankNameWithoutWriting() {
        assertInvalidArtistRequest(new CreateArtistRequest("   ", "Austria"));
    }

    @Test
    void createArtistRejectsNameLongerThan200CharactersWithoutWriting() {
        assertInvalidArtistRequest(new CreateArtistRequest("a".repeat(201), "Austria"));
    }

    @Test
    void createArtistRejectsCountryLongerThan100CharactersWithoutWriting() {
        assertInvalidArtistRequest(new CreateArtistRequest("Artist", "a".repeat(101)));
    }

    @Test
    void getAllArtistsMapsRepositoryResultsToDtos() {
        var first = new Artist();
        first.setId(1L);
        first.setName("First");
        first.setCountry("Austria");
        var second = new Artist();
        second.setId(2L);
        second.setName("Second");
        second.setCountry(null);
        when(artistRepository.findAll()).thenReturn(List.of(first, second));

        var result = artistService.getAllArtists();

        assertEquals(2, result.size());
        assertEquals(1L, result.get(0).id());
        assertEquals("First", result.get(0).name());
        assertEquals("Austria", result.get(0).country());
        assertEquals(2L, result.get(1).id());
        assertEquals("Second", result.get(1).name());
        assertNull(result.get(1).country());
    }

    @Test
    void getTopArtistsUsesDefaultsForNullArguments() {
        when(artistRepository.findTopArtists(0L, 0, 10)).thenReturn(List.of());

        var result = artistService.getTopArtists(null, null, null);

        assertEquals(List.of(), result);
        verify(artistRepository).findTopArtists(0L, 0, 10);
    }

    @Test
    void getTopArtistsForwardsExplicitArguments() {
        when(artistRepository.findTopArtists(900L, 2, 25)).thenReturn(List.of());

        var result = artistService.getTopArtists(900L, 2, 25);

        assertEquals(List.of(), result);
        verify(artistRepository).findTopArtists(900L, 2, 25);
    }

    @Test
    void getTopArtistsRejectsNegativeMinimumWithoutQueryingRepository() {
        assertInvalidTopArtistsRequest(-1L, 0, 10);
    }

    @Test
    void getTopArtistsRejectsNegativePageWithoutQueryingRepository() {
        assertInvalidTopArtistsRequest(0L, -1, 10);
    }

    @Test
    void getTopArtistsRejectsZeroSizeWithoutQueryingRepository() {
        assertInvalidTopArtistsRequest(0L, 0, 0);
    }

    @Test
    void getTopArtistsRejectsSizeOver100WithoutQueryingRepository() {
        assertInvalidTopArtistsRequest(0L, 0, 101);
    }

    private void assertInvalidArtistRequest(CreateArtistRequest request) {
        assertThrows(InvalidRequestException.class, () -> artistService.createArtist(request));
        verify(artistRepository, never()).add(any(Artist.class));
    }

    private void assertInvalidTopArtistsRequest(Long minSeconds, Integer page, Integer size) {
        assertThrows(InvalidRequestException.class,
                () -> artistService.getTopArtists(minSeconds, page, size));
        verify(artistRepository, never()).findTopArtists(any(Long.class), any(Integer.class), any(Integer.class));
    }
}
