package snd.komelia.image

import coil3.disk.DiskCache
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import snd.komelia.komga.api.KomgaBookApi
import snd.komga.client.book.KomgaBookId

private val logger = KotlinLogging.logger {}

class BookImageLoader(
    private val bookClient: StateFlow<KomgaBookApi>,
    private val imageDecoder: KomeliaImageDecoder,
    private val readerImageFactory: ReaderImageFactory,
    //TODO consider non coil disk cache implementation?
    val diskCache: DiskCache?,
) {
    val fileSystem = diskCache?.fileSystem

    private class PageLock(val mutex: Mutex = Mutex(), var users: Int = 0)

    private val pageLocksGuard = Mutex()
    private val pageLocks = mutableMapOf<String, PageLock>()

    /**
     * Downloads page to the disk cache without decoding it. Does nothing if there's no disk cache.
     * Failures are only logged, page will be requested again when it's actually loaded
     */
    suspend fun prefetch(bookId: KomgaBookId, page: Int) {
        if (diskCache == null) return
        try {
            doLoad(bookId, page).close()
        } catch (e: Throwable) {
            currentCoroutineContext().ensureActive()
            logger.warn(e) { "failed to prefetch page $page of book ${bookId.value}" }
        }
    }

    suspend fun loadReaderImage(bookId: KomgaBookId, page: Int): ReaderImageResult {
        return try {
            val source = doLoad(bookId, page)
            ReaderImageResult.Success(readerImageFactory.getImage(source, ReaderImage.PageId(bookId.value, page)))
        } catch (e: Throwable) {
            currentCoroutineContext().ensureActive()
            logger.catching(e)
            ReaderImageResult.Error(e)
        }
    }

    // TODO remove
    suspend fun loadImage(bookId: KomgaBookId, page: Int): ImageResult {
        return try {
            doLoad(bookId, page).use { source ->
                val image = when (source) {
                    is ImageSource.FilePathSource -> {
                        val fileSystem = checkNotNull(fileSystem)
                        imageDecoder.decode(fileSystem.read(source.path.toPath()) { readByteArray() })
                    }

                    is ImageSource.MemorySource -> imageDecoder.decode(source.data)
                }
                ImageResult.Success(image)
            }
        } catch (e: Throwable) {
            currentCoroutineContext().ensureActive()
            logger.catching(e)
            ImageResult.Error(e)
        }
    }

    private suspend fun doLoad(bookId: KomgaBookId, page: Int): ImageSource {
        val pageId = ReaderImage.PageId(bookId.value, page)
        if (diskCache == null) {
            val bytes: ByteArray = bookClient.value.getPage(bookId, page)
            return ImageSource.MemorySource(bytes)
        }

        val cacheKey = pageId.toString()
        // if the same page is already being downloaded wait for it instead of starting another download
        return withPageLock(cacheKey) {
            val existingSnapshot = diskCache.openSnapshot(cacheKey)
            if (existingSnapshot != null) {
                return@withPageLock ImageSource.FilePathSource(existingSnapshot)
            }

            val bytes = bookClient.value.getPage(bookId, page)
            val newSnapshot = writeToDiskCache(
                fileSystem = diskCache.fileSystem,
                cacheKey = cacheKey,
                bytes = bytes
            )

            newSnapshot?.let { ImageSource.FilePathSource(it) }
                ?: ImageSource.MemorySource(bytes)
        }
    }

    private suspend fun <T> withPageLock(key: String, block: suspend () -> T): T {
        val lock = pageLocksGuard.withLock {
            pageLocks.getOrPut(key) { PageLock() }.also { it.users++ }
        }
        try {
            return lock.mutex.withLock { block() }
        } finally {
            withContext(NonCancellable) {
                pageLocksGuard.withLock { if (--lock.users == 0) pageLocks.remove(key) }
            }
        }
    }

    private fun writeToDiskCache(
        fileSystem: FileSystem,
        cacheKey: String,
        bytes: ByteArray,
    ): DiskCache.Snapshot? {
        val editor = diskCache?.openEditor(cacheKey) ?: return null
        try {
            fileSystem.write(editor.data) { this.write(bytes) }
            return editor.commitAndOpenSnapshot()
        } catch (e: Exception) {
            editor.abort()
            throw e
        }
    }
}

sealed interface ReaderImageResult {
    val image: ReaderImage?

    data class Success(override val image: ReaderImage) : ReaderImageResult
    data class Error(val throwable: Throwable) : ReaderImageResult {
        override val image: ReaderImage? = null
    }
}

sealed interface ImageResult {
    val image: KomeliaImage?

    data class Success(override val image: KomeliaImage) : ImageResult
    data class Error(val throwable: Throwable) : ImageResult {
        override val image: KomeliaImage? = null
    }
}

sealed interface ImageSource : AutoCloseable {
    class MemorySource(val data: ByteArray) : ImageSource {
        override fun close() = Unit
    }

    class FilePathSource(
        val path: String,
        private val cacheLock: DiskCache.Snapshot?
    ) : ImageSource {
        constructor(snapshot: DiskCache.Snapshot) : this(path = snapshot.data.toString(), cacheLock = snapshot)

        override fun close() {
            cacheLock?.close()
        }
    }
}