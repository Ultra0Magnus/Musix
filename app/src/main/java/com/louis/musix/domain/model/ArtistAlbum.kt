package com.louis.musix.domain.model

/**
 * Représente un album (playlist YouTube Music) affiché sur la page artiste.
 */
data class ArtistAlbum(
    /** Identifiant stable = URL de la playlist YouTube. */
    val id: String,
    val name: String,
    /** Artist credited by YouTube Music for this album (blank if unknown). */
    val artist: String = "",
    val artworkUrl: String,
    /** Nombre de pistes (0 si inconnu). */
    val trackCount: Int,
    /** URL complète de la playlist YouTube Music. */
    val playlistUrl: String,
)
