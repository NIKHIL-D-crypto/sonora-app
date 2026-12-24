package com.nikhil.sonora.ui.browse

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.AlbumSummary
import com.nikhil.sonora.domain.ArtistSummary
import com.nikhil.sonora.domain.FolderSummary
import com.nikhil.sonora.ui.components.AlbumArt
import com.nikhil.sonora.ui.components.CenteredMessage
import com.nikhil.sonora.ui.components.ScreenTitle
import com.nikhil.sonora.ui.components.albumCountText
import com.nikhil.sonora.ui.components.songCountText

/** The four ways to look at the library. */
enum class LibraryMode(@StringRes val label: Int) {
    SONGS(R.string.library_songs),
    ALBUMS(R.string.library_albums),
    ARTISTS(R.string.library_artists),
    FOLDERS(R.string.library_folders),
}

/** The row of chips at the top of the Library tab. */
@Composable
fun LibraryModeChips(
    selected: LibraryMode,
    onSelect: (LibraryMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LibraryMode.entries.forEach { mode ->
            FilterChip(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                label = { Text(stringResource(mode.label)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
private fun ListHeader(title: String, count: String) {
    ScreenTitle(
        text = title,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
    )
    Text(
        text = count,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** All albums as a grid of covers. */
@Composable
fun AlbumsScreen(
    albums: List<AlbumSummary>,
    onOpen: (AlbumSummary) -> Unit,
) {
    val unknownAlbum = stringResource(R.string.unknown_album)
    val unknownArtist = stringResource(R.string.unknown_artist)
    val variousArtists = stringResource(R.string.various_artists)

    Column(modifier = Modifier.fillMaxSize()) {
        ListHeader(
            title = stringResource(R.string.albums_title),
            count = albumCountText(albums.size),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(albums, key = { it.key }) { album ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpen(album) },
                ) {
                    AlbumArt(
                        albumId = album.albumId,
                        songId = album.artSongId,
                        modifier = Modifier.fillMaxSize(),
                        requestPx = 320,
                        shape = RoundedCornerShape(20.dp),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                                ),
                            )
                            .padding(start = 12.dp, top = 28.dp, end = 12.dp, bottom = 10.dp),
                    ) {
                        Text(
                            text = album.title ?: unknownAlbum,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = album.artist ?: if (album.variousArtists) variousArtists else unknownArtist,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** All artists as a list with a round cover. */
@Composable
fun ArtistsScreen(
    artists: List<ArtistSummary>,
    onOpen: (ArtistSummary) -> Unit,
) {
    val unknownArtist = stringResource(R.string.unknown_artist)

    Column(modifier = Modifier.fillMaxSize()) {
        ListHeader(
            title = stringResource(R.string.artists_title),
            count = artists.size.toString(),
        )
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(artists, key = { it.key }) { artist ->
                ListItem(
                    modifier = Modifier.clickable { onOpen(artist) },
                    leadingContent = {
                        AlbumArt(
                            albumId = artist.albumId,
                            songId = artist.artSongId,
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                        )
                    },
                    headlineContent = {
                        Text(
                            text = artist.name ?: unknownArtist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    supportingContent = {
                        Text(
                            text = albumCountText(artist.albumCount) + " · " +
                                songCountText(artist.songCount),
                        )
                    },
                )
            }
        }
    }
}

/** All folders that contain music. */
@Composable
fun FoldersScreen(
    folders: List<FolderSummary>,
    onOpen: (FolderSummary) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ListHeader(
            title = stringResource(R.string.folders_title),
            count = folders.size.toString(),
        )
        if (folders.isEmpty()) {
            CenteredMessage(
                title = stringResource(R.string.folders_empty_title),
                body = stringResource(R.string.folders_empty_body),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(folders, key = { it.path }) { folder ->
                    ListItem(
                        modifier = Modifier.clickable { onOpen(folder) },
                        leadingContent = {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder),
                                contentDescription = null,
                            )
                        },
                        headlineContent = {
                            Text(
                                text = folder.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = songCountText(folder.songCount) + " · " + folder.path,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }
    }
}
