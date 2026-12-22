package snd.komelia.offline.readlist.actions

import snd.komelia.offline.action.OfflineAction
import snd.komelia.offline.book.repository.OfflineBookRepository
import snd.komelia.offline.readlist.repository.OfflineReadListRepository
import snd.komelia.offline.tasks.OfflineTaskEmitter
import snd.komga.client.readlist.KomgaReadListId

/**
 * Removes an offline read list. With [deleteBooks], also queues deletion of its downloaded
 * books, except those that another offline read list still needs.
 */
class ReadListDeleteAction(
    private val readListRepository: OfflineReadListRepository,
    private val bookRepository: OfflineBookRepository,
    private val taskEmitter: OfflineTaskEmitter,
) : OfflineAction {

    suspend fun execute(readListId: KomgaReadListId, deleteBooks: Boolean = true) {
        val readList = readListRepository.find(readListId) ?: return
        readListRepository.delete(readListId)
        if (!deleteBooks) return

        readList.bookIds
            .filter { bookId -> readListRepository.findAllByBookId(bookId).isEmpty() }
            .filter { bookId -> bookRepository.exists(bookId) }
            .forEach { taskEmitter.deleteBook(it) }
    }
}
