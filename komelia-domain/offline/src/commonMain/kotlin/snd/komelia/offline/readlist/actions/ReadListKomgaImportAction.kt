package snd.komelia.offline.readlist.actions

import snd.komelia.offline.action.OfflineAction
import snd.komelia.offline.book.repository.OfflineBookRepository
import snd.komelia.offline.readlist.model.OfflineReadList
import snd.komelia.offline.readlist.model.toOfflineReadList
import snd.komelia.offline.readlist.repository.OfflineReadListRepository
import snd.komelia.offline.server.model.OfflineMediaServerId
import snd.komelia.offline.tasks.OfflineTaskEmitter
import snd.komga.client.readlist.KomgaReadList

/**
 * Stores a read list from the server and queues downloads for any of its books
 * that are not already stored locally.
 */
class ReadListKomgaImportAction(
    private val readListRepository: OfflineReadListRepository,
    private val bookRepository: OfflineBookRepository,
    private val taskEmitter: OfflineTaskEmitter,
) : OfflineAction {

    suspend fun execute(readList: KomgaReadList, serverId: OfflineMediaServerId): OfflineReadList {
        val offlineReadList = readList.toOfflineReadList(serverId)
        readListRepository.save(offlineReadList)

        val missing = offlineReadList.bookIds.filterNot { bookRepository.exists(it) }
        missing.forEach { taskEmitter.downloadBook(it) }
        return offlineReadList
    }
}
