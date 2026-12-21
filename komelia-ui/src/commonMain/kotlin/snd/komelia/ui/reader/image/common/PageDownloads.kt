package snd.komelia.ui.reader.image.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import snd.komelia.image.BookImageLoader
import snd.komelia.image.ReaderImage.PageId
import snd.komelia.ui.reader.image.PageMetadata

/** Number of pages to download to the disk cache ahead of the ones that are already decoded in memory */
const val PREFETCH_PAGES = 4

/**
 * Keeps track of page downloads so that they can outlive the page turn that started them.
 * Not thread safe, must only be accessed from a dispatcher with parallelism of 1
 */
class PageDownloads(
    private val imageLoader: BookImageLoader,
    private val downloadScope: CoroutineScope,
) {
    private class Download(val pageId: PageId, val job: Job)

    private val downloads = mutableListOf<Download>()

    fun track(pageId: PageId, job: Job) {
        downloads.add(Download(pageId, job))
    }

    fun cancelAllExcept(pages: Collection<PageMetadata>) {
        val pageIds = pages.mapTo(mutableSetOf()) { it.toPageId() }
        downloads.removeAll { download ->
            if (download.pageId !in pageIds) download.job.cancel()
            !download.job.isActive
        }
    }

    /**
     * Downloads pages one by one to avoid competing for bandwidth with the page that's being displayed.
     * Cancelling this call does not cancel download that is already in progress
     */
    suspend fun prefetch(pages: List<PageMetadata>) {
        for (page in pages) {
            val pageId = page.toPageId()
            val job = downloads.firstOrNull { it.pageId == pageId && it.job.isActive }?.job
                ?: downloadScope.launch { imageLoader.prefetch(page.bookId, page.pageNumber) }
                    .also { track(pageId, it) }
            job.join()
        }
    }
}
