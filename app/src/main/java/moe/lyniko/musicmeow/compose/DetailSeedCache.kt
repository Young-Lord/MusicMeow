package moe.lyniko.musicmeow.compose

import moe.lyniko.musicmeow.compose.model.SongItem

data class DetailSeed(
    val token: Long,
    val song: SongItem
)

object DetailSeedCache {
    private var seed: DetailSeed? = null

    @Synchronized
    fun store(token: Long, song: SongItem) {
        seed = DetailSeed(token = token, song = song)
    }

    @Synchronized
    fun consume(token: Long): DetailSeed? {
        val current = seed
        return if (current?.token == token) {
            seed = null
            current
        } else {
            null
        }
    }
}
