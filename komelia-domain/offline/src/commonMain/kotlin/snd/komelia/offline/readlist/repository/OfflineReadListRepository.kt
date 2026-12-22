package snd.komelia.offline.readlist.repository

import snd.komelia.offline.readlist.model.OfflineReadList
import snd.komelia.offline.server.model.OfflineMediaServerId
import snd.komga.client.book.KomgaBookId
import snd.komga.client.readlist.KomgaReadListId

interface OfflineReadListRepository {
    suspend fun save(readList: OfflineReadList)

    suspend fun find(id: KomgaReadListId): OfflineReadList?
    suspend fun findAllByMediaServer(serverId: OfflineMediaServerId): List<OfflineReadList>
    suspend fun findAllByBookId(bookId: KomgaBookId): List<OfflineReadList>

    suspend fun delete(id: KomgaReadListId)
    suspend fun deleteAllByMediaServer(serverId: OfflineMediaServerId)
}
