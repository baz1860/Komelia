package snd.komelia.db.offline

import kotlinx.coroutines.test.runTest
import snd.komelia.db.KomeliaDatabase
import snd.komelia.offline.readlist.model.OfflineReadList
import snd.komelia.offline.server.model.OfflineMediaServer
import snd.komga.client.book.KomgaBookId
import snd.komga.client.readlist.KomgaReadListId
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ExposedOfflineReadListRepositoryTest {

    private val database = KomeliaDatabase(Files.createTempDirectory("komelia-test").toString())
    private val servers = ExposedOfflineMediaServerRepository(database.offline)
    private val readLists = ExposedOfflineReadListRepository(database.offline)

    private suspend fun server(url: String) = OfflineMediaServer(url = url).also { servers.save(it) }

    private fun readList(id: String, server: OfflineMediaServer, vararg books: String) = OfflineReadList(
        id = KomgaReadListId(id),
        mediaServerId = server.id,
        name = "List $id",
        summary = "summary",
        ordered = true,
        bookIds = books.map { KomgaBookId(it) },
        created = Instant.fromEpochSeconds(1_000),
        lastModified = Instant.fromEpochSeconds(2_000),
    )

    @Test
    fun `saves and reads back a read list with its book order`() = runTest {
        val server = server("https://a.example")
        val list = readList("r1", server, "b3", "b1", "b2")
        readLists.save(list)

        assertEquals(list, readLists.find(KomgaReadListId("r1")))
    }

    @Test
    fun `saving again replaces name and book order`() = runTest {
        val server = server("https://a.example")
        readLists.save(readList("r1", server, "b1", "b2", "b3"))
        val updated = readList("r1", server, "b4", "b2").copy(name = "Renamed")
        readLists.save(updated)

        assertEquals(updated, readLists.find(KomgaReadListId("r1")))
    }

    @Test
    fun `finds read lists by server and by book`() = runTest {
        val a = server("https://a.example")
        val b = server("https://b.example")
        readLists.save(readList("r1", a, "b1", "b2"))
        readLists.save(readList("r2", a, "b2", "b3"))
        readLists.save(readList("r3", b, "b9"))

        assertEquals(setOf("r1", "r2"), readLists.findAllByMediaServer(a.id).map { it.id.value }.toSet())
        assertEquals(setOf("r1", "r2"), readLists.findAllByBookId(KomgaBookId("b2")).map { it.id.value }.toSet())
        assertTrue(readLists.findAllByBookId(KomgaBookId("missing")).isEmpty())
    }

    @Test
    fun `duplicate book ids keep their first position`() = runTest {
        val server = server("https://a.example")
        readLists.save(readList("r1", server, "b1", "b2", "b1"))

        assertEquals(listOf("b1", "b2"), readLists.find(KomgaReadListId("r1"))!!.bookIds.map { it.value })
    }

    @Test
    fun `deletes one read list or all for a server, then the server itself`() = runTest {
        val a = server("https://a.example")
        val b = server("https://b.example")
        readLists.save(readList("r1", a, "b1"))
        readLists.save(readList("r2", a, "b2"))
        readLists.save(readList("r3", b, "b3"))

        readLists.delete(KomgaReadListId("r1"))
        assertNull(readLists.find(KomgaReadListId("r1")))

        readLists.deleteAllByMediaServer(a.id)
        assertTrue(readLists.findAllByMediaServer(a.id).isEmpty())
        assertEquals(1, readLists.findAllByMediaServer(b.id).size)

        // foreign keys are enforced, so this only succeeds once the server's read lists are gone
        servers.delete(a.id)
        assertNull(servers.find(a.id))
    }
}
