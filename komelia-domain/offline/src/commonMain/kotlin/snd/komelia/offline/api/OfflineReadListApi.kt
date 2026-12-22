package snd.komelia.offline.api

import kotlinx.coroutines.flow.StateFlow
import snd.komelia.komga.api.KomgaReadListApi
import snd.komelia.komga.api.model.KomeliaBook
import snd.komelia.offline.api.repository.OfflineBookDtoRepository
import snd.komelia.offline.readlist.model.OfflineReadList
import snd.komelia.offline.readlist.repository.OfflineReadListRepository
import snd.komelia.offline.server.model.OfflineMediaServer
import snd.komelia.offline.book.repository.OfflineThumbnailBookRepository
import snd.komga.client.book.KomgaBookId
import snd.komga.client.book.KomgaReadStatus
import snd.komga.client.common.KomgaPageRequest
import snd.komga.client.common.KomgaThumbnailId
import snd.komga.client.common.Page
import snd.komga.client.common.Page.Companion.page
import snd.komga.client.common.Pageable
import snd.komga.client.common.Sort
import snd.komga.client.library.KomgaLibraryId
import snd.komga.client.readlist.KomgaReadList
import snd.komga.client.readlist.KomgaReadListCreateRequest
import snd.komga.client.readlist.KomgaReadListId
import snd.komga.client.readlist.KomgaReadListQuery
import snd.komga.client.readlist.KomgaReadListThumbnail
import snd.komga.client.readlist.KomgaReadListUpdateRequest
import snd.komga.client.user.KomgaUserId

/**
 * Serves read lists saved for offline use. Only books that are stored locally are returned,
 * so a partly downloaded read list shows the books that can be read, in read list order.
 */
class OfflineReadListApi(
    private val readListRepository: OfflineReadListRepository,
    private val bookDtoRepository: OfflineBookDtoRepository,
    private val thumbnailBookRepository: OfflineThumbnailBookRepository,
    private val offlineServer: StateFlow<OfflineMediaServer?>,
    private val offlineUserId: StateFlow<KomgaUserId>,
) : KomgaReadListApi {

    override suspend fun getAll(
        search: String?,
        libraryIds: List<KomgaLibraryId>?,
        pageRequest: KomgaPageRequest?
    ): Page<KomgaReadList> {
        val server = offlineServer.value ?: return Page.empty()
        val readLists = readListRepository.findAllByMediaServer(server.id)
            .filter { search.isNullOrBlank() || it.name.contains(search, ignoreCase = true) }
            .mapNotNull { readList ->
                val books = localBooks(readList, libraryIds)
                if (books.isEmpty()) null
                else readList.toKomgaReadList(books.map { it.id })
            }
            .sortedBy { it.name.lowercase() }

        return readLists.toPage(pageRequest)
    }

    override suspend fun getOne(id: KomgaReadListId): KomgaReadList {
        val readList = readListRepository.find(id)
            ?: throw IllegalStateException("Read list $id is not available offline")
        return readList.toKomgaReadList(localBooks(readList, null).map { it.id })
    }

    override suspend fun addOne(request: KomgaReadListCreateRequest): KomgaReadList {
        throw UnsupportedOperationException("Read lists can't be created offline")
    }

    override suspend fun updateOne(id: KomgaReadListId, request: KomgaReadListUpdateRequest) {
        throw UnsupportedOperationException("Read lists can't be edited offline")
    }

    override suspend fun deleteOne(id: KomgaReadListId) {
        throw UnsupportedOperationException("Read lists can't be deleted from the server while offline")
    }

    override suspend fun getBooksForReadList(
        id: KomgaReadListId,
        query: KomgaReadListQuery?,
        pageRequest: KomgaPageRequest?
    ): Page<KomeliaBook> {
        val readList = readListRepository.find(id) ?: return Page.empty()
        val readStatus = query?.readStatus?.toSet()
        val books = localBooks(readList, query?.libraryIds)
            .filter { readStatus.isNullOrEmpty() || it.readStatus() in readStatus }

        return books.toPage(pageRequest)
    }

    override suspend fun getDefaultThumbnail(readListId: KomgaReadListId): ByteArray? {
        val readList = readListRepository.find(readListId) ?: return null
        return readList.bookIds.firstNotNullOfOrNull { bookId ->
            thumbnailBookRepository.findSelectedByBookId(bookId)?.thumbnail
        }
    }

    override suspend fun getThumbnail(readListId: KomgaReadListId, thumbnailId: KomgaThumbnailId): ByteArray {
        throw UnsupportedOperationException("Custom read list thumbnails are not stored offline")
    }

    override suspend fun getThumbnails(readListId: KomgaReadListId): List<KomgaReadListThumbnail> {
        return emptyList()
    }

    override suspend fun uploadThumbnail(
        readListId: KomgaReadListId,
        file: ByteArray,
        filename: String,
        selected: Boolean
    ): KomgaReadListThumbnail {
        throw UnsupportedOperationException("Read list thumbnails can't be changed offline")
    }

    override suspend fun selectThumbnail(readListId: KomgaReadListId, thumbnailId: KomgaThumbnailId) {
    }

    override suspend fun deleteThumbnail(readListId: KomgaReadListId, thumbnailId: KomgaThumbnailId) {
    }

    override suspend fun getBookSiblingNext(readListId: KomgaReadListId, bookId: KomgaBookId): KomeliaBook? {
        val books = readListRepository.find(readListId)?.let { localBooks(it, null) } ?: return null
        val index = books.indexOfFirst { it.id == bookId }
        if (index == -1) return null
        return books.getOrNull(index + 1)
    }

    override suspend fun getBookSiblingPrevious(readListId: KomgaReadListId, bookId: KomgaBookId): KomeliaBook? {
        val books = readListRepository.find(readListId)?.let { localBooks(it, null) } ?: return null
        val index = books.indexOfFirst { it.id == bookId }
        if (index <= 0) return null
        return books[index - 1]
    }

    suspend fun getAllByBook(bookId: KomgaBookId): List<KomgaReadList> {
        return readListRepository.findAllByBookId(bookId)
            .map { it.toKomgaReadList(localBooks(it, null).map { book -> book.id }) }
    }

    // Local books in read list order. Komga orders unordered lists by release date.
    private suspend fun localBooks(
        readList: OfflineReadList,
        libraryIds: List<KomgaLibraryId>?,
    ): List<KomeliaBook> {
        val userId = offlineUserId.value
        val books = readList.bookIds
            .mapNotNull { bookDtoRepository.findByIdOrNull(it, userId) }
            .filter { libraryIds.isNullOrEmpty() || it.libraryId in libraryIds }

        return if (readList.ordered) books
        else books.sortedWith(compareBy(nullsLast()) { it.metadata.releaseDate })
    }

    private fun KomeliaBook.readStatus(): KomgaReadStatus {
        val progress = readProgress ?: return KomgaReadStatus.UNREAD
        return if (progress.completed) KomgaReadStatus.READ else KomgaReadStatus.IN_PROGRESS
    }

    private fun OfflineReadList.toKomgaReadList(localBookIds: List<KomgaBookId>) = KomgaReadList(
        id = id,
        name = name,
        summary = summary,
        ordered = ordered,
        bookIds = localBookIds,
        createdDate = created,
        lastModifiedDate = lastModified,
        filtered = localBookIds.size != bookIds.size,
    )

    private fun <T> List<T>.toPage(pageRequest: KomgaPageRequest?): Page<T> {
        val unpaged = pageRequest == null || pageRequest.unpaged == true
        val pageIndex = if (unpaged) 0 else pageRequest.pageIndex ?: 0
        val pageSize = if (unpaged) maxOf(size, 1) else pageRequest.size ?: 20
        val offset = pageIndex * pageSize
        val content = if (offset >= size) emptyList() else subList(offset, minOf(offset + pageSize, size))

        val pageable = Pageable(
            Sort(sorted = false, unsorted = true, empty = isEmpty()),
            pageNumber = pageIndex,
            pageSize = pageSize,
            offset = offset,
            paged = !unpaged,
            unpaged = unpaged
        )
        return page(content, pageable, size)
    }
}
