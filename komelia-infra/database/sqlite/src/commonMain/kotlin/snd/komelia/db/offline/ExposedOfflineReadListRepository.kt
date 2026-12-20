package snd.komelia.db.offline

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert
import snd.komelia.db.ExposedRepository
import snd.komelia.db.offline.tables.OfflineReadListBookTable
import snd.komelia.db.offline.tables.OfflineReadListTable
import snd.komelia.offline.readlist.model.OfflineReadList
import snd.komelia.offline.readlist.repository.OfflineReadListRepository
import snd.komelia.offline.server.model.OfflineMediaServerId
import snd.komga.client.book.KomgaBookId
import snd.komga.client.readlist.KomgaReadListId
import kotlin.time.Instant

class ExposedOfflineReadListRepository(database: Database) : ExposedRepository(database), OfflineReadListRepository {
    private val readListTable = OfflineReadListTable
    private val bookTable = OfflineReadListBookTable

    override suspend fun save(readList: OfflineReadList) {
        transaction {
            readListTable.upsert {
                it[readListTable.id] = readList.id.value
                it[readListTable.mediaServerId] = readList.mediaServerId.value
                it[readListTable.name] = readList.name
                it[readListTable.summary] = readList.summary
                it[readListTable.ordered] = readList.ordered
                it[readListTable.createdDate] = readList.created.epochSeconds
                it[readListTable.lastModifiedDate] = readList.lastModified.epochSeconds
            }
            bookTable.deleteWhere { bookTable.readListId.eq(readList.id.value) }
            bookTable.batchInsert(readList.bookIds.distinct().withIndex()) { (index, bookId) ->
                this[bookTable.readListId] = readList.id.value
                this[bookTable.bookId] = bookId.value
                this[bookTable.number] = index
            }
        }
    }

    override suspend fun find(id: KomgaReadListId): OfflineReadList? {
        return transaction {
            readListTable.selectAll().where { readListTable.id.eq(id.value) }
                .firstOrNull()
                ?.let { toModels(listOf(it)).first() }
        }
    }

    override suspend fun findAllByMediaServer(serverId: OfflineMediaServerId): List<OfflineReadList> {
        return transaction {
            toModels(
                readListTable.selectAll()
                    .where { readListTable.mediaServerId.eq(serverId.value) }
                    .toList()
            )
        }
    }

    override suspend fun findAllByBookId(bookId: KomgaBookId): List<OfflineReadList> {
        return transaction {
            val ids = bookTable.select(bookTable.readListId)
                .where { bookTable.bookId.eq(bookId.value) }
                .map { it[bookTable.readListId] }
            if (ids.isEmpty()) return@transaction emptyList()

            toModels(readListTable.selectAll().where { readListTable.id.inList(ids) }.toList())
        }
    }

    override suspend fun delete(id: KomgaReadListId) {
        transaction {
            bookTable.deleteWhere { bookTable.readListId.eq(id.value) }
            readListTable.deleteWhere { readListTable.id.eq(id.value) }
        }
    }

    override suspend fun deleteAllByMediaServer(serverId: OfflineMediaServerId) {
        transaction {
            val ids = readListTable.select(readListTable.id)
                .where { readListTable.mediaServerId.eq(serverId.value) }
                .map { it[readListTable.id] }
            if (ids.isEmpty()) return@transaction
            bookTable.deleteWhere { bookTable.readListId.inList(ids) }
            readListTable.deleteWhere { readListTable.id.inList(ids) }
        }
    }

    private fun toModels(rows: List<ResultRow>): List<OfflineReadList> {
        if (rows.isEmpty()) return emptyList()
        val ids = rows.map { it[readListTable.id] }
        val booksByReadList = bookTable.selectAll()
            .where { bookTable.readListId.inList(ids) }
            .orderBy(bookTable.number to SortOrder.ASC)
            .groupBy({ it[bookTable.readListId] }, { KomgaBookId(it[bookTable.bookId]) })

        return rows.map { row ->
            val id = row[readListTable.id]
            OfflineReadList(
                id = KomgaReadListId(id),
                mediaServerId = OfflineMediaServerId(row[readListTable.mediaServerId]),
                name = row[readListTable.name],
                summary = row[readListTable.summary],
                ordered = row[readListTable.ordered],
                bookIds = booksByReadList[id].orEmpty(),
                created = Instant.fromEpochSeconds(row[readListTable.createdDate]),
                lastModified = Instant.fromEpochSeconds(row[readListTable.lastModifiedDate]),
            )
        }
    }
}
