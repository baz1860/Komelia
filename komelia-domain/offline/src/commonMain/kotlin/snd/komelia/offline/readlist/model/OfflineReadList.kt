package snd.komelia.offline.readlist.model

import snd.komelia.offline.server.model.OfflineMediaServerId
import snd.komga.client.book.KomgaBookId
import snd.komga.client.readlist.KomgaReadList
import snd.komga.client.readlist.KomgaReadListId
import kotlin.time.Instant

/**
 * A read list saved for offline use.
 *
 * [bookIds] keeps the server's full ordered list, including books that haven't been
 * downloaded, so the order survives partial downloads. Offline queries only return
 * books that exist locally.
 */
data class OfflineReadList(
    val id: KomgaReadListId,
    val mediaServerId: OfflineMediaServerId,
    val name: String,
    val summary: String,
    val ordered: Boolean,
    val bookIds: List<KomgaBookId>,
    val created: Instant,
    val lastModified: Instant,
)

fun KomgaReadList.toOfflineReadList(serverId: OfflineMediaServerId) = OfflineReadList(
    id = id,
    mediaServerId = serverId,
    name = name,
    summary = summary,
    ordered = ordered,
    bookIds = bookIds,
    created = createdDate,
    lastModified = lastModifiedDate,
)
